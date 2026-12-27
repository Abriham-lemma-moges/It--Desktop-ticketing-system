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

    public static Band classify(SupportTicket ticket, Instant now) {
        Duration target = target(ticket.priority());
        boolean resolved = ticket.resolved() != null;
        Duration elapsed = Duration.between(ticket.created(), resolved ? ticket.resolved() : now);
        if (elapsed.compareTo(target) > 0) return Band.BREACHED;
        if (!resolved && elapsed.compareTo(target.multipliedBy(4).dividedBy(5)) >= 0) return Band.AT_RISK;
        return Band.WITHIN;
    }
}
