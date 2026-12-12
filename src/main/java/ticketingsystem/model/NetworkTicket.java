package ticketingsystem.model;

public final class NetworkTicket extends Ticket {
    NetworkTicket(SupportTicket row) { super(row); }
    @Override public int calculatePriorityScore() { return score("outage", "entire lab", "campus-wide"); }
}
