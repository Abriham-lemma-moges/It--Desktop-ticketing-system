package ticketingsystem.exception;

public final class InvalidTicketStateException extends IllegalArgumentException {
    public InvalidTicketStateException(String message) { super(message); }
}
