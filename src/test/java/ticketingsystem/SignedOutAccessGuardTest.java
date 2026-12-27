package ticketingsystem;

import java.nio.file.Path;
import java.time.YearMonth;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.api.io.TempDir;
import ticketingsystem.database.DatabaseInitializer;
import ticketingsystem.exception.UnauthorizedActionException;
import ticketingsystem.model.Role;
import ticketingsystem.model.TicketType;
import ticketingsystem.service.AuthService;
import ticketingsystem.service.TicketService;

import static org.junit.jupiter.api.Assertions.*;

class SignedOutAccessGuardTest {
    private String previous;
    private AuthService admin;
    private long requesterId;

    @BeforeEach
    void initialize(@TempDir Path directory) throws Exception {
        previous = System.setProperty("helpdesk.data", directory.toString());
        assertTrue(DatabaseInitializer.initialize());
        char[] password = "Test password 42".toCharArray();
        admin = new AuthService();
        admin.bootstrap("owner", "Owner", "owner@example.org", password);
        admin.register("alex", "Alex Smith", "alex@example.org", password);
        admin.login("owner", password);
        requesterId = admin.accounts().stream()
                .filter(account -> account.username().equals("alex"))
                .findFirst().orElseThrow().id();
    }

    @AfterEach
    void restore() {
        if (previous == null) System.clearProperty("helpdesk.data");
        else System.setProperty("helpdesk.data", previous);
    }

    @Test
    void newSessionCannotUseAnotherSessionsAdministratorAccess() {
        AuthService guest = new AuthService();
        verifySignedOut(guest, new TicketService(guest));
    }

    @Test
    void logoutRevokesAccessForExistingServices() {
        TicketService desk = new TicketService(admin);
        admin.logout();
        verifySignedOut(admin, desk);
    }

    private void verifySignedOut(AuthService auth, TicketService desk) {
        assertAll(
                () -> requiresLogin(auth::requireAccount),
                () -> requiresLogin(auth::accounts),
                () -> requiresLogin(() -> auth.updateProfile("New Name", "new@example.org")),
                () -> requiresLogin(() -> auth.setAccess(requesterId, Role.TECHNICIAN, true)),
                () -> requiresLogin(() -> auth.setAccess(requesterId, Role.USER, false)),
                () -> requiresLogin(desk::activity),
                () -> requiresLogin(desk::dashboard),
                () -> requiresLogin(desk::auditLog),
                () -> requiresLogin(() -> desk.exportCsv(YearMonth.of(2026, 1))),
                () -> requiresLogin(() -> desk.categories(true)),
                () -> requiresLogin(() -> desk.saveCategory("Printers", true, TicketType.HARDWARE)));
    }

    private static void requiresLogin(Executable operation) {
        var error = assertThrows(UnauthorizedActionException.class, operation);
        assertEquals("Sign in to continue.", error.getMessage());
    }
}
