package ticketingsystem.database;

import java.nio.file.*;
import java.sql.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class DatabaseConnectionTest {
    @TempDir Path folder;

    @BeforeEach void isolate() { System.setProperty("helpdesk.data", folder.resolve("nested").toString()); }
    @AfterEach void reset() { System.clearProperty("helpdesk.data"); }

    @Test void initializeTwice() throws Exception {
        assertTrue(DatabaseInitializer.initialize());
        assertTrue(DatabaseInitializer.initialize());
        assertTrue(Files.exists(DatabaseConnection.file()));
        try (var c = DatabaseConnection.getConnection(); var s = c.createStatement();
             var r = s.executeQuery("SELECT count(*) FROM categories")) {
            assertTrue(r.next());
            assertEquals(3, r.getInt(1));
        }
    }

    @Test void enforceForeignKeys() throws Exception {
        DatabaseInitializer.initialize();
        try (var c = DatabaseConnection.getConnection(); var s = c.createStatement()) {
            assertThrows(SQLException.class, () -> s.executeUpdate(
                    "INSERT INTO ticket_events(ticket_id,actor_id,kind,detail) VALUES(2,1,'COMMENT','test')"));
        }
    }

    @Test void handleInvalidFolder() throws Exception {
        Files.createFile(folder.resolve("nested"));
        var error = assertThrows(SQLException.class, DatabaseInitializer::initialize);
        assertEquals(DatabaseFailure.STORAGE, DatabaseFailure.from(error));
    }
}
