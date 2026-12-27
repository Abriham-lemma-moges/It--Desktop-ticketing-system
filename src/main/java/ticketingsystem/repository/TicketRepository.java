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
            SELECT t.*, c.ticket_type, u.username AS technician, requester.full_name AS requester FROM tickets t
            JOIN categories c ON c.name=t.category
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

    private static String scope(Account actor) {
        return switch (actor.role()) {
            case ADMIN -> "";
            case TECHNICIAN -> " WHERE t.assignee_id=?";
            case USER -> " WHERE t.requester_id=?";
        };
    }

    public List<TicketActivity> activity(Account actor) throws SQLException {
        return feed(actor, " LIMIT 100");
    }

    public List<TicketActivity> allActivity(Account actor) throws SQLException {
        return feed(actor, "");
    }

    private List<TicketActivity> feed(Account actor, String limit) throws SQLException {
        String scope = scope(actor);
        List<TicketActivity> activity = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT e.id, t.id, t.title, u.full_name, e.kind, e.created_at
                     FROM ticket_events e JOIN tickets t ON e.ticket_id=t.id JOIN users u ON e.actor_id=u.id
                     """ + scope + " ORDER BY e.id DESC" + limit)) {
            if (!scope.isEmpty()) statement.setLong(1, actor.id());
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) activity.add(new TicketActivity(rows.getLong(1), rows.getLong(2),
                        rows.getString(3), rows.getString(4), rows.getString(5), java.time.Instant.ofEpochMilli(rows.getLong(6))));
            }
        }
        return List.copyOf(activity);
    }

    public SupportTicket locked(Connection connection, long id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(SELECT + " WHERE t.id=?")) {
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
                "INSERT INTO tickets (requester_id,title,description,category,priority) VALUES (?,?,?,?,?) RETURNING id")) {
            statement.setLong(1, requester);
            statement.setString(2, title);
            statement.setString(3, description);
            statement.setString(4, category);
            statement.setString(5, priority.name());
            try (ResultSet keys = statement.executeQuery()) {
                if (!keys.next()) throw new SQLException("Ticket ID was not generated.");
                return keys.getLong(1);
            }
        }
    }

    public void edit(Connection connection, long id, String title, String description,
                     String category, Priority priority) throws SQLException {
        update(connection, id, "title=?,description=?,category=?,priority=?", title, description, category, priority.name());
    }

    public boolean eligible(Connection connection, Long id) throws SQLException {
        if (id == null) return false;
        try (var query = connection.prepareStatement("SELECT 1 FROM users WHERE id=? AND role='TECHNICIAN' AND active=1")) {
            query.setLong(1, id);
            try (var result = query.executeQuery()) { return result.next(); }
        }
    }

    public long leastBusy(Connection connection, Long previous) throws SQLException {
        try (var query = connection.prepareStatement("""
                SELECT u.id FROM users u LEFT JOIN tickets t
                  ON t.assignee_id=u.id AND t.status IN ('ASSIGNED','IN_PROGRESS')
                WHERE u.active=1 AND u.role='TECHNICIAN' AND u.id IS NOT ?
                GROUP BY u.id ORDER BY count(t.id), u.id LIMIT 1
                """)) {
            query.setObject(1, previous);
            try (var rows = query.executeQuery()) {
                if (!rows.next()) throw new IllegalArgumentException("No other active technician is available.");
                return rows.getLong(1);
            }
        }
    }

    public void state(Connection connection, SupportTicket ticket, long actor, Status next, Long technician,
                      String reason) throws SQLException {
        Long resolved = switch (next) {
            case RESOLVED -> Long.valueOf(System.currentTimeMillis());
            case CLOSED -> ticket.resolved().toEpochMilli();
            default -> null;
        };
        update(connection, ticket.id(), "status=?,assignee_id=?,resolved_at=?,closed_at=?",
                next.name(), technician, resolved, next == Status.CLOSED ? System.currentTimeMillis() : null);
        boolean changed = !java.util.Objects.equals(technician, ticket.assigneeId());
        if (changed) {
            String text = technician == null ? "Previous assignment cleared" : "Assigned to technician #" + technician;
            recordChange(connection, ticket, actor, "ASSIGNED", text, next, technician);
        }
        if (ticket.status() != next) {
            recordChange(connection, ticket, actor, "STATUS", ticket.status() + " → " + next + reason, next, technician);
        }
    }

    private void recordChange(Connection connection, SupportTicket ticket, long actor, String kind, String text,
                              Status next, Long technician) throws SQLException {
        try (var sql = connection.prepareStatement("""
                INSERT INTO ticket_events(ticket_id,actor_id,kind,detail,old_status,new_status,old_assignee_id,new_assignee_id)
                VALUES(?,?,?,?,?,?,?,?)
                """)) {
            sql.setLong(1, ticket.id());
            sql.setLong(2, actor);
            sql.setString(3, kind);
            sql.setString(4, text);
            sql.setString(5, ticket.status().name());
            sql.setString(6, next.name());
            sql.setObject(7, ticket.assigneeId());
            sql.setObject(8, technician);
            sql.executeUpdate();
        }
    }

    public void touch(Connection connection, long id) throws SQLException {
        update(connection, id, "");
    }

    private static void update(Connection connection, long id, String fields, Object... values) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE tickets SET " + (fields.isEmpty() ? "" : fields + ",")
                        + "updated_at=unixepoch('subsec')*1000,version=version+1 WHERE id=?")) {
            for (int index = 0; index < values.length; index++) statement.setObject(index + 1, values[index]);
            statement.setLong(values.length + 1, id);
            if (statement.executeUpdate() != 1) throw new SQLException("Ticket update failed");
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
                while (rows.next()) history.add(java.time.Instant.ofEpochMilli(rows.getLong(1)) + " · " + rows.getString(2)
                        + " · " + rows.getString(3) + "\n" + rows.getString(4));
            }
        }
        return List.copyOf(history);
    }

    private static Long nullableLong(ResultSet rows, String name) throws SQLException {
        long value = rows.getLong(name);
        return rows.wasNull() ? null : value;
    }

    private static SupportTicket read(ResultSet rows) throws SQLException {
        Long resolved = nullableLong(rows, "resolved_at");
        return new SupportTicket(rows.getLong("id"), rows.getLong("requester_id"),
                nullableLong(rows, "assignee_id"), rows.getString("technician"), rows.getString("requester"),
                rows.getString("title"), rows.getString("description"), rows.getString("category"),
                Priority.valueOf(rows.getString("priority")), Status.valueOf(rows.getString("status")),
                java.time.Instant.ofEpochMilli(rows.getLong("created_at")), java.time.Instant.ofEpochMilli(rows.getLong("updated_at")),
                resolved == null ? null : java.time.Instant.ofEpochMilli(resolved), rows.getLong("version"),
                ticketingsystem.model.TicketType.valueOf(rows.getString("ticket_type")));
    }
}
