package ticketingsystem.service;

import ticketingsystem.database.DatabaseConnection;
import ticketingsystem.exception.UnauthorizedActionException;
import ticketingsystem.model.Role;
import ticketingsystem.repository.UserRepository;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;

public final class DatabaseRecovery {
    // Parent tables precede their dependants. Restore only application data, never foreign DDL.
    private static final List<String> TABLES = List.of("users", "categories", "tickets", "ticket_events");
    private final AuthService auth;

    public DatabaseRecovery(AuthService auth) {
        this.auth = auth;
    }

    public void backup(Path destination) throws SQLException, IOException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            requireAdministrator(connection);
            snapshot(connection, destination.toAbsolutePath());
        }
    }

    public Path restore(Path source) throws SQLException, IOException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            requireAdministrator(connection);
            if (!Files.isRegularFile(source) || Files.isSameFile(source, DatabaseConnection.file()))
                throw new IllegalArgumentException("Choose a separate database backup file.");
            attach(connection, source);
            // DatabaseConnection uses BEGIN IMMEDIATE. Hold the writer lock across the safety
            // snapshot and the replacement so another writer cannot slip between them.
            connection.setAutoCommit(false);
            try (Statement sql = connection.createStatement()) {
                requireAdministrator(connection);
                validate(sql);
                Path safety = DatabaseConnection.file().resolveSibling("before-restore-" + UUID.randomUUID() + ".db");
                try (Connection reader = DatabaseConnection.getConnection()) {
                    snapshot(reader, safety);
                }
                for (int i = TABLES.size() - 1; i >= 0; i--)
                    sql.executeUpdate("DELETE FROM main." + TABLES.get(i));
                for (String table : TABLES)
                    sql.executeUpdate("INSERT INTO main." + table + " SELECT * FROM backup." + table);
                connection.commit();
                auth.logout();
                return safety;
            } catch (SQLException | IOException | RuntimeException failure) {
                try {
                    connection.rollback();
                } catch (SQLException rollback) {
                    failure.addSuppressed(rollback);
                }
                throw failure;
            }
        }
    }

    private void requireAdministrator(Connection connection) throws SQLException {
        var actor = auth.requireAccount();
        if (actor.role() != Role.ADMIN) throw new UnauthorizedActionException("Administrator access required.");
        UserRepository.verifyActor(connection, actor);
    }

    private static void snapshot(Connection connection, Path destination) throws IOException, SQLException {
        if (Files.exists(destination)) throw new IllegalArgumentException("Choose a new backup filename.");
        Path temporary = Files.createTempFile(destination.getParent(), ".helpdesk-", ".tmp");
        try {
            // SQLite reads a consistent snapshot, including committed pages still in the WAL.
            try (var vacuum = connection.prepareStatement("VACUUM INTO ?")) {
                vacuum.setString(1, temporary.toString());
                vacuum.execute();
            }
            attach(connection, temporary);
            try (Statement sql = connection.createStatement()) {
                validate(sql);
                sql.execute("DETACH DATABASE backup");
            }
            Files.move(temporary, destination);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static void attach(Connection connection, Path source) throws SQLException {
        try (Statement sql = connection.createStatement()) {
            sql.execute("PRAGMA trusted_schema=OFF");
        }
        try (var attach = connection.prepareStatement("ATTACH DATABASE ? AS backup")) {
            attach.setString(1, source.toAbsolutePath().toUri().toASCIIString() + "?mode=ro");
            attach.execute();
        }
    }

    private static void validate(Statement sql) throws SQLException {
        if (version(sql, "main") != version(sql, "backup"))
            throw new IllegalArgumentException("Backup version differs from this database.");
        for (String schema : List.of("main", "backup")) {
            String other = schema.equals("main") ? "backup" : "main";
            try (var differences = sql.executeQuery("SELECT type,name,sql FROM " + schema + ".sqlite_schema "
                    + "EXCEPT SELECT type,name,sql FROM " + other + ".sqlite_schema")) {
                if (differences.next()) throw new IllegalArgumentException("Incompatible backup schema.");
            }
        }
        try (var integrity = sql.executeQuery("PRAGMA backup.integrity_check")) {
            if (!integrity.next() || !"ok".equals(integrity.getString(1)) || integrity.next())
                throw new IllegalArgumentException("Backup integrity check failed.");
        }
        try (var violations = sql.executeQuery("PRAGMA backup.foreign_key_check")) {
            if (violations.next()) throw new IllegalArgumentException("Backup contains broken references.");
        }
        try (var admins = sql.executeQuery("SELECT 1 FROM backup.users WHERE role='ADMIN' AND active=1")) {
            if (!admins.next()) throw new IllegalArgumentException("Backup has no active administrator.");
        }
    }

    private static int version(Statement sql, String schema) throws SQLException {
        try (var value = sql.executeQuery("PRAGMA " + schema + ".user_version")) {
            if (!value.next()) throw new SQLException("Missing database version.");
            return value.getInt(1);
        }
    }
}
