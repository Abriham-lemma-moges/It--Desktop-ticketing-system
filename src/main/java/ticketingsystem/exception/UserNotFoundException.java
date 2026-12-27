package ticketingsystem.exception;

public final class UserNotFoundException extends IllegalArgumentException {
    public UserNotFoundException(String message) { super(message); }
}
