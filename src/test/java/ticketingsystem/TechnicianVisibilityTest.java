package ticketingsystem;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ticketingsystem.database.DatabaseInitializer;
import ticketingsystem.exception.UnauthorizedActionException;
import ticketingsystem.model.Role;
import ticketingsystem.model.SupportTicket;
import ticketingsystem.model.SupportTicket.Priority;
import ticketingsystem.service.AuthService;
import ticketingsystem.service.TicketService;

import static org.junit.jupiter.api.Assertions.*;

class TechnicianVisibilityTest {
    @Test
    void techniciansSeeOnlyAssignedTicketsAndHistory(@TempDir Path dir) throws Exception {
        String previous = System.setProperty("helpdesk.data", dir.toString());
        try {
            assertTrue(DatabaseInitializer.initialize());
            char[] password = UUID.randomUUID().toString().toCharArray();
            AuthService auth = new AuthService();
            auth.bootstrap("owner", "Owner", "owner@example.org", password);
            auth.login("owner", password);
            long alice = addTechnician(auth, "alice", password);
            long bob = addTechnician(auth, "bob", password);

            TicketService desk = new TicketService(auth);
            long first = desk.create("Lab outage", "No connectivity", "Network", Priority.HIGH);
            long second = desk.create("Printer offline", "No power", "Hardware", Priority.HIGH);
            long open = desk.create("Broken screen", "Display flickers", "Hardware", Priority.LOW);
            desk.assign(ticket(desk, first), alice);
            desk.assign(ticket(desk, second), bob);
            assertNull(ticket(desk, open).assigneeId());

            assertAll(
                    () -> verifyVisibility("alice", password, first, second, open),
                    () -> verifyVisibility("bob", password, second, first, open));
        } finally {
            if (previous == null) System.clearProperty("helpdesk.data");
            else System.setProperty("helpdesk.data", previous);
        }
    }

    private long addTechnician(AuthService admin, String name, char[] password) throws Exception {
        admin.register(name, name, name + "@example.org", password);
        long id = admin.accounts().stream().filter(a -> a.username().equals(name))
                .findFirst().orElseThrow().id();
        admin.setAccess(id, Role.TECHNICIAN, true);
        return id;
    }

    private SupportTicket ticket(TicketService desk, long id) throws Exception {
        return desk.list().stream().filter(row -> row.id() == id).findFirst().orElseThrow();
    }

    private void verifyVisibility(String name, char[] password, long assigned, long other, long unassigned)
            throws Exception {
        AuthService session = new AuthService();
        assertEquals(Role.TECHNICIAN, session.login(name, password).role());
        TicketService desk = new TicketService(session);
        assertAll(name,
                () -> assertEquals(List.of(assigned), desk.list().stream().map(SupportTicket::id).toList()),
                () -> assertFalse(desk.history(assigned).isEmpty()),
                () -> assertThrows(UnauthorizedActionException.class, () -> desk.history(other)),
                () -> assertThrows(UnauthorizedActionException.class, () -> desk.history(unassigned)));
    }
}
