package ticketingsystem;

import org.junit.jupiter.api.Test;
import ticketingsystem.database.DatabaseConnection;
import static org.junit.jupiter.api.Assertions.*;

class MySqlSchemaTest {
    @Test void noServerDriverRequired() {
        assertThrows(ClassNotFoundException.class, () -> Class.forName("com.mysql.cj.jdbc.Driver"));
        assertEquals("helpdesk.db", DatabaseConnection.file().getFileName().toString());
    }
}
