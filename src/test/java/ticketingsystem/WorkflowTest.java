package ticketingsystem;

import org.junit.jupiter.api.Test;
import ticketingsystem.model.Account;
import ticketingsystem.model.Role;
import ticketingsystem.model.SupportTicket;
import ticketingsystem.model.SupportTicket.Priority;
import ticketingsystem.model.SupportTicket.Status;
import ticketingsystem.security.PasswordHasher;
import ticketingsystem.service.TicketService;
import static org.junit.jupiter.api.Assertions.*;

class WorkflowTest {
    @Test void passwordHashesAreSaltedAndVerified() {
        var hasher = new PasswordHasher();
        char[] password = "example long password for test".toCharArray();
        String stored = hasher.hash(password);
        assertNotEquals(stored, hasher.hash(password));
        assertTrue(hasher.verify(password, stored));
        assertFalse(hasher.verify("wrong".toCharArray(), stored));
        assertFalse(hasher.verify(password, "invalid"));
    }

    @Test void validityMatchesCreationRequirements() {
        assertDoesNotThrow(() -> TicketService.validate("Printer", "Paper feed fails", "Hardware", Priority.HIGH));
        assertThrows(IllegalArgumentException.class, () -> TicketService.validate("x", "Paper feed fails", "Hardware", Priority.HIGH));
        assertThrows(IllegalArgumentException.class, () -> TicketService.validate("Printer", "Paper feed fails", " ", Priority.HIGH));
        assertThrows(IllegalArgumentException.class, () -> TicketService.validate("Printer", "Paper feed fails", "Hardware", null));
    }

    @Test void workflowRequiresAssignment() {
        var ticket = new SupportTicket(1, 2, null, null, "Requester", "Printer", "Paper feed fails", "Hardware",
                Priority.HIGH, Status.OPEN, null, null, null, 0, ticketingsystem.model.TicketType.HARDWARE);
        var domain = ticketingsystem.model.Ticket.from(ticket);
        var admin = ticketingsystem.model.User.from(account(1, Role.ADMIN));
        assertTrue(domain.canAssign(admin));
        assertFalse(domain.permits(admin, Status.IN_PROGRESS));
        assertFalse(domain.permits(admin, Status.RESOLVED));
    }

    @Test void editingDependsOnRoleOwnershipAndStatus() {
        var ticket = new SupportTicket(1, 2, 3L, "tech", "Requester", "Printer", "Paper feed fails", "Hardware",
                Priority.HIGH, Status.OPEN, null, null, null, 0, ticketingsystem.model.TicketType.HARDWARE);
        assertTrue(TicketService.canEdit(account(2, Role.USER), ticket));
        assertFalse(TicketService.canEdit(account(4, Role.USER), ticket));
        assertFalse(TicketService.canEdit(account(3, Role.TECHNICIAN), ticket));
        assertTrue(TicketService.canEdit(account(1, Role.ADMIN), ticket));
    }

    @Test void slaMeasuresElapsedTimeAndUsesTheRecordedResolution() {
        var opened = java.time.Instant.parse("2026-12-01T08:00:00Z");
        var pending = new SupportTicket(1, 2, null, null, "Requester", "Network", "Connection unavailable",
                "Connectivity", Priority.CRITICAL, Status.OPEN, opened, opened, null, 0, ticketingsystem.model.TicketType.NETWORK);
        var resolved = new SupportTicket(2, 2, null, null, "Requester", "Network", "Connection restored",
                "Connectivity", Priority.CRITICAL, Status.RESOLVED, opened, opened, opened.plusSeconds(7200), 0, ticketingsystem.model.TicketType.NETWORK);
        assertEquals(ticketingsystem.service.SlaPolicy.Band.AT_RISK,
                ticketingsystem.service.SlaPolicy.classify(pending, opened.plusSeconds(12000)));
        assertEquals(ticketingsystem.service.SlaPolicy.Band.BREACHED,
                ticketingsystem.service.SlaPolicy.classify(pending, opened.plusSeconds(14401)));
        assertEquals(ticketingsystem.service.SlaPolicy.Band.WITHIN,
                ticketingsystem.service.SlaPolicy.classify(resolved, opened.plusSeconds(86400)));
    }

    private static Account account(long id, Role role) {
        return new Account(id, "test", "Test", "test@example.org", role, true);
    }
}
