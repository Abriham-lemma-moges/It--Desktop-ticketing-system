package ticketingsystem.database;

import java.io.IOException;
import java.nio.file.*;
import java.sql.*;
import org.sqlite.SQLiteConfig;

public final class DatabaseConnection {
    private DatabaseConnection() {}

    public static Path file() {
        String override = System.getProperty("helpdesk.data");
        String local = System.getenv("LOCALAPPDATA");
        Path dir = override != null ? Path.of(override)
                : local != null && !local.isBlank() ? windowsData(local)
                : Path.of(System.getProperty("user.home"), ".ithelpdesk");
        return dir.toAbsolutePath().resolve("helpdesk.db");
    }

    private static Path windowsData(String local) {
        Path data = Path.of(local, "ITHelpDeskData");
        Path legacy = Path.of(local, "ITHelpDesk");
        // Source launches before the installer migration must still see existing accounts.
        if (Files.notExists(data.resolve("helpdesk.db")) && Files.isRegularFile(legacy.resolve("helpdesk.db")))
            return legacy;
        return data;
    }

    public static Connection getConnection() throws SQLException {
        Path db = file();
        try {
            Files.createDirectories(db.getParent());
        } catch (IOException e) {
            throw new SQLException("Cannot open data folder", null, 14, e);
        }
        SQLiteConfig config = new SQLiteConfig();
        config.enforceForeignKeys(true);
        config.setBusyTimeout(5000);
        config.setTransactionMode(SQLiteConfig.TransactionMode.IMMEDIATE);
        return config.createConnection("jdbc:sqlite:" + db);
    }
}
