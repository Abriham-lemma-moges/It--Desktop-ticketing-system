package ticketingsystem;

import java.nio.file.Path;
import java.sql.SQLException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import ticketingsystem.database.DatabaseConnection;
import ticketingsystem.database.DatabaseInitializer;
import ticketingsystem.exception.UnauthorizedActionException;
import ticketingsystem.exception.UserNotFoundException;
import ticketingsystem.model.Role;
import ticketingsystem.model.SupportTicket;
import ticketingsystem.model.SupportTicket.Priority;
import ticketingsystem.model.SupportTicket.Status;
import ticketingsystem.service.AuthService;
import ticketingsystem.service.TicketService;

import static org.junit.jupiter.api.Assertions.*;

class TicketAssignmentTest {
    private final char[] password = "Assignment test password".toCharArray();
    private String previous;
    private AuthService owner;
    private TicketService admin;
    private long ownerId, technicianId, ticketId;

    @BeforeEach
    void initialize(@TempDir Path directory) throws SQLException {
        previous = System.setProperty("helpdesk.data", directory.toString());
        assertTrue(DatabaseInitializer.initialize());
        owner = new AuthService();
        owner.bootstrap("owner", "Owner", "owner@example.org", password);
        ownerId = owner.login("owner", password).id();
        admin = new TicketService(owner);
        technicianId = addTechnician("alice");
        owner.register("alex", "Alex Smith", "alex@example.org", password);
        ticketId = signIn("alex").create("Printer offline", "No power", "Hardware", Priority.HIGH);
    }

    @AfterEach
    void restore() {
        if (previous == null) System.clearProperty("helpdesk.data");
        else System.setProperty("helpdesk.data", previous);
    }

    private long addTechnician(String name) throws SQLException {
        owner.register(name, name, name + "@example.org", password);
        long id = owner.accounts().stream().filter(a -> a.username().equals(name))
                .findFirst().orElseThrow().id();
        owner.setAccess(id, Role.TECHNICIAN, true);
        return id;
    }

    private TicketService signIn(String username) throws SQLException {
        var session = new AuthService();
        session.login(username, password);
        return new TicketService(session);
    }

    private SupportTicket ticket() throws SQLException {
        return admin.list().stream().filter(t -> t.id() == ticketId).findFirst().orElseThrow();
    }

    @Test
    void administratorAssignmentPersistsTechnicianAndBothHistoryEvents() throws SQLException {
        admin.assign(ticket(), technicianId);
        SupportTicket saved = ticket();
        assertEquals(Status.ASSIGNED, saved.status());
        assertEquals(technicianId, saved.assigneeId());
        assertEquals("alice", saved.technician());

        try (var connection = DatabaseConnection.getConnection();
             var query = connection.prepareStatement("""
                     SELECT actor_id, kind, old_status, new_status, old_assignee_id, new_assignee_id
                     FROM ticket_events WHERE ticket_id = ? AND kind <> 'CREATED' ORDER BY id
                     """)) {
            query.setLong(1, ticketId);
            try (var rows = query.executeQuery()) {
                for (String kind : new String[]{"ASSIGNED", "STATUS"}) {
                    assertTrue(rows.next(), "Missing " + kind + " event");
                    assertEquals(kind, rows.getString("kind"));
                    assertEquals(ownerId, rows.getLong("actor_id"));
                    assertEquals("OPEN", rows.getString("old_status"));
                    assertEquals("ASSIGNED", rows.getString("new_status"));
                    assertNull(rows.getObject("old_assignee_id"));
                    assertEquals(technicianId, rows.getLong("new_assignee_id"));
                }
                assertFalse(rows.next());
            }
        }
    }

    @Test
    void rejectsInactiveTechnician() throws SQLException {
        owner.setAccess(technicianId, Role.TECHNICIAN, false);
        assertRejected(admin, technicianId, UserNotFoundException.class);
    }

    @Test
    void rejectsRequesterAsAssignee() throws SQLException {
        assertRejected(admin, ticket().requesterId(), UserNotFoundException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"alex", "alice"})
    void requesterAndAssignedTechnicianCannotReassign(String username) throws SQLException {
        long replacement = addTechnician("bob");
        admin.assign(ticket(), technicianId);
        assertRejected(signIn(username), replacement, UnauthorizedActionException.class);
    }

    private void assertRejected(TicketService actor, long target, Class<? extends Exception> expected)
            throws SQLException {
        var before = ticket();
        var history = admin.history(ticketId);
        assertThrows(expected, () -> actor.assign(before, target));
        assertEquals(before, ticket());
        assertEquals(history, admin.history(ticketId));
    }
}
