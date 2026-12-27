package ticketingsystem;

import java.util.Arrays;
import java.util.Base64;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import ticketingsystem.security.PasswordHasher;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.params.provider.Arguments.arguments;

class PasswordEncodingValidationTest {
    private static final String PASSWORD = "test-password";

    @ParameterizedTest(name = "{0}")
    @MethodSource("malformedHashes")
    void rejectsMalformedHash(String description, String stored) {
        assertFalse(new PasswordHasher().verify(PASSWORD.toCharArray(), stored), description);
    }

    static Stream<Arguments> malformedHashes() {
        String valid = new PasswordHasher().hash(PASSWORD.toCharArray());
        String[] parts = valid.split("\\$", -1);
        String salt = parts[0];
        String digest = parts[1];
        return Stream.of(
                arguments("empty hash", ""),
                arguments("missing salt", "$" + digest),
                arguments("missing digest", salt + "$"),
                arguments("wrong separator", salt + ":" + digest),
                arguments("invalid Base64 salt", "!" + salt.substring(1) + "$" + digest),
                arguments("invalid Base64 digest", salt + "$!" + digest.substring(1)),
                arguments("15-byte salt", resized(salt, 15) + "$" + digest),
                arguments("17-byte salt", resized(salt, 17) + "$" + digest),
                arguments("31-byte digest", salt + "$" + resized(digest, 31)),
                arguments("33-byte digest", salt + "$" + resized(digest, 33)),
                arguments("extra field", valid + "$extra"),
                arguments("empty trailing field", valid + "$"));
    }

    private static String resized(String encoded, int length) {
        byte[] bytes = Base64.getDecoder().decode(encoded);
        return Base64.getEncoder().encodeToString(Arrays.copyOf(bytes, length));
    }
}
