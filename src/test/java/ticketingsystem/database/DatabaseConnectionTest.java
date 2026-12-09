package ticketingsystem.database;

import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DatabaseConnectionTest {
    @Test void registrationConnectionReportsMissingSettingsBeforeJdbc() {
        SQLException missing = assertThrows(SQLException.class,
                () -> DatabaseConnection.connect(null, null, null));
        assertEquals(DatabaseFailure.MISSING_CREDENTIALS, DatabaseFailure.from(missing));
        assertEquals("08001", missing.getSQLState());
        assertTrue(missing.getMessage().contains("DB_PASSWORD"));
    }

    @Test void invalidUrlDoesNotAppearInTheError() {
        SQLException invalid = assertThrows(SQLException.class,
                () -> DatabaseConnection.connect("test_account", "sample-secret", "invalid-private-url"));
        assertEquals(DatabaseFailure.INVALID_URL, DatabaseFailure.from(invalid));
        assertFalse(invalid.getMessage().contains("invalid-private-url"));
        assertFalse(invalid.getMessage().contains("sample-secret"));
    }

    @Test void distinguishesServerConnectionAndSchemaFailures() {
        assertEquals(DatabaseFailure.ACCESS_DENIED, classify("28000", 1045));
        assertEquals(DatabaseFailure.MISSING_DATABASE, classify("42000", 1049));
        assertEquals(DatabaseFailure.PERMISSION_DENIED, classify("42000", 1142));
        assertEquals(DatabaseFailure.MISSING_TABLE, classify("42S02", 1146));
        assertEquals(DatabaseFailure.MISSING_COLUMN, classify("42S22", 1054));
        assertEquals(DatabaseFailure.CONNECTION_FAILED, classify("08S01", 0));
        assertEquals(DatabaseFailure.OTHER, classify(null, 0));
    }

    private static DatabaseFailure classify(String state, int code) {
        return DatabaseFailure.from(new SQLException("Untrusted server detail", state, code));
    }
}
