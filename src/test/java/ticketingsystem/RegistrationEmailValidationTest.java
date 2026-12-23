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

class RegistrationEmailValidationTest {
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

    private static String addressOfLength(int length) {
        String prefix = "a".repeat(64) + "@" + "b".repeat(63) + "." + "c".repeat(63) + ".";
        String suffix = ".org";
        return prefix + "d".repeat(length - prefix.length() - suffix.length()) + suffix;
    }

    static Stream<String> invalidAddresses() {
        return Stream.of("", "@example.org", "alex@@example.org", "alex.example.org",
                "alex@", "alex@example", "alex@.org", "alex@example.",
                "alex smith@example.org", "alex@exam ple.org", addressOfLength(255));
    }

    @ParameterizedTest
    @MethodSource("invalidAddresses")
    void rejectsInvalidEmail(String email) {
        var error = assertThrows(IllegalArgumentException.class,
                () -> auth.register("alex", "Alex Smith", email, password));
        assertEquals("Enter a valid email address.", error.getMessage());
    }

    static Stream<String> validAddresses() {
        return Stream.of("alex@example.org", "alex.smith+help@it.example.org", addressOfLength(254));
    }

    @ParameterizedTest
    @MethodSource("validAddresses")
    void registersAndStoresValidEmail(String email) throws Exception {
        auth.register("alex", "Alex Smith", email, password);
        assertEquals(email, auth.login("alex", password).email());
    }
}
