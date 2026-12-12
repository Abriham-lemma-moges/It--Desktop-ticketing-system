package ticketingsystem.model;

public final class SoftwareTicket extends Ticket {
    SoftwareTicket(SupportTicket row) { super(row); }
    @Override public int calculatePriorityScore() { return score("crash", "cannot launch", "data loss"); }
}
