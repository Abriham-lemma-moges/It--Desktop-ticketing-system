package ticketingsystem.service;

import ticketingsystem.database.DatabaseConnection;
import ticketingsystem.model.Account;
import ticketingsystem.model.Role;
import ticketingsystem.model.SupportTicket;
import ticketingsystem.model.TicketActivity;
import ticketingsystem.model.SupportTicket.Priority;
import ticketingsystem.model.SupportTicket.Status;
import ticketingsystem.repository.TicketRepository;
import ticketingsystem.repository.CategoryRepository;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

public final class TicketService {
    private final AuthService auth;
    private final TicketRepository tickets = new TicketRepository();
    private final CategoryRepository categories = new CategoryRepository();

    public TicketService(AuthService auth) {
        this.auth = auth;
    }

    public List<SupportTicket> list() throws SQLException {
        return tickets.list(auth.requireAccount());
    }

    public Dashboard dashboard() throws SQLException {
        Account actor = auth.requireAccount();
        return new Dashboard(tickets.summary(actor), tickets.list(actor), tickets.activity(actor));
    }

    public record Dashboard(ticketingsystem.model.DashboardSummary summary, List<SupportTicket> rows,
                            List<TicketActivity> activity) {}

    public List<TicketActivity> activity() throws SQLException {
        return tickets.activity(auth.requireAccount());
    }

    public List<CategoryRepository.Category> categories(boolean includeInactive) throws SQLException {
        Account actor = auth.requireAccount();
        if (includeInactive && actor.role() != Role.ADMIN) throw new SecurityException("Administrator access required.");
        return categories.list().stream()
                .filter(category -> includeInactive || category.active()).toList();
    }

    public List<String> categoryChoices() throws SQLException {
        auth.requireAccount();
        return configuredCategories().stream().filter(CategoryRepository.Category::active)
                .map(CategoryRepository.Category::name).toList();
    }

    private List<CategoryRepository.Category> configuredCategories() throws SQLException {
        try {
            return categories.list();
        } catch (SQLException error) {
            if (error.getErrorCode() == 1146) return List.of();
            throw error;
        }
    }

    private void requireActiveCategory(String name) throws SQLException {
        var configured = configuredCategories();
        if (!configured.isEmpty() && configured.stream().noneMatch(
                category -> category.active() && category.name().equalsIgnoreCase(name.strip()))) {
            throw new IllegalArgumentException("Select an active category.");
        }
    }

    public void saveCategory(String name, boolean active) throws SQLException {
        if (auth.requireAccount().role() != Role.ADMIN) throw new SecurityException("Administrator access required.");
        checkText(name, 1, 80, "Category");
        categories.save(name.strip(), active);
    }

    public long create(String title, String description, String category, Priority priority) throws SQLException {
        Account actor = auth.requireAccount();
        if (actor.role() == Role.TECHNICIAN) throw new SecurityException("Only requesters and administrators can create tickets.");
        validate(title, description, category, priority);
        requireActiveCategory(category);
        return transact(connection -> {
            long id = tickets.create(connection, actor.id(), title.strip(), description.strip(), category.strip(), priority);
            tickets.event(connection, id, actor.id(), "CREATED", "Ticket created");
            return id;
        });
    }

    public void edit(SupportTicket selected, String title, String description, String category, Priority priority)
            throws SQLException {
        validate(title, description, category, priority);
        change(selected, (connection, actor, ticket) -> {
            if (!canEdit(actor, ticket)) throw new SecurityException("You cannot edit this ticket.");
            if (!ticket.category().equals(category.strip())) requireActiveCategory(category);
            tickets.edit(connection, ticket.id(), title.strip(), description.strip(), category.strip(), priority);
            tickets.event(connection, ticket.id(), actor.id(), "EDITED", "Ticket details updated");
        });
    }

