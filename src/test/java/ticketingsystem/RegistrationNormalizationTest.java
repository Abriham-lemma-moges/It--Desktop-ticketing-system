package ticketingsystem;

import java.nio.file.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ticketingsystem.database.DatabaseConnection;
import ticketingsystem.database.DatabaseInitializer;
import ticketingsystem.model.Role;
import ticketingsystem.service.AuthService;

import static org.junit.jupiter.api.Assertions.*;

class RegistrationNormalizationTest {
    private final char[] password = "Test password 42".toCharArray();
    private String previous;
    private AuthService auth;

    @BeforeEach
    void registerCustomer(@TempDir Path directory) throws Exception {
        previous = System.setProperty("helpdesk.data", directory.toString());
        assertTrue(DatabaseInitializer.initialize());
        auth = new AuthService();
        auth.bootstrap("owner", "Owner", "owner@example.org", password);
        auth.register("  Alex.Smith  ", "  Alex Morgan Smith  ", "  Alex.Smith@Example.ORG  ", password);
    }

    @AfterEach
    void restore() {
        if (previous == null) System.clearProperty("helpdesk.data");
        else System.setProperty("helpdesk.data", previous);
    }

    @Test
    void loginWithTrimmedUsernameReturnsNormalizedCustomer() throws Exception {
        var customer = auth.login("Alex.Smith", password);
        assertAll(
                () -> assertEquals("Alex.Smith", customer.username()),
                () -> assertEquals("Alex Morgan Smith", customer.fullName()),
                () -> assertEquals("alex.smith@example.org", customer.email()),
                () -> assertEquals(Role.USER, customer.role()));
    }

    @Test
    void sqliteStoresNormalizedFieldsAndDefaultRole() throws Exception {
        try (var connection = DatabaseConnection.getConnection();
             var statement = connection.createStatement();
             var rows = statement.executeQuery(
                     "SELECT username, full_name, email, role FROM users WHERE username <> 'owner'")) {
            assertTrue(rows.next(), "Expected a registered customer");
            assertEquals("Alex.Smith", rows.getString("username"));
            assertEquals("Alex Morgan Smith", rows.getString("full_name"));
            assertEquals("alex.smith@example.org", rows.getString("email"));
            assertEquals("USER", rows.getString("role"));
            assertFalse(rows.next(), "Expected only one customer");
        }
    }
}
