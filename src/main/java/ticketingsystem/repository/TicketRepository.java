package ticketingsystem.repository;

import ticketingsystem.database.DatabaseConnection;
import ticketingsystem.model.Account;
import ticketingsystem.model.TicketActivity;
import ticketingsystem.model.SupportTicket;
import ticketingsystem.model.SupportTicket.Priority;
import ticketingsystem.model.SupportTicket.Status;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public final class TicketRepository {
    private static final String SELECT = """
            SELECT t.*, u.username AS technician, requester.full_name AS requester FROM tickets t
            LEFT JOIN users u ON u.id=t.assignee_id
            JOIN users requester ON requester.id=t.requester_id
            """;

    public List<SupportTicket> list(Account actor) throws SQLException {
        String scope = scope(actor);
        List<SupportTicket> tickets = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(SELECT + scope + " ORDER BY t.created_at DESC, t.id DESC")) {
            if (!scope.isEmpty()) statement.setLong(1, actor.id());
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) tickets.add(read(rows));
            }
        }
        return List.copyOf(tickets);
    }

    public ticketingsystem.model.DashboardSummary summary(Account actor) throws SQLException {
        String scope = scope(actor);
        var counts = new java.util.EnumMap<Status, Long>(Status.class);
        long total = 0;
        long urgent = 0;
        long resolved = 0;
        double minutes = 0;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT status, COUNT(*), SUM(priority IN ('HIGH','CRITICAL')), COUNT(resolved_at),
                            SUM(TIMESTAMPDIFF(MINUTE, created_at, resolved_at))
                     FROM tickets t
                     """ + scope + " GROUP BY status")) {
            if (!scope.isEmpty()) statement.setLong(1, actor.id());
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    long count = rows.getLong(2);
                    counts.put(Status.valueOf(rows.getString(1)), count);
                    total += count;
                    urgent += rows.getLong(3);
                    resolved += rows.getLong(4);
                    minutes += rows.getDouble(5);
                }
            }
        }
        return new ticketingsystem.model.DashboardSummary(total, java.util.Map.copyOf(counts), urgent,
                resolved == 0 ? null : minutes / resolved / 60);
    }

    private static String scope(Account actor) {
        return switch (actor.role()) {
            case ADMIN -> "";
            case TECHNICIAN -> " WHERE t.assignee_id=?";
            case USER -> " WHERE t.requester_id=?";
        };
    }

    public List<TicketActivity> activity(Account actor) throws SQLException {
        String scope = scope(actor);
        List<TicketActivity> activity = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT e.id, t.id, t.title, u.full_name, e.kind, e.created_at
                     FROM ticket_events e JOIN tickets t ON e.ticket_id=t.id JOIN users u ON e.actor_id=u.id
                     """ + scope + " ORDER BY e.id DESC LIMIT 100")) {
            if (!scope.isEmpty()) statement.setLong(1, actor.id());
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) activity.add(new TicketActivity(rows.getLong(1), rows.getLong(2),
                        rows.getString(3), rows.getString(4), rows.getString(5), rows.getTimestamp(6).toInstant()));
            }
        }
        return List.copyOf(activity);
    }

    public SupportTicket locked(Connection connection, long id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(SELECT + " WHERE t.id=? FOR UPDATE")) {
            statement.setLong(1, id);
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) throw new IllegalArgumentException("Ticket was not found.");
                return read(rows);
            }
        }
    }

    public long create(Connection connection, long requester, String title, String description,
                       String category, Priority priority) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO tickets (requester_id,title,description,category,priority) VALUES (?,?,?,?,?)",
                Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, requester);
            statement.setString(2, title);
            statement.setString(3, description);
            statement.setString(4, category);
            statement.setString(5, priority.name());
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("Ticket ID was not generated.");
                return keys.getLong(1);
            }
        }
    }

    public void edit(Connection connection, long id, String title, String description,
                     String category, Priority priority) throws SQLException {
        update(connection, id, "title=?,description=?,category=?,priority=?", title, description, category, priority.name());
    }

    public void assign(Connection connection, long id, long technician) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT id FROM users WHERE id=? AND role='TECHNICIAN' AND active=TRUE FOR UPDATE")) {
            statement.setLong(1, technician);
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) throw new IllegalArgumentException("Select an active technician.");
            }
        }
        update(connection, id, "assignee_id=?", technician);
    }

    public void status(Connection connection, long id, Status status) throws SQLException {
        String timestamp = switch (status) {
            case OPEN -> ",resolved_at=NULL";
            case RESOLVED -> ",resolved_at=CURRENT_TIMESTAMP";
            default -> "";
        };
        update(connection, id, "status=?" + timestamp, status.name());
    }

    public void touch(Connection connection, long id) throws SQLException {
        update(connection, id, "");
    }

    private static void update(Connection connection, long id, String fields, Object... values) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE tickets SET " + (fields.isEmpty() ? "" : fields + ",")
                        + "updated_at=CURRENT_TIMESTAMP,version=version+1 WHERE id=?")) {
            for (int index = 0; index < values.length; index++) statement.setObject(index + 1, values[index]);
            statement.setLong(values.length + 1, id);
            statement.executeUpdate();
        }
    }

    public void event(Connection connection, long id, long actor, String kind, String detail) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO ticket_events (ticket_id,actor_id,kind,detail) VALUES (?,?,?,?)")) {
            statement.setLong(1, id);
            statement.setLong(2, actor);
            statement.setString(3, kind);
            statement.setString(4, detail);
            statement.executeUpdate();
        }
    }

    public List<String> history(Connection connection, long id) throws SQLException {
        List<String> history = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT e.created_at, u.username, e.kind, e.detail FROM ticket_events e
                JOIN users u ON u.id=e.actor_id WHERE e.ticket_id=? ORDER BY e.id
                """)) {
            statement.setLong(1, id);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) history.add(rows.getTimestamp(1).toInstant() + " · " + rows.getString(2)
                        + " · " + rows.getString(3) + "\n" + rows.getString(4));
            }
        }
        return List.copyOf(history);
    }

    private static SupportTicket read(ResultSet rows) throws SQLException {
        Timestamp resolved = rows.getTimestamp("resolved_at");
        return new SupportTicket(rows.getLong("id"), rows.getLong("requester_id"),
                rows.getObject("assignee_id", Long.class), rows.getString("technician"), rows.getString("requester"),
                rows.getString("title"), rows.getString("description"), rows.getString("category"),
                Priority.valueOf(rows.getString("priority")), Status.valueOf(rows.getString("status")),
                rows.getTimestamp("created_at").toInstant(), rows.getTimestamp("updated_at").toInstant(),
                resolved == null ? null : resolved.toInstant(), rows.getLong("version"));
    }
}
