package ticketingsystem.service;

import ticketingsystem.model.Account;
import ticketingsystem.exception.*;
import ticketingsystem.model.Role;
import ticketingsystem.repository.UserRepository;
import ticketingsystem.security.PasswordHasher;

import java.sql.SQLException;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.List;

public final class AuthService {
    private static final int MIN_PASSWORD_LENGTH = 8;
    private static final int MAX_PASSWORD_LENGTH = 128;
    public static final String PASSWORD_LENGTH_HINT = MIN_PASSWORD_LENGTH + "–" + MAX_PASSWORD_LENGTH + " characters";
    private static final Duration IDLE_TIMEOUT = Duration.ofMinutes(30);
    private final UserRepository users = new UserRepository();
    private final PasswordHasher passwords = new PasswordHasher();
    private final String dummyHash = passwords.hash("unused local verification value".toCharArray());
    private Account signedIn;
    private Instant lastActivity;
    private Instant nextAttempt = Instant.MIN;

    public synchronized Account login(String username, char[] password) throws SQLException {
        logout();
        if (Instant.now().isBefore(nextAttempt)) throw new IllegalArgumentException("Wait a moment before trying again.");
        validatePasswordLength(password);
        var credential = users.findCredential(username.strip());
        boolean valid = passwords.verify(password, credential == null ? dummyHash : credential.hash());
        if (!valid || credential == null || !credential.account().active()) {
            nextAttempt = Instant.now().plusSeconds(2);
            throw new IllegalArgumentException("Invalid username or password.");
        }
        signedIn = credential.account();
        lastActivity = Instant.now();
        return signedIn;
    }

    public synchronized void logout() {
        signedIn = null;
        lastActivity = null;
    }

    public synchronized Account requireAccount() throws SQLException {
        if (signedIn == null || !Instant.now().isBefore(lastActivity.plus(IDLE_TIMEOUT))) {
            logout();
            throw new UnauthorizedActionException("Sign in to continue.");
        }
        var latest = users.findCredential(signedIn.username());
        if (latest == null || !latest.account().active() || latest.account().role() != signedIn.role()) {
            logout();
            throw new UnauthorizedActionException("Your account access changed. Sign in again.");
        }
        lastActivity = Instant.now();
        return latest.account();
    }

    public void register(String username, String name, String email, char[] password) throws SQLException {
        createAccount(username, name, email, password, false);
    }

    public void bootstrap(String username, String name, String email, char[] password) throws SQLException {
        createAccount(username, name, email, password, true);
    }

    private void createAccount(String username, String name, String email, char[] password, boolean bootstrap) throws SQLException {
        if (!username.strip().matches("[a-zA-Z0-9_.-]{3,64}"))
            throw new IllegalArgumentException("Use 3–64 letters, digits, dots, dashes, or underscores for your username.");
        validateProfile(name, email);
        validatePasswordLength(password);
        try {
            users.register(username.strip(), name.strip(), normalizeEmail(email), passwords.hash(password), bootstrap);
        } catch (SQLException e) {
            if ((e.getErrorCode() & 255) != 19) throw e;
            throw new IllegalArgumentException("That username or email is already in use.");
        }
    }

    public void updateProfile(String name, String email) throws SQLException {
        Account actor = requireAccount();
        validateProfile(name, email);
        try {
            users.updateProfile(actor.id(), name.strip(), normalizeEmail(email));
        } catch (SQLException e) {
            if ((e.getErrorCode() & 255) != 19) throw e;
            throw new IllegalArgumentException("That email is already in use.");
        }
    }

    public List<Account> accounts() throws SQLException {
        requireAdmin();
        return users.list();
    }

    public void setAccess(long accountId, Role role, boolean active) throws SQLException {
        Account actor = requireAdmin();
        var target = users.list().stream().filter(account -> account.id() == accountId).findFirst()
                .orElseThrow(() -> new UserNotFoundException("Account was not found."));
        if (role == null) throw new IllegalArgumentException("Select an account role.");
        if (actor.id() == accountId || target.role() == Role.ADMIN) {
            throw new IllegalArgumentException("You cannot modify administrator access here.");
        }
        if (role == Role.ADMIN) throw new IllegalArgumentException("Administrator promotion is unavailable.");
        users.setAccess(accountId, role, active);
    }

    private Account requireAdmin() throws SQLException {
        Account actor = requireAccount();
        if (actor.role() != Role.ADMIN) throw new UnauthorizedActionException("Administrator access required.");
        return actor;
    }

    private static void validatePasswordLength(char[] password) {
        if (password.length < MIN_PASSWORD_LENGTH || password.length > MAX_PASSWORD_LENGTH)
            throw new IllegalArgumentException("Use a password of " + PASSWORD_LENGTH_HINT + ".");
    }

    private static void validateProfile(String name, String email) {
        if (name.isBlank() || name.strip().length() > 120) throw new IllegalArgumentException("Enter a full name up to 120 characters.");
        String normalized = normalizeEmail(email);
        if (normalized.length() > 254 || !normalized.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"))
            throw new IllegalArgumentException("Enter a valid email address.");
    }

    private static String normalizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}
