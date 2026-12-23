package ticketingsystem;

import java.nio.file.Path;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import ticketingsystem.database.DatabaseInitializer;
import ticketingsystem.service.AuthService;

import static org.junit.jupiter.api.Assertions.*;

class RegistrationNameValidationTest {
    private final char[] password = "Test password 42".toCharArray();
    private String previous;
    private AuthService auth;

    @BeforeEach
    void initialize(@TempDir Path directory) throws Exception {
        previous = System.setProperty("helpdesk.data", directory.toString());
        assertTrue(DatabaseInitializer.initialize());
        auth = new AuthService();
        auth.bootstrap("owner", "Owner", "owner@example.org", password);
    }

    @AfterEach
    void restore() {
        if (previous == null) System.clearProperty("helpdesk.data");
        else System.setProperty("helpdesk.data", previous);
    }

    static Stream<String> invalidNames() {
        return Stream.of("", "   ", "\t\n", "A".repeat(121));
    }

    @ParameterizedTest
    @MethodSource("invalidNames")
    void rejectsBlankOrOverlongName(String name) {
        var error = assertThrows(IllegalArgumentException.class,
                () -> auth.register("alex", name, "alex@example.org", password));
        assertEquals("Enter a full name up to 120 characters.", error.getMessage());
    }

    static Stream<String> validNames() {
        return Stream.of("Alex Morgan Smith", "A".repeat(120));
    }

    @ParameterizedTest
    @MethodSource("validNames")
    void registersAndStoresValidName(String name) throws Exception {
        auth.register("alex", name, "alex@example.org", password);
        assertEquals(name, auth.login("alex", password).fullName());
    }
}
