package ticketingsystem.exception;

public final class UnauthorizedActionException extends SecurityException {
    public UnauthorizedActionException(String message) { super(message); }
}
