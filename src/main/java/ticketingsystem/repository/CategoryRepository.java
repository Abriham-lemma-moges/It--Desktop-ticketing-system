package ticketingsystem.repository;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import ticketingsystem.database.DatabaseConnection;

public final class CategoryRepository {
    public record Category(String name, boolean active) {
        @Override public String toString() {
            return active ? name : name + " · Inactive";
        }
    }

    public List<Category> list() throws SQLException {
        var categories = new ArrayList<Category>();
        try (var connection = DatabaseConnection.getConnection();
             var statement = connection.prepareStatement("SELECT name, active FROM categories ORDER BY name");
             var rows = statement.executeQuery()) {
            while (rows.next()) categories.add(new Category(rows.getString(1), rows.getBoolean(2)));
        }
        return List.copyOf(categories);
    }

    public void save(String name, boolean active) throws SQLException {
        try (var connection = DatabaseConnection.getConnection();
             var statement = connection.prepareStatement("""
                     INSERT INTO categories (name, active) VALUES (?, ?)
                     ON DUPLICATE KEY UPDATE active=?
                     """)) {
            statement.setString(1, name);
            statement.setBoolean(2, active);
            statement.setBoolean(3, active);
            statement.executeUpdate();
        }
    }
}
