package ticketingsystem.repository;

import ticketingsystem.database.DatabaseConnection;
import ticketingsystem.model.Account;
import ticketingsystem.model.Role;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public final class UserRepository {
    public record Credential(Account account, String hash) {}

    public Credential findCredential(String username) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT * FROM users WHERE username = ?")) {
            statement.setString(1, username);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? new Credential(account(rows), rows.getString("password_hash")) : null;
            }
        }
    }

    public void register(String username, String name, String email, String hash) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO users (username, full_name, email, password_hash) VALUES (?, ?, ?, ?)")) {
            statement.setString(1, username);
            statement.setString(2, name);
            statement.setString(3, email);
            statement.setString(4, hash);
            statement.executeUpdate();
        }
    }

    public List<Account> list() throws SQLException {
        List<Account> accounts = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT id, username, full_name, email, role, active FROM users ORDER BY username");
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) accounts.add(account(rows));
        }
        return List.copyOf(accounts);
    }

    public void setAccess(long id, Role role, boolean active) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement("UPDATE users SET role=?, active=? WHERE id=?")) {
            statement.setString(1, role.name());
            statement.setBoolean(2, active);
            statement.setLong(3, id);
            if (statement.executeUpdate() == 0) throw new IllegalArgumentException("Account was not found.");
        }
    }

    public void updateProfile(long id, String name, String email) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement("UPDATE users SET full_name=?, email=? WHERE id=?")) {
            statement.setString(1, name);
            statement.setString(2, email);
            statement.setLong(3, id);
            statement.executeUpdate();
        }
    }

    private static Account account(ResultSet rows) throws SQLException {
        return new Account(rows.getLong("id"), rows.getString("username"), rows.getString("full_name"),
                rows.getString("email"), Role.valueOf(rows.getString("role")), rows.getBoolean("active"));
    }
}
