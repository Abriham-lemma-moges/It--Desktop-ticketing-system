package ticketingsystem;

import java.nio.file.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ticketingsystem.database.DatabaseConnection;
import ticketingsystem.database.DatabaseInitializer;
import ticketingsystem.model.Account;
import ticketingsystem.repository.UserRepository;
import ticketingsystem.service.AuthService;

import static org.junit.jupiter.api.Assertions.*;

class ProfileUpdatePersistenceTest {
    private static final String NEW_NAME = "Alex Morgan";
    private static final String NEW_EMAIL = "alex.morgan@example.org";
    private final char[] password = "Original password 42".toCharArray();
    private String previous;
    private AuthService auth;
    private Account original;

    @BeforeEach
    void signIn(@TempDir Path directory) throws Exception {
        previous = System.setProperty("helpdesk.data", directory.toString());
        assertTrue(DatabaseInitializer.initialize());
        auth = new AuthService();
        auth.bootstrap("owner", "Owner", "owner@example.org", "Owner password 42".toCharArray());
        auth.register("alex", "Alex Smith", "alex@example.org", password);
        original = auth.login("alex", password);
    }

    @AfterEach
    void restore() {
        if (previous == null) System.clearProperty("helpdesk.data");
        else System.setProperty("helpdesk.data", previous);
    }

    @Test
    void updatePersistsInSqliteWithoutChangingRoleOrPasswordHash() throws Exception {
        String originalHash = new UserRepository().findCredential(original.username()).hash();
        auth.updateProfile(NEW_NAME, NEW_EMAIL);

        try (var connection = DatabaseConnection.getConnection();
             var query = connection.prepareStatement(
                     "SELECT full_name, email, role, password_hash FROM users WHERE id = ?")) {
            query.setLong(1, original.id());
            try (var row = query.executeQuery()) {
                assertTrue(row.next());
                assertEquals(NEW_NAME, row.getString("full_name"));
                assertEquals(NEW_EMAIL, row.getString("email"));
                assertEquals(original.role().name(), row.getString("role"));
                assertTrue(originalHash.equals(row.getString("password_hash")), "Password hash changed");
            }
        }
    }

    @Test
    void originalCredentialsLoadUpdatedProfileAfterServiceRestart() throws Exception {
        auth.updateProfile(NEW_NAME, NEW_EMAIL);
        Account expected = new Account(original.id(), original.username(), NEW_NAME, NEW_EMAIL,
                original.role(), original.active());
        assertEquals(expected, auth.requireAccount());
        auth.logout();

        AuthService restarted = new AuthService();
        assertEquals(expected, restarted.login(original.username(), password));
    }
}
