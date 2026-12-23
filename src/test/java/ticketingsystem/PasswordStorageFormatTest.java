package ticketingsystem;

import java.util.Base64;
import org.junit.jupiter.api.Test;
import ticketingsystem.security.PasswordHasher;

import static org.junit.jupiter.api.Assertions.*;

class PasswordStorageFormatTest {
    @Test
    void storesFreshSaltAndDerivedHashAsPaddedBase64() {
        PasswordHasher hasher = new PasswordHasher();
        char[] password = "storage format test".toCharArray();
        String firstSalt = checkStorage(hasher, password);
        String secondSalt = checkStorage(hasher, password);
        assertNotEquals(firstSalt, secondSalt, "Repeated hashing must use a fresh salt");
    }

    private String checkStorage(PasswordHasher hasher, char[] password) {
        String stored = hasher.hash(password);
        String[] fields = stored.split("\\$", -1);
        assertEquals(2, fields.length, "Expected Base64(salt)$Base64(hash)");

        byte[] salt = Base64.getDecoder().decode(fields[0]);
        byte[] hash = Base64.getDecoder().decode(fields[1]);
        assertEquals(16, salt.length, "Salt length in bytes");
        assertEquals(32, hash.length, "Derived hash length in bytes");

        Base64.Encoder encoder = Base64.getEncoder();
        String encoded = encoder.encodeToString(salt) + "$" + encoder.encodeToString(hash);
        assertEquals(encoded, stored, "Expected standard Base64 with padding");
        assertTrue(hasher.verify(password, stored), "Original password should verify");
        return fields[0];
    }
}
