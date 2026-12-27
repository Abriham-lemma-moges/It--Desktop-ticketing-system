package ticketingsystem.service;

import java.time.Duration;
import java.time.Instant;
import ticketingsystem.model.SupportTicket;
import ticketingsystem.model.SupportTicket.Priority;

public final class SlaPolicy {
    public enum Band { WITHIN, AT_RISK, BREACHED }

    private SlaPolicy() {}

    public static Duration target(Priority priority) {
        return Duration.ofHours(switch (priority) {
            case CRITICAL -> 4;
            case HIGH -> 24;
            case MEDIUM -> 48;
            case LOW -> 72;
        });
    }

    public static Instant deadline(SupportTicket ticket) {
        return ticket.created().plus(target(ticket.priority()));
    }

    public static boolean isOverdue(SupportTicket ticket, Instant now) {
        return ticket.resolved() == null && now.isAfter(deadline(ticket));
    }

    public static Band classify(SupportTicket ticket, Instant now) {
        if (ticket.resolved() != null)
            return ticket.resolved().isAfter(deadline(ticket)) ? Band.BREACHED : Band.WITHIN;
        if (isOverdue(ticket, now)) return Band.BREACHED;
        Duration warning = target(ticket.priority()).multipliedBy(4).dividedBy(5);
        if (!now.isBefore(ticket.created().plus(warning))) return Band.AT_RISK;
        return Band.WITHIN;
    }
}
