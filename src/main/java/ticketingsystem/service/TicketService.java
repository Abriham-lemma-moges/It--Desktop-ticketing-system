package ticketingsystem.service;

import ticketingsystem.database.DatabaseConnection;
import ticketingsystem.model.Account;
import ticketingsystem.model.User;
import ticketingsystem.model.Ticket;
import ticketingsystem.exception.*;
import ticketingsystem.manager.TicketManager;
import ticketingsystem.model.Role;
import ticketingsystem.model.SupportTicket;
import ticketingsystem.model.TicketActivity;
import ticketingsystem.model.SupportTicket.Priority;
import ticketingsystem.model.SupportTicket.Status;
import ticketingsystem.repository.TicketRepository;
import ticketingsystem.repository.CategoryRepository;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Objects;
import java.time.YearMonth;
import java.time.ZoneId;
import ticketingsystem.repository.UserRepository;

public final class TicketService {
    private final AuthService auth;
    private final Reportable reports = new ReportService();
    private final TicketRepository tickets = new TicketRepository();
    private final CategoryRepository categories = new CategoryRepository();

    public TicketService(AuthService auth) {
        this.auth = auth;
    }

    public List<SupportTicket> list() throws SQLException {
        Account actor = auth.requireAccount();
        var rows = tickets.list(actor);
        return actor.role() == Role.TECHNICIAN ? TicketManager.queue(rows) : rows;
    }

    public Dashboard dashboard() throws SQLException {
        Account actor = auth.requireAccount();
        var rows = tickets.list(actor);
        return new Dashboard(reports.summarize(rows, actor.role() == Role.ADMIN ? auth.accounts() : List.of(actor)), rows, tickets.activity(actor));
    }

    public record Dashboard(ticketingsystem.model.DashboardSummary summary, List<SupportTicket> rows,
                            List<TicketActivity> activity) {}

    public List<TicketActivity> activity() throws SQLException {
        return tickets.activity(auth.requireAccount());
    }

    public List<TicketActivity> auditLog() throws SQLException {
        Account actor = auth.requireAccount();
        if (actor.role() != Role.ADMIN) throw new UnauthorizedActionException("Administrator access required.");
        return tickets.allActivity(actor);
    }

    public String exportCsv(YearMonth month) throws SQLException {
        List<SupportTicket> rows = exportableTickets().stream()
                .filter(ticket -> month == null || month.equals(YearMonth.from(ticket.created().atZone(ZoneId.systemDefault()))))
                .toList();
        return csvReport(rows, false);
    }

    public String exportFilteredCsv(List<Long> visibleIds) throws SQLException {
        var authorized = new java.util.HashMap<Long, SupportTicket>();
        for (SupportTicket ticket : exportableTickets()) authorized.put(ticket.id(), ticket);
        var rows = new java.util.ArrayList<SupportTicket>();
        for (long id : visibleIds) {
            SupportTicket ticket = authorized.get(id);
            if (ticket == null) throw new IllegalArgumentException("Ticket unavailable. Refresh the queue and try again.");
            rows.add(ticket);
        }
        return csvReport(rows, true);
    }

    private List<SupportTicket> exportableTickets() throws SQLException {
        Account actor = auth.requireAccount();
        if (actor.role() != Role.ADMIN) throw new UnauthorizedActionException("Administrator access required.");
        return tickets.list(actor);
    }

    private static String csvReport(List<SupportTicket> rows, boolean includeDescription) {
        StringBuilder report = new StringBuilder("id,title,category,priority,status,technician,created_at,resolved_at");
        if (includeDescription) report.append(",description");
        report.append("\r\n");
        for (SupportTicket ticket : rows) {
            report.append(ticket.id()).append(',').append(csv(ticket.title())).append(',')
                    .append(csv(ticket.category())).append(',').append(ticket.priority()).append(',').append(ticket.status())
                    .append(',').append(csv(Objects.toString(ticket.technician(), ""))).append(',').append(ticket.created())
                    .append(',').append(Objects.toString(ticket.resolved(), ""));
            if (includeDescription) report.append(',').append(csv(ticket.description()));
            report.append("\r\n");
        }
        return report.toString();
    }

