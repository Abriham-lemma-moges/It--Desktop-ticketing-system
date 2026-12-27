package ticketingsystem;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import ticketingsystem.model.SupportTicket;
import ticketingsystem.model.SupportTicket.Priority;
import ticketingsystem.model.SupportTicket.Status;
import ticketingsystem.model.TicketType;
import ticketingsystem.service.SlaPolicy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static ticketingsystem.service.SlaPolicy.Band.*;

class SlaDeadlineTest {
    private static final Instant CREATED = Instant.parse("2026-01-01T00:00:00Z");

    @ParameterizedTest
    @CsvSource({"CRITICAL,4", "HIGH,24", "MEDIUM,48", "LOW,72"})
    void checksWarningAndOverdueBoundaries(Priority priority, int hours) {
        Duration limit = Duration.ofHours(hours);
        assertEquals(limit, SlaPolicy.target(priority));
        Instant warning = CREATED.plus(limit.multipliedBy(4).dividedBy(5));
        Instant deadline = CREATED.plus(limit);
        SupportTicket open = ticket(priority, null);
        assertEquals(WITHIN, SlaPolicy.classify(open, warning.minusMillis(1)));
        assertEquals(AT_RISK, SlaPolicy.classify(open, warning));
        assertEquals(AT_RISK, SlaPolicy.classify(open, deadline));
        assertEquals(BREACHED, SlaPolicy.classify(open, deadline.plusMillis(1)));
    }

    @ParameterizedTest
    @CsvSource({"CRITICAL,4", "HIGH,24", "MEDIUM,48", "LOW,72"})
    void resolutionFreezesTheOutcome(Priority priority, int hours) {
        Instant deadline = CREATED.plus(Duration.ofHours(hours));
        Instant later = deadline.plus(Duration.ofDays(30));
        assertEquals(WITHIN, SlaPolicy.classify(ticket(priority, deadline), later));
        assertEquals(BREACHED, SlaPolicy.classify(ticket(priority, deadline.plusMillis(1)), later));
    }

    private static SupportTicket ticket(Priority priority, Instant resolved) {
        return new SupportTicket(1, 2, resolved == null ? null : 3L, null, "Student", "Network outage",
                "No connection", "Network", priority, resolved == null ? Status.OPEN : Status.RESOLVED,
                CREATED, CREATED, resolved, 0, TicketType.NETWORK);
    }
}
