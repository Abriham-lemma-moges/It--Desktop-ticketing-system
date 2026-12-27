package ticketingsystem;

import java.nio.file.Path;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import ticketingsystem.database.DatabaseInitializer;
import ticketingsystem.model.Role;
import ticketingsystem.service.AuthService;

import static org.junit.jupiter.api.Assertions.*;

class PasswordBoundaryTest {
    private String previous;

    @BeforeEach void initialize(@TempDir Path directory) throws Exception {
        previous = System.getProperty("helpdesk.data");
        System.setProperty("helpdesk.data", directory.toString());
        DatabaseInitializer.initialize();
    }

    @AfterEach void restore() {
        if (previous == null) System.clearProperty("helpdesk.data");
        else System.setProperty("helpdesk.data", previous);
    }

    @ParameterizedTest
    @ValueSource(ints = {7, 129})
    void rejectsOutOfRangePasswords(int length) throws Exception {
        var auth = new AuthService();
        char[] password = "x".repeat(length).toCharArray();
        assertThrows(IllegalArgumentException.class,
                () -> auth.bootstrap("owner", "Owner", "owner@example.org", password));
        auth.bootstrap("owner", "Owner", "owner@example.org", "x".repeat(20).toCharArray());
        var error = assertThrows(IllegalArgumentException.class, () -> auth.login("owner", password));
        assertEquals("Use a password of 8–128 characters.", error.getMessage());
        assertThrows(IllegalArgumentException.class,
                () -> auth.register("student", "Student", "student@example.org", password));
    }

    @ParameterizedTest
    @ValueSource(ints = {8, 128})
    void acceptsBoundaryPasswordsAndVerifiesLogin(int length) throws Exception {
        var auth = new AuthService();
        char[] password = "x".repeat(length).toCharArray();
        auth.bootstrap("owner", "Owner", "owner@example.org", password);
        assertEquals(Role.ADMIN, auth.login("owner", password).role());
        auth.logout();
        auth.register("student", "Student", "student@example.org", password);
        assertEquals(Role.USER, auth.login("student", password).role());
    }
}
