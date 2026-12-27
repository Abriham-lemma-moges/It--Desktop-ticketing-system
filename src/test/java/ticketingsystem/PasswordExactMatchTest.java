package ticketingsystem;

import org.junit.jupiter.api.Test;
import ticketingsystem.security.PasswordHasher;

import static org.junit.jupiter.api.Assertions.*;

class PasswordExactMatchTest {
    @Test
    void verificationPreservesCaseAndWhitespace() {
        PasswordHasher hasher = new PasswordHasher();
        String original = " Blue Sky42! ";
        String stored = hasher.hash(original.toCharArray());

        assertAll(
                () -> assertTrue(hasher.verify(original.toCharArray(), stored), "Exact match"),
                () -> assertFalse(hasher.verify(" blue Sky42! ".toCharArray(), stored), "Changed case"),
                () -> assertFalse(hasher.verify(original.stripLeading().toCharArray(), stored), "Missing leading space"),
                () -> assertFalse(hasher.verify(original.stripTrailing().toCharArray(), stored), "Missing trailing space"),
                () -> assertFalse(hasher.verify(" BlueSky42! ".toCharArray(), stored), "Missing internal space"));
    }
}
