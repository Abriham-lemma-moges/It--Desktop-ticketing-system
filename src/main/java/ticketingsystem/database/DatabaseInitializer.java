package ticketingsystem.database;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.*;

public final class DatabaseInitializer {
    private DatabaseInitializer() {}

    // Return true only for a database that still needs its first account.
    public static boolean initialize() throws SQLException {
        try (var connection = DatabaseConnection.getConnection(); var sql = connection.createStatement()) {
            connection.setAutoCommit(false);
            try {
                int version;
                try (var result = sql.executeQuery("PRAGMA user_version")) {
                    result.next();
                    version = result.getInt(1);
                }
                if (version > 1) throw new SQLException("Unsupported database version");
                if (version == 0) {
                    applyInitialSchema(sql);
                    sql.execute("PRAGMA user_version=1");
                }
                boolean empty;
                try (var result = sql.executeQuery("SELECT 1 FROM users LIMIT 1")) {
                    empty = !result.next();
                }
                connection.commit();
                return empty;
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            }
        }
    }

    private static void applyInitialSchema(Statement sql) throws SQLException {
        try (var stream = DatabaseInitializer.class.getResourceAsStream("001_initial.sql")) {
            if (stream == null) throw new SQLException("Missing schema resource");
            String schema = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            for (String command : schema.split(";")) {
                if (!command.isBlank()) sql.execute(command);
            }
        } catch (IOException e) {
            throw new SQLException("Cannot load schema", e);
        }
    }
}
