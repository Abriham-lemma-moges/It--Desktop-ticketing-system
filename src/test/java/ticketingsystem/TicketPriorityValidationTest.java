package ticketingsystem;

import java.nio.file.Path;
import java.sql.SQLException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import ticketingsystem.database.DatabaseConnection;
import ticketingsystem.database.DatabaseInitializer;
import ticketingsystem.model.SupportTicket;
import ticketingsystem.model.SupportTicket.Priority;
import ticketingsystem.service.AuthService;
import ticketingsystem.service.TicketService;

import static org.junit.jupiter.api.Assertions.*;

class TicketPriorityValidationTest {
    private String previous;
    private TicketService requester;
    private TicketService admin;

    @BeforeEach
    void initialize(@TempDir Path directory) throws SQLException {
        previous = System.setProperty("helpdesk.data", directory.toString());
        assertTrue(DatabaseInitializer.initialize());
        var owner = new AuthService();
        var customer = new AuthService();
        char[] password = "Priority test password".toCharArray();
        owner.bootstrap("owner", "Owner", "owner@example.org", password);
        owner.login("owner", password);
        admin = new TicketService(owner);
        customer.register("alex", "Alex Smith", "alex@example.org", password);
        customer.login("alex", password);
        requester = new TicketService(customer);
    }

    @AfterEach
    void restore() {
        if (previous == null) System.clearProperty("helpdesk.data");
        else System.setProperty("helpdesk.data", previous);
    }

    @ParameterizedTest
    @EnumSource(Priority.class)
    void createdPriorityRoundTripsThroughSqlite(Priority priority) throws SQLException {
        long id = create(priority);
        assertStoredPriority(id, priority);
    }

    @Test
    void missingPriorityCannotCreateOrOverwriteATicket() throws SQLException {
        assertThrows(IllegalArgumentException.class, () -> create(null));
        assertTrue(admin.list().isEmpty());

        long id = create(Priority.MEDIUM);
        SupportTicket before = read(id);
        assertThrows(IllegalArgumentException.class, () -> edit(requester, before, null));
        assertEquals(before, read(id));
    }

    @Test
    void requesterAndAdministratorCanChangePriority() throws SQLException {
        long id = create(Priority.LOW);
        edit(requester, read(id), Priority.HIGH);
        assertStoredPriority(id, Priority.HIGH);

        edit(admin, read(id), Priority.CRITICAL);
        assertStoredPriority(id, Priority.CRITICAL);
    }

    private long create(Priority priority) throws SQLException {
        return requester.create("Printer offline", "No power", "Hardware", priority);
    }

    private void edit(TicketService service, SupportTicket ticket, Priority priority) throws SQLException {
        service.edit(ticket, ticket.title(), ticket.description(), ticket.category(), priority);
    }

    private SupportTicket read(long id) throws SQLException {
        return requester.list().stream().filter(ticket -> ticket.id() == id).findFirst().orElseThrow();
    }

    private void assertStoredPriority(long id, Priority expected) throws SQLException {
        try (var connection = DatabaseConnection.getConnection();
             var query = connection.prepareStatement("SELECT priority FROM tickets WHERE id = ?")) {
            query.setLong(1, id);
            try (var row = query.executeQuery()) {
                assertTrue(row.next());
                assertEquals(expected.name(), row.getString("priority"));
            }
        }
        assertEquals(expected, read(id).priority());
    }
}
