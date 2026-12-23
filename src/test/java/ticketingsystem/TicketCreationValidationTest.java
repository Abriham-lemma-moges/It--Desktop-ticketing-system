package ticketingsystem;

import java.nio.file.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import ticketingsystem.database.DatabaseInitializer;
import ticketingsystem.model.SupportTicket;
import ticketingsystem.model.SupportTicket.Priority;
import ticketingsystem.service.AuthService;
import ticketingsystem.service.TicketService;

import static org.junit.jupiter.api.Assertions.*;

class TicketCreationValidationTest {
    private String previous;
    private TicketService desk;
    private long requesterId;

    @BeforeEach
    void initialize(@TempDir Path directory) throws Exception {
        previous = System.setProperty("helpdesk.data", directory.toString());
        assertTrue(DatabaseInitializer.initialize());
        var auth = new AuthService();
        char[] password = "Ticket test password".toCharArray();
        auth.bootstrap("owner", "Owner", "owner@example.org", password);
        auth.register("alex", "Alex Smith", "alex@example.org", password);
        requesterId = auth.login("alex", password).id();
        desk = new TicketService(auth);
    }

    @AfterEach
    void restore() {
        if (previous == null) System.clearProperty("helpdesk.data");
        else System.setProperty("helpdesk.data", previous);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  \t ", " AB "})
    void rejectsMissingOrShortTitle(String title) throws Exception {
        assertRejected("Title", title, "No power", "Hardware");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  \t ", " ABCD "})
    void rejectsMissingOrShortDescription(String description) throws Exception {
        assertRejected("Description", "Printer", description, "Hardware");
    }

    @Test
    void rejectsFieldsOneCharacterOverTheirLimits() {
        assertAll(
                () -> assertRejected("Title", "T".repeat(161), "No power", "Hardware"),
                () -> assertRejected("Description", "Printer", "D".repeat(8001), "Hardware"),
                () -> assertRejected("Category", "Printer", "No power", "C".repeat(81)));
    }

    private void assertRejected(String field, String title, String description, String category) throws Exception {
        var error = assertThrows(IllegalArgumentException.class,
                () -> desk.create(title, description, category, Priority.HIGH));
        assertTrue(error.getMessage().startsWith(field), error::getMessage);
        assertTrue(desk.list().isEmpty(), "Rejected submission created a ticket");
    }

    @ParameterizedTest
    @CsvSource({"3, 5", "160, 8000"})
    void persistsValidTicketsAtLengthBoundaries(int titleLength, int descriptionLength) throws Exception {
        String title = "T".repeat(titleLength);
        String description = "D".repeat(descriptionLength);
        long id = desk.create(" " + title + " ", " " + description + " ", "Hardware", Priority.HIGH);

        var tickets = desk.list();
        assertEquals(1, tickets.size());
        SupportTicket ticket = tickets.get(0);
        assertEquals(id, ticket.id());
        assertEquals(requesterId, ticket.requesterId());
        assertEquals(title, ticket.title());
        assertEquals(description, ticket.description());
        assertEquals("Hardware", ticket.category());
        assertEquals(Priority.HIGH, ticket.priority());
        assertEquals(SupportTicket.Status.OPEN, ticket.status());
        assertNull(ticket.assigneeId());
    }
}
