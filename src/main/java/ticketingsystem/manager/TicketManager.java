package ticketingsystem.manager;

import java.util.*;
import ticketingsystem.model.*;

public final class TicketManager {
    private TicketManager() {}

    public static List<SupportTicket> queue(List<SupportTicket> rows) {
        var tickets = new ArrayList<Ticket>();
        for (SupportTicket row : rows) tickets.add(Ticket.from(row));
        tickets.sort(Comparator.comparing((Ticket t) -> t.snapshot().resolved() != null)
                .thenComparing(Comparator.comparingInt(Ticket::calculatePriorityScore).reversed())
                .thenComparing(t -> t.snapshot().created()).thenComparingLong(t -> t.snapshot().id()));
        return tickets.stream().map(Ticket::snapshot).toList();
    }
}
