package ticketingsystem.repository;

import ticketingsystem.model.TicketType;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import ticketingsystem.database.DatabaseConnection;

public final class CategoryRepository {
    public record Category(String name, boolean active, TicketType type) {
        @Override public String toString() {
            return active ? name : name + " · Inactive";
        }
    }

    public List<Category> list() throws SQLException {
        var categories = new ArrayList<Category>();
        try (var connection = DatabaseConnection.getConnection();
             var statement = connection.prepareStatement("SELECT name, active, ticket_type FROM categories ORDER BY name");
             var rows = statement.executeQuery()) {
            while (rows.next()) categories.add(new Category(rows.getString(1), rows.getBoolean(2), TicketType.valueOf(rows.getString(3))));
        }
        return List.copyOf(categories);
    }

    public void requireActiveCategory(java.sql.Connection connection, String name) throws SQLException {
        try (var query = connection.prepareStatement("SELECT 1 FROM categories WHERE name=? COLLATE BINARY AND active=1")) {
            query.setString(1, name.strip());
            try (var rows = query.executeQuery()) {
                if (!rows.next()) throw new IllegalArgumentException("Select an active category.");
            }
        }
    }

    public void save(String name, boolean active, TicketType type) throws SQLException {
        try (var connection = DatabaseConnection.getConnection();
             var statement = connection.prepareStatement("""
                     INSERT INTO categories (name, active, ticket_type) VALUES (?, ?, ?)
                     ON CONFLICT(name) DO UPDATE SET active=excluded.active WHERE ticket_type=excluded.ticket_type
                     """)) {
            statement.setString(1, name);
            statement.setBoolean(2, active);
            statement.setString(3, type.name());
            if (statement.executeUpdate() != 1) throw new IllegalArgumentException("Existing category types cannot change.");
        }
    }
}
