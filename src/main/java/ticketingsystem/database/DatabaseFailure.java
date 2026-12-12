package ticketingsystem.database;

import java.sql.SQLException;

public enum DatabaseFailure {
    BUSY("The database is busy. Retry in a few seconds."),
    STORAGE("Check free space and write access to your application data folder."),
    INVALID("The database cannot be read. Preserve it and restore a verified backup."),
    CONSTRAINT("The change conflicts with an existing record. Refresh and try again."),
    OTHER("Database operation failed. Check the application version and data folder.");

    private final String message;
    DatabaseFailure(String message) { this.message = message; }
    public String message() { return message; }

    public static DatabaseFailure from(SQLException e) {
        return switch (e.getErrorCode() & 255) {
            case 5, 6 -> BUSY;
            case 8, 10, 13, 14 -> STORAGE;
            case 11, 26 -> INVALID;
            case 19 -> CONSTRAINT;
            default -> OTHER;
        };
    }
}
