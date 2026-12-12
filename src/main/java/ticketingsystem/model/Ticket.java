package ticketingsystem.model;

import ticketingsystem.exception.*;
import ticketingsystem.model.SupportTicket.Status;
import ticketingsystem.model.User.Permission;
import java.util.*;

public abstract sealed class Ticket implements Assignable permits HardwareTicket, SoftwareTicket, NetworkTicket {
    private final SupportTicket row;
    protected Ticket(SupportTicket row) { this.row = Objects.requireNonNull(row); }

    public static Ticket from(SupportTicket row) {
        return switch (row.type()) {
            case HARDWARE -> new HardwareTicket(row);
            case SOFTWARE -> new SoftwareTicket(row);
            case NETWORK -> new NetworkTicket(row);
        };
    }

    public final SupportTicket snapshot() { return row; }
    public abstract int calculatePriorityScore();

    // Impact indicators only break ties within a selected priority level.
    protected final int score(String... indicators) {
        String text = (row.title() + " " + row.description()).toLowerCase(Locale.ROOT);
        return (row.priority().ordinal() + 1) * 10 + (Arrays.stream(indicators).anyMatch(text::contains) ? 1 : 0);
    }

    @Override public final boolean canAssign(User actor) {
        return actor.allows(Permission.MANAGE) && row.status() != Status.CLOSED && row.status() != Status.RESOLVED;
    }

    @Override public final void validateAssignment(User actor, long technicianId) {
        if (!actor.allows(Permission.MANAGE)) throw new UnauthorizedActionException("Administrator access required.");
        if (!canAssign(actor)) throw new InvalidTicketStateException("Reopen the ticket before assigning it.");
        if (Objects.equals(row.assigneeId(), technicianId))
            throw new InvalidTicketStateException("This technician is already assigned.");
    }

    public final boolean permits(User actor, Status next) {
        if (!actor.canRead(row)) return false;
        return switch (row.status()) {
            case OPEN -> false;
            case ASSIGNED -> next == Status.IN_PROGRESS && actor.allows(Permission.WORK);
            case IN_PROGRESS -> next == Status.RESOLVED && actor.allows(Permission.WORK);
            case RESOLVED -> next == Status.CLOSED && actor.allows(Permission.CLOSE)
                    || next == Status.OPEN && actor.allows(Permission.REOPEN);
            case CLOSED -> next == Status.OPEN && actor.allows(Permission.REOPEN);
        };
    }
}
