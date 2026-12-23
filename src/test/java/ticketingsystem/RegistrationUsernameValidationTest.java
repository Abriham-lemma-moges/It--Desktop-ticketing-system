package ticketingsystem;

import java.nio.file.Path;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import ticketingsystem.database.DatabaseInitializer;
import ticketingsystem.service.AuthService;

import static org.junit.jupiter.api.Assertions.*;

class RegistrationUsernameValidationTest {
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

    static Stream<String> invalidUsernames() {
        return Stream.of("", "a", "ab", "a".repeat(65), "alex smith", "alex@smith", "alex/smith");
    }

    @ParameterizedTest
    @MethodSource("invalidUsernames")
    void rejectsInvalidUsername(String username) {
        var error = assertThrows(IllegalArgumentException.class,
                () -> auth.register(username, "Alex Smith", "alex@example.org", password));
        assertTrue(error.getMessage().contains("username"), error::getMessage);
    }

    @ParameterizedTest
    @ValueSource(ints = {3, 64})
    void acceptsAndStoresBoundaryUsername(int length) throws Exception {
        String username = length == 3 ? "Ax7" : "Ax7._-" + "b".repeat(length - 6);
        auth.register(username, "Alex Smith", "alex@example.org", password);
        assertEquals(username, auth.login(username, password).username());
    }
}
