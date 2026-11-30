
package ticketingsystem.manager;

import java.util.ArrayList;

import ticketingsystem.model.Ticket;

public class TicketManager {

    private ArrayList<Ticket> tickets;

    public TicketManager() {
        tickets = new ArrayList<>();
    }

    public void createTicket(Ticket ticket) {
        if (ticket != null && ticket.isValidTicket()) {
            tickets.add(ticket);
        }
    }

    public ArrayList<Ticket> getAllTickets() {
        return new ArrayList<>(tickets);
    }

    public Ticket findTicketById(int ticketId) {

        for (Ticket ticket : tickets) {
            if (ticket.getTicketId() == ticketId) {
                return ticket;
            }
        }

        return null;
    }

    public boolean updateTicketStatus(int ticketId, String newStatus) {

        Ticket ticket = findTicketById(ticketId);

        if (ticket != null) {
            ticket.setStatus(newStatus);
            return true;
        }

        return false;
    }

    public boolean deleteTicket(int ticketId) {

        Ticket ticket = findTicketById(ticketId);

        if (ticket != null) {
            tickets.remove(ticket);
            return true;
        }

        return false;
    }
}
