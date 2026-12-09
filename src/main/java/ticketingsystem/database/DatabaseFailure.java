package ticketingsystem.database;

import java.sql.SQLException;

public enum DatabaseFailure {
    MISSING_CREDENTIALS("Set DB_USER and DB_PASSWORD in the terminal that starts the app, then restart it."),
    INVALID_URL("DB_URL must be a MySQL JDBC URL. Remove it to use the local ticketing_system database."),
    ACCESS_DENIED("MySQL rejected the application credentials. Check the account, password, and allowed host."),
    MISSING_DATABASE("The MySQL database was not found. Check DB_URL and apply the database setup scripts."),
    MISSING_TABLE("A required database table is missing. Check the selected database and apply the schema script."),
    MISSING_COLUMN("The database schema does not match this app. Compare its tables with the setup script."),
    PERMISSION_DENIED("The MySQL application account lacks a required permission. Check its grants in the setup guide."),
    CONNECTION_FAILED("Could not connect to MySQL. Check the server, JDBC endpoint, and TLS settings."),
    OTHER("Database operation failed. Check the application log for the SQL state and error code.");

    private final String message;

    DatabaseFailure(String message) {
        this.message = message;
    }

    public String message() {
        return message;
    }

    public static DatabaseFailure from(SQLException error) {
        if (error instanceof ConfigurationException configuration) return configuration.failure;
        return switch (error.getErrorCode()) {
            case 1045 -> ACCESS_DENIED;
            case 1049 -> MISSING_DATABASE;
            case 1146 -> MISSING_TABLE;
            case 1054 -> MISSING_COLUMN;
            case 1044, 1142, 1143 -> PERMISSION_DENIED;
            default -> error.getSQLState() != null && error.getSQLState().startsWith("08")
                    ? CONNECTION_FAILED : OTHER;
        };
    }

    static final class ConfigurationException extends SQLException {
        private final DatabaseFailure failure;

        ConfigurationException(DatabaseFailure failure) {
            super(failure.message(), "08001");
            this.failure = failure;
        }
    }
}
