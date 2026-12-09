package ticketingsystem.database;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public final class DatabaseConnection {
    private static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3306/ticketing_system?connectionTimeZone=UTC"
            + "&forceConnectionTimeZoneToSession=true&connectTimeout=5000&socketTimeout=10000";

    private DatabaseConnection() {}

    public static Connection getConnection() throws SQLException {
        return connect(System.getenv("DB_USER"), System.getenv("DB_PASSWORD"), System.getenv("DB_URL"));
    }

    static Connection connect(String user, String password, String configuredUrl) throws SQLException {
        if (user == null || user.isBlank() || password == null || password.isEmpty()) {
            throw new DatabaseFailure.ConfigurationException(DatabaseFailure.MISSING_CREDENTIALS);
        }
        String url = configuredUrl == null || configuredUrl.isBlank() ? DEFAULT_URL : configuredUrl;
        if (!url.startsWith("jdbc:mysql:")) {
            throw new DatabaseFailure.ConfigurationException(DatabaseFailure.INVALID_URL);
        }
        return DriverManager.getConnection(url, user, password);
    }
}
