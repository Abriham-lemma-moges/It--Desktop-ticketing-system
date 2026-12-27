package ticketingsystem;

import java.time.Instant;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import ticketingsystem.model.Account;
import ticketingsystem.model.Role;
import ticketingsystem.model.SupportTicket;
import ticketingsystem.model.SupportTicket.Priority;
import ticketingsystem.model.SupportTicket.Status;
import ticketingsystem.model.Ticket;
import ticketingsystem.model.TicketType;
import ticketingsystem.model.User;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static ticketingsystem.model.SupportTicket.Status.*;

class TicketStatusMatrixTest {
    private record Transition(Status from, Status to) {}

    private static final Set<Transition> WORK = Set.of(
            new Transition(ASSIGNED, IN_PROGRESS),
            new Transition(IN_PROGRESS, RESOLVED));
    private static final Set<Transition> REQUESTER = Set.of(
            new Transition(RESOLVED, CLOSED),
            new Transition(RESOLVED, OPEN),
            new Transition(CLOSED, OPEN));

    static Stream<Arguments> actors() {
        return Stream.of(
                Arguments.of("administrator", Role.ADMIN, 1L, true, true),
                Arguments.of("requester", Role.USER, 2L, false, true),
                Arguments.of("assigned technician", Role.TECHNICIAN, 3L, true, false),
                Arguments.of("other customer", Role.USER, 4L, false, false),
                Arguments.of("other technician", Role.TECHNICIAN, 5L, false, false));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("actors")
    void checksEveryStatusPair(String actor, Role role, long id, boolean canWork, boolean canCloseOrReopen) {
        User user = User.from(new Account(id, "alex", "Alex", "alex@example.org", role, true));
        for (Status from : Status.values()) {
            Ticket ticket = ticketIn(from);
            for (Status to : Status.values()) {
                Transition pair = new Transition(from, to);
                boolean expected = (canWork && WORK.contains(pair))
                        || (canCloseOrReopen && REQUESTER.contains(pair));
                assertEquals(expected, ticket.permits(user, to), actor + ": " + from + " -> " + to);
            }
        }
    }

    private static Ticket ticketIn(Status status) {
        boolean assigned = status != OPEN;
        Instant resolved = status == RESOLVED || status == CLOSED ? Instant.EPOCH : null;
        return Ticket.from(new SupportTicket(1, 2, assigned ? 3L : null, assigned ? "tech" : null,
                "Requester", "Printer", "Paper feed fails", "Hardware", Priority.MEDIUM, status,
                Instant.EPOCH, Instant.EPOCH, resolved, 0, TicketType.HARDWARE));
    }
}
