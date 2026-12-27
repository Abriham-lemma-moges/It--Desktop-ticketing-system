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

    public void register(String username, String name, String email, String hash, boolean bootstrap) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     """
                     INSERT INTO users(username,full_name,email,password_hash,role)
                     SELECT ?,?,?,?,? WHERE NOT EXISTS(SELECT 1 FROM users) = ?
                     """)) {
            statement.setString(1, username);
            statement.setString(2, name);
            statement.setString(3, email);
            statement.setString(4, hash);
            statement.setString(5, bootstrap ? "ADMIN" : "USER");
            statement.setBoolean(6, bootstrap);
            if (statement.executeUpdate() != 1)
                throw new IllegalArgumentException("Setup state changed. Restart the application.");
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

    public static void verifyActor(Connection connection, Account actor) throws SQLException {
        try (var query = connection.prepareStatement("SELECT 1 FROM users WHERE id=? AND role=? AND active=1")) {
            query.setLong(1, actor.id());
            query.setString(2, actor.role().name());
            try (var rows = query.executeQuery()) {
                if (!rows.next()) throw new ticketingsystem.exception.UnauthorizedActionException("Account access changed. Sign in again.");
            }
        }
    }

    public void setAccess(long id, Role role, boolean active) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement("UPDATE users SET role=?, active=? WHERE id=? AND role!='ADMIN' "
                     + "AND ((?='TECHNICIAN' AND ?=1) OR NOT EXISTS (SELECT 1 FROM tickets "
                     + "WHERE assignee_id=users.id AND status IN ('ASSIGNED','IN_PROGRESS')))")) {
            statement.setString(1, role.name());
            statement.setBoolean(2, active);
            statement.setLong(3, id);
            statement.setString(4, role.name());
            statement.setBoolean(5, active);
            if (statement.executeUpdate() == 0) throw new IllegalArgumentException("Reassign outstanding work before changing access.");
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