    public void assign(SupportTicket selected, long technician) throws SQLException {
        change(selected, (connection, actor, ticket) -> {
            if (actor.role() != Role.ADMIN) throw new SecurityException("Administrator access required.");
            if (ticket.status() == Status.CLOSED) throw new IllegalArgumentException("Reopen this ticket before assigning it.");
            tickets.assign(connection, ticket.id(), technician);
            tickets.event(connection, ticket.id(), actor.id(), "ASSIGNED", "Assigned to technician #" + technician);
        });
    }

    public void transition(SupportTicket selected, Status next, String resolution) throws SQLException {
        change(selected, (connection, actor, ticket) -> {
            if (actor.role() == Role.USER) throw new SecurityException("Only support staff can change ticket status.");
            if (!ticket.status().canMoveTo(next, actor.role() == Role.ADMIN))
                throw new IllegalArgumentException("This status change is unavailable.");
            if (next == Status.RESOLVED) {
                checkText(resolution, 1, 4000, "Resolution note");
                tickets.event(connection, ticket.id(), actor.id(), "RESOLUTION", resolution.strip());
            }
            tickets.status(connection, ticket.id(), next);
            tickets.event(connection, ticket.id(), actor.id(), "STATUS", ticket.status() + " → " + next);
        });
    }

    public void comment(SupportTicket selected, String comment) throws SQLException {
        checkText(comment, 1, 4000, "Comment");
        change(selected, (connection, actor, ticket) -> {
            if (ticket.status() == Status.CLOSED) throw new IllegalArgumentException("This ticket is closed.");
            tickets.event(connection, ticket.id(), actor.id(), "COMMENT", comment.strip());
            tickets.touch(connection, ticket.id());
        });
    }

    public List<String> history(long id) throws SQLException {
        Account actor = auth.requireAccount();
        return transact(connection -> {
            authorize(actor, tickets.locked(connection, id));
            return tickets.history(connection, id);
        });
    }

    public static boolean canEdit(Account actor, SupportTicket ticket) {
        return actor.role() == Role.ADMIN || (actor.role() == Role.USER && actor.id() == ticket.requesterId()
                && ticket.status() == Status.OPEN);
    }

    private static void authorize(Account actor, SupportTicket ticket) {
        boolean allowed = switch (actor.role()) {
            case ADMIN -> true;
            case USER -> ticket.requesterId() == actor.id();
            case TECHNICIAN -> java.util.Objects.equals(ticket.assigneeId(), actor.id());
        };
        if (!allowed) throw new SecurityException("You do not have access to this ticket.");
    }

    public static void validate(String title, String description, String category, Priority priority) {
        checkText(title, 3, 160, "Title");
        checkText(description, 5, 8000, "Description");
        checkText(category, 1, 80, "Category");
        if (priority == null) throw new IllegalArgumentException("Select a priority.");
    }

    private static void checkText(String value, int minimum, int maximum, String label) {
        int length = value == null ? 0 : value.strip().length();
        if (length < minimum || length > maximum)
            throw new IllegalArgumentException(label + " must have " + minimum + "–" + maximum + " characters.");
    }

    private void change(SupportTicket selected, Change action) throws SQLException {
        Account actor = auth.requireAccount();
        transact(connection -> {
            SupportTicket actual = tickets.locked(connection, selected.id());
            authorize(actor, actual);
            if (actual.version() != selected.version())
                throw new IllegalArgumentException("This ticket has changed. Refresh the queue and try again.");
            action.apply(connection, actor, actual);
            return null;
        });
    }

    private static <T> T transact(Work<T> work) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                T result = work.run(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException failure) {
                try {
                    connection.rollback();
                } catch (SQLException rollback) {
                    failure.addSuppressed(rollback);
                }
                throw failure;
            }
        }
    }

    @FunctionalInterface private interface Work<T> { T run(Connection connection) throws SQLException; }
    @FunctionalInterface private interface Change {
        void apply(Connection connection, Account actor, SupportTicket ticket) throws SQLException;
    }
}
