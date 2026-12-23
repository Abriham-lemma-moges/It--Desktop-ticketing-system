package ticketingsystem;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ticketingsystem.database.DatabaseInitializer;
import ticketingsystem.exception.UnauthorizedActionException;
import ticketingsystem.model.SupportTicket;
import ticketingsystem.model.SupportTicket.Priority;
import ticketingsystem.service.AuthService;
import ticketingsystem.service.TicketService;

import static org.junit.jupiter.api.Assertions.*;

class RequesterVisibilityTest {
    @Test
    void eachRequesterSeesOnlyTheirOwnTicketsAndHistory(@TempDir Path dir) throws Exception {
        String previous = System.setProperty("helpdesk.data", dir.toString());
        try {
            assertTrue(DatabaseInitializer.initialize());
            new AuthService().bootstrap("owner", "Owner", "owner@example.org",
                    UUID.randomUUID().toString().toCharArray());
            TicketService alice = requester("alice");
            TicketService bob = requester("bob");
            long aliceId = alice.create("Lab outage", "No connectivity", "Network", Priority.HIGH);
            long bobId = bob.create("Lab outage", "No connectivity", "Network", Priority.HIGH);
            assertNotEquals(aliceId, bobId);

            assertAll(
                    () -> verifyVisibility(alice, aliceId, bobId),
                    () -> verifyVisibility(bob, bobId, aliceId));
        } finally {
            if (previous == null) System.clearProperty("helpdesk.data");
            else System.setProperty("helpdesk.data", previous);
        }
    }

    private TicketService requester(String name) throws Exception {
        AuthService auth = new AuthService();
        char[] password = UUID.randomUUID().toString().toCharArray();
        auth.register(name, name, name + "@example.org", password);
        auth.login(name, password);
        return new TicketService(auth);
    }

    private void verifyVisibility(TicketService desk, long ownId, long otherId) {
        assertAll("Requester owning ticket " + ownId,
                () -> assertEquals(List.of(ownId), desk.list().stream().map(SupportTicket::id).toList()),
                () -> assertFalse(desk.history(ownId).isEmpty()),
                () -> assertThrows(UnauthorizedActionException.class, () -> desk.history(otherId)));
    }
}
