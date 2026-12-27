package ticketingsystem;

import org.junit.jupiter.api.Test;
import ticketingsystem.manager.TicketManager;
import ticketingsystem.model.*;
import ticketingsystem.model.User;
import ticketingsystem.model.SupportTicket.*;
import ticketingsystem.service.ReportService;
import java.time.Instant;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class DomainTest {
    private SupportTicket row(long id, TicketType type, Priority level, Integer hours) {
        Instant opened = Instant.parse("2026-01-01T00:00:00Z");
        return new SupportTicket(id, 2, 3L, "tech", "Alice", "Lab outage", "Network unavailable",
                type.name(), level, hours == null ? Status.ASSIGNED : Status.RESOLVED, opened, opened,
                hours == null ? null : opened.plusSeconds(hours * 3600L), 0, type);
    }

    @Test void priorityOverridesOnlyBreakTies() {
        var software = row(1, TicketType.SOFTWARE, Priority.HIGH, null);
        var network = row(2, TicketType.NETWORK, Priority.HIGH, null);
        var critical = row(3, TicketType.HARDWARE, Priority.CRITICAL, null);
        assertTrue(Ticket.from(network).calculatePriorityScore() > Ticket.from(software).calculatePriorityScore());
        assertEquals(List.of(critical, network, software), TicketManager.queue(List.of(software, network, critical)));
    }

    @Test void reportsExcludeUnresolvedFromMean() {
        var summary = new ReportService().summarize(List.of(row(1, TicketType.NETWORK, Priority.LOW, 2),
                row(2, TicketType.SOFTWARE, Priority.LOW, 5), row(3, TicketType.HARDWARE, Priority.HIGH, null)), List.of());
        assertEquals(3.5, summary.meanResolutionHours());
        assertEquals(1L, summary.workload().get("tech"));
        assertEquals(3, summary.total());
    }

    @Test void roleDispatch() {
        User student = User.from(new Account(2, "customer", "Alice", "a@example.org", Role.USER, true));
        User technician = User.from(new Account(3, "tech", "Tech", "t@example.org", Role.TECHNICIAN, true));
        User admin = User.from(new Account(4, "owner", "Owner", "o@example.org", Role.ADMIN, true));
        assertInstanceOf(Customer.class, student);
        assertInstanceOf(Technician.class, technician);
        assertInstanceOf(Admin.class, admin);
        assertTrue(student.allows(User.Permission.REOPEN));
        assertFalse(technician.allows(User.Permission.MANAGE));
        assertTrue(admin.allows(User.Permission.MANAGE));
    }
}
