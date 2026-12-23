package ticketingsystem;

import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import ticketingsystem.database.DatabaseInitializer;
import ticketingsystem.service.AuthService;

import static org.junit.jupiter.api.Assertions.*;

class ProfileCollisionTest {
    @ParameterizedTest
    @ValueSource(strings = {"bob@example.org", "BoB@ExAmPlE.ORG"})
    void duplicateEmailLeavesBothProfilesAndLoginsIntact(String email, @TempDir Path directory)
            throws Exception {
        String previous = System.setProperty("helpdesk.data", directory.toString());
        try {
            assertTrue(DatabaseInitializer.initialize());
            AuthService auth = new AuthService();
            char[] alicePassword = "Alice test password".toCharArray();
            char[] bobPassword = "Bob test password".toCharArray();
            auth.bootstrap("owner", "Owner", "owner@example.org", "Owner test password".toCharArray());
            auth.register("alice", "Alice Smith", "alice@example.org", alicePassword);
            auth.register("bob", "Bob Jones", "bob@example.org", bobPassword);
            var bob = auth.login("bob", bobPassword);
            auth.logout();
            var alice = auth.login("alice", alicePassword);

            // Change both fields to catch a partial update to the name.
            assertAll(
                    () -> {
                        var error = assertThrows(IllegalArgumentException.class,
                                () -> auth.updateProfile("Alice Morgan", email));
                        assertEquals("That email is already in use.", error.getMessage());
                    },
                    () -> assertEquals(alice, auth.requireAccount()),
                    () -> assertEquals(alice, new AuthService().login("alice", alicePassword)),
                    () -> assertEquals(bob, new AuthService().login("bob", bobPassword)));
        } finally {
            if (previous == null) System.clearProperty("helpdesk.data");
            else System.setProperty("helpdesk.data", previous);
        }
    }
}