    public static void writeCsv(Path destination, String report) throws IOException {
        Path target = destination.toAbsolutePath();
        if (!target.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".csv"))
            throw new IOException("A .csv destination is required.");
        Path temporary = Files.createTempFile(target.getParent(), ".ticket-export-", ".tmp");
        try {
            Files.writeString(temporary, report);
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
    private static String csv(String text) {
        String trimmed = text.stripLeading();
        if (trimmed.matches("(?s)^[=+@-].*")) text = "'" + text;
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }

    public List<CategoryRepository.Category> categories(boolean includeInactive) throws SQLException {
        Account actor = auth.requireAccount();
        if (includeInactive && actor.role() != Role.ADMIN) throw new UnauthorizedActionException("Administrator access required.");
        return categories.list().stream()
                .filter(category -> includeInactive || category.active()).toList();
    }

    public List<String> categoryChoices() throws SQLException {
        auth.requireAccount();
        return categories.list().stream().filter(CategoryRepository.Category::active)
                .map(CategoryRepository.Category::name).toList();
    }

    public void saveCategory(String name, boolean active, ticketingsystem.model.TicketType type) throws SQLException {
        if (auth.requireAccount().role() != Role.ADMIN) throw new UnauthorizedActionException("Administrator access required.");
        checkText(name, 1, 80, "Category");
        if (type == null) throw new IllegalArgumentException("Select a ticket type.");
        categories.save(name.strip(), active, type);
    }

    public long create(String title, String description, String category, Priority priority) throws SQLException {
        Account actor = auth.requireAccount();
        if (!User.from(actor).allows(User.Permission.CREATE)) throw new UnauthorizedActionException("Only requesters and administrators can create tickets.");
        validate(title, description, category, priority);
        return transact(connection -> {
            categories.requireActiveCategory(connection, category);
            UserRepository.verifyActor(connection, actor);
            long id = tickets.create(connection, actor.id(), title.strip(), description.strip(), category.strip(), priority);
            tickets.event(connection, id, actor.id(), "CREATED", "Ticket created");
            return id;
        });
    }

    public void edit(SupportTicket selected, String title, String description, String category, Priority priority)
            throws SQLException {
        validate(title, description, category, priority);
        change(selected, (connection, actor, ticket) -> {
            if (!canEdit(actor, ticket)) throw new UnauthorizedActionException("You cannot edit this ticket.");
            if (!ticket.category().equals(category.strip())) categories.requireActiveCategory(connection, category);
            tickets.edit(connection, ticket.id(), title.strip(), description.strip(), category.strip(), priority);
            tickets.event(connection, ticket.id(), actor.id(), "EDITED", "Ticket details updated");
        });
    }

    public void assign(SupportTicket selected, long technician) throws SQLException {
        assignTo(selected, technician);
    }

    public void autoAssign(SupportTicket selected) throws SQLException {
        assignTo(selected, null);
    }

    private void assignTo(SupportTicket selected, Long requested) throws SQLException {
        change(selected, (connection, actor, ticket) -> {
            User user = User.from(actor);
            if (!user.allows(User.Permission.MANAGE)) throw new UnauthorizedActionException("Administrator access required.");
            long technician = requested == null ? tickets.leastBusy(connection, ticket.assigneeId()) : requested;
            Ticket.from(ticket).validateAssignment(user, technician);
            if (!tickets.eligible(connection, technician)) throw new UserNotFoundException("Select an active technician.");
            tickets.state(connection, ticket, actor.id(), Status.ASSIGNED, technician, "");
        });
    }

    // OPEN requests a reopen. Retain an eligible assignee and resume at ASSIGNED.
    public void transition(SupportTicket selected, Status next, String note) throws SQLException {
        change(selected, (connection, actor, ticket) -> {
            User user = User.from(actor);
            if (next == null) throw new InvalidTicketStateException("Select a status.");
            if (actor.role() == Role.USER && next != Status.OPEN && next != Status.CLOSED
                    || actor.role() == Role.TECHNICIAN && (next == Status.OPEN || next == Status.CLOSED))
                throw new UnauthorizedActionException("Your role cannot perform this action.");
            if (!Ticket.from(ticket).permits(user, next))
                throw new InvalidTicketStateException("This status change is unavailable.");
            if (next == Status.RESOLVED) {
                checkText(note, 1, 4000, "Resolution note");
                tickets.event(connection, ticket.id(), actor.id(), "RESOLUTION", note.strip());
            }
            if (next == Status.OPEN) {
                checkText(note, 1, 4000, "Reopening reason");
                boolean keep = tickets.eligible(connection, ticket.assigneeId());
                tickets.state(connection, ticket, actor.id(), keep ? Status.ASSIGNED : Status.OPEN,
                        keep ? ticket.assigneeId() : null, " · Reopened: " + note.strip());
            } else {
                tickets.state(connection, ticket, actor.id(), next, ticket.assigneeId(), "");
            }
        });
    }

    public void comment(SupportTicket selected, String comment) throws SQLException {
        checkText(comment, 1, 4000, "Comment");
        change(selected, (connection, actor, ticket) -> {
            if (ticket.status() == Status.CLOSED) throw new InvalidTicketStateException("This ticket is closed.");
            tickets.event(connection, ticket.id(), actor.id(), "COMMENT", comment.strip());
            tickets.touch(connection, ticket.id());
        });
    }

    public List<String> history(long id) throws SQLException {
        Account actor = auth.requireAccount();
        return transact(connection -> {
            UserRepository.verifyActor(connection, actor);
            authorize(actor, tickets.locked(connection, id));
            return tickets.history(connection, id);
        });
    }

    public static boolean canEdit(Account actor, SupportTicket ticket) {
        return actor.role() == Role.ADMIN || (actor.role() == Role.USER && actor.id() == ticket.requesterId()
                && ticket.status() == Status.OPEN);
    }

    private static void authorize(Account actor, SupportTicket ticket) {
        if (!User.from(actor).canRead(ticket)) throw new UnauthorizedActionException("You do not have access to this ticket.");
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
            UserRepository.verifyActor(connection, actor);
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
