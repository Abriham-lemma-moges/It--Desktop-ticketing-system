package ticketingsystem.model;

public final class HardwareTicket extends Ticket {
    HardwareTicket(SupportTicket row) { super(row); }
    @Override public int calculatePriorityScore() { return score("unusable", "won’t start", "no power"); }
}
