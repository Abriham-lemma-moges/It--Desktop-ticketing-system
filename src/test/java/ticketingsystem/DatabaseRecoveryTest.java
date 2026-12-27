package ticketingsystem;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ticketingsystem.database.DatabaseConnection;
import ticketingsystem.database.DatabaseInitializer;
import ticketingsystem.exception.UnauthorizedActionException;
import ticketingsystem.model.Role;
import ticketingsystem.model.SupportTicket.Priority;
import ticketingsystem.model.TicketType;
import ticketingsystem.service.AuthService;
import ticketingsystem.service.DatabaseRecovery;
import ticketingsystem.service.TicketService;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DatabaseRecoveryTest {
    @TempDir Path dir;
    private final AuthService auth = new AuthService();
    private final DatabaseRecovery recovery = new DatabaseRecovery(auth);
    private final TicketService tickets = new TicketService(auth);
    private final char[] password = UUID.randomUUID().toString().toCharArray();
    private String previous;

    @BeforeEach void initialize() throws Exception {
        previous = System.setProperty("helpdesk.data", dir.toString());
        DatabaseInitializer.initialize();
        auth.bootstrap("owner", "Owner", "owner@example.org", password);
        auth.login("owner", password);
    }

    @AfterEach void reset() {
        if (previous == null) System.clearProperty("helpdesk.data");
        else System.setProperty("helpdesk.data", previous);
        java.util.Arrays.fill(password, '\0');
    }

    @Test void snapshotIncludesWalAndRestorePreservesDataAndSafetyCopy() throws Exception {
        Path backup = dir.resolve("backup #1.db");
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + DatabaseConnection.file());
             var sql = connection.createStatement()) {
            try (var mode = sql.executeQuery("PRAGMA journal_mode=WAL")) {
                assertTrue(mode.next());
                assertEquals("wal", mode.getString(1));
            }
            sql.executeUpdate("UPDATE users SET full_name = 'Owner WAL' WHERE username = 'owner'");
            auth.register("student", "Student", "student@example.org", password);
            tickets.saveCategory("Lab", true, TicketType.NETWORK);
            long id = tickets.create("Lab outage", "No connection", "Lab", Priority.HIGH);
            var original = tickets.list();
            var history = tickets.history(id);
            assertTrue(Files.exists(Path.of(DatabaseConnection.file() + "-wal")), DatabaseConnection.file().toString());
            recovery.backup(backup);
            tickets.comment(original.get(0), "After backup");
            var later = tickets.history(id);
            Path safety = recovery.restore(backup);
            assertTrue(Files.isRegularFile(safety));
            assertThrows(UnauthorizedActionException.class, auth::requireAccount);
            auth.login("owner", password);
            assertEquals(original, tickets.list());
            assertEquals(history, tickets.history(id));
            assertTrue(tickets.categoryChoices().contains("Lab"));
            assertEquals(Role.USER, auth.login("student", password).role());
            auth.login("owner", password);
            recovery.restore(safety);
            auth.login("owner", password);
            assertEquals(later, tickets.history(id));
        }
    }

    @Test void rejectsInvalidFilesWithoutChangingLiveData() throws Exception {
        tickets.create("Printer", "Paper jam", "Hardware", Priority.LOW);
        var original = tickets.list();
        Path backup = dir.resolve("backup.db");
        recovery.backup(backup);
        assertThrows(IllegalArgumentException.class, () -> recovery.backup(backup));
        assertThrows(IllegalArgumentException.class, () -> recovery.restore(DatabaseConnection.file()));
        assertThrows(IOException.class, () -> recovery.backup(dir.resolve("missing/backup.db")));
        Path corrupt = Files.writeString(dir.resolve("corrupt.db"), "Invalid SQLite");
        assertThrows(SQLException.class, () -> recovery.restore(corrupt));
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + backup);
             var sql = connection.createStatement()) {
            sql.execute("PRAGMA user_version=99");
            assertThrows(IllegalArgumentException.class, () -> recovery.restore(backup));
            sql.execute("PRAGMA user_version=1");
            sql.execute("PRAGMA foreign_keys=OFF");
            sql.execute("UPDATE tickets SET requester_id=999");
            assertThrows(IllegalArgumentException.class, () -> recovery.restore(backup));
            sql.execute("UPDATE tickets SET requester_id=1");
            sql.execute("DROP VIEW ticket_comments");
            assertThrows(IllegalArgumentException.class, () -> recovery.restore(backup));
        }
        assertEquals(original, tickets.list());
    }

    @Test void restoresDefaultJournalAndRejectsBackupsWithoutAnAdministrator() throws Exception {
        Path backup = dir.resolve("normal.db");
        recovery.backup(backup);
        tickets.create("Printer", "Paper jam", "Hardware", Priority.MEDIUM);
        Path safety = recovery.restore(backup);
        auth.login("owner", password);
        assertTrue(tickets.list().isEmpty());
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + safety);
             var sql = connection.createStatement()) {
            sql.executeUpdate("UPDATE users SET active=0 WHERE role='ADMIN'");
        }
        assertThrows(IllegalArgumentException.class, () -> recovery.restore(safety));
        assertTrue(tickets.list().isEmpty());
        assertEquals(Role.ADMIN, auth.requireAccount().role());
    }

    @Test void rollsBackIfAnInsertFailsAfterDeletion() throws Exception {
        long id = tickets.create("Printer", "Paper jam", "Hardware", Priority.HIGH);
        try (var connection = DatabaseConnection.getConnection(); var sql = connection.createStatement()) {
            sql.execute("CREATE TRIGGER reject_restore BEFORE INSERT ON tickets "
                    + "BEGIN SELECT RAISE(ABORT, 'Test failure'); END");
        }
        Path backup = dir.resolve("backup.db");
        recovery.backup(backup);
        tickets.comment(tickets.list().get(0), "Keep this comment");
        var before = tickets.list();
        var history = tickets.history(id);
        assertThrows(SQLException.class, () -> recovery.restore(backup));
        assertEquals(before, tickets.list());
        assertEquals(history, tickets.history(id));
        try (var files = Files.list(dir)) {
            assertTrue(files.anyMatch(path -> path.getFileName().toString().startsWith("before-restore-")));
        }
    }

    @Test void onlyAdministratorsCanBackUpOrRestore() throws Exception {
        Path backup = dir.resolve("backup.db");
        recovery.backup(backup);
        auth.register("student", "Student", "student@example.org", password);
        long id = auth.accounts().stream().filter(a -> a.role() == Role.USER).findFirst().orElseThrow().id();
        auth.login("student", password);
        denied(backup);
        auth.login("owner", password);
        auth.setAccess(id, Role.TECHNICIAN, true);
        auth.login("student", password);
        denied(backup);
        auth.logout();
        denied(backup);
    }

    private void denied(Path backup) {
        assertThrows(UnauthorizedActionException.class, () -> recovery.backup(dir.resolve("denied.db")));
        assertThrows(UnauthorizedActionException.class, () -> recovery.restore(backup));
        assertFalse(Files.exists(dir.resolve("denied.db")));
    }
}
