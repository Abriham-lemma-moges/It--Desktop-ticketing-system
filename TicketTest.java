
package ticketingsystem.model;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class TicketTest {

    private Ticket ticket;

    @BeforeEach
    void setUp() {
        ticket = new Ticket(
            1,
            "Login Problem",
            "Unable to login",
            "High",
            "Open",
            101
        );
    }

    // 1. Constructor and getters
    @Test
    void testConstructorAndGetters() {
        assertEquals(1, ticket.getTicketId());
        assertEquals("Login Problem", ticket.getTitle());
        assertEquals("Unable to login", ticket.getDescription());
        assertEquals("High", ticket.getPriority());
        assertEquals("Open", ticket.getStatus());
        assertEquals(101, ticket.getUserId());
        assertNotNull(ticket.getCreatedAt());
        assertNotNull(ticket.getUpdatedAt());
    }

    // 2. Test overloaded constructor
    @Test
    void testOverloadedConstructor() {
        LocalDateTime created = LocalDateTime.of(2026, 1, 1, 10, 0);
        LocalDateTime updated = LocalDateTime.of(2026, 1, 2, 11, 0);

        Ticket t = new Ticket(
            2, "Payment Issue", "Payment failed",
            "Medium", "In Progress", 102,
            created, updated
        );

        assertEquals(created, t.getCreatedAt());
        assertEquals(updated, t.getUpdatedAt());
    }

    // 3. Test null dates in overloaded constructor
    @Test
    void testNullDates() {
        Ticket t = new Ticket(
            3, "Network Issue", "Internet is down",
            "Low", "Open", 103, null, null
        );

        assertNotNull(t.getCreatedAt());
        assertEquals(t.getCreatedAt(), t.getUpdatedAt());
    }

    // 4. Title validation
    @Test
    void testValidTitle() {
        assertTrue(ticket.isValidTitle());
    }

    @Test
    void testInvalidTitle() {
        Ticket t = new Ticket(
            1, "AB", "Unable to login",
            "High", "Open", 101
        );

        assertFalse(t.isValidTitle());
    }

    // 5. Description validation
    @Test
    void testValidDescription() {
        assertTrue(ticket.isValidDescription());
    }

    @Test
    void testInvalidDescription() {
        Ticket t = new Ticket(
            1, "Login Problem", "Bad",
            "High", "Open", 101
        );

        assertFalse(t.isValidDescription());
    }

    // 6. Priority validation
    @Test
    void testValidPriorities() {
        String[] priorities = {"Low", "Medium", "High", "Critical"};

        for (String p : priorities) {
            ticket.setPriority(p);
            assertTrue(ticket.isValidPriority());
        }
    }

    @Test
    void testInvalidPriority() {
        assertFalse(ticket.updatePriority("Urgent"));
        assertEquals("High", ticket.getPriority());
    }

    // 7. Status validation
    @Test
    void testValidStatuses() {
        String[] statuses = {
            "Open", "In Progress", "Resolved", "Closed"
        };

        for (String s : statuses) {
            ticket.setStatus(s);
            assertTrue(ticket.isValidStatus());
        }
    }

    @Test
    void testInvalidStatus() {
        assertFalse(ticket.updateStatus("Pending"));
        assertEquals("Open", ticket.getStatus());
    }

    // 8. Complete ticket validation
    @Test
    void testValidTicket() {
        assertTrue(ticket.isValidTicket());
        assertTrue(ticket.validateTicket());
    }

    @Test
    void testInvalidTicketId() {
        Ticket t = new Ticket(
            0, "Login Problem", "Unable to login",
            "High", "Open", 101
        );

        assertFalse(t.isValidTicket());
    }

    @Test
    void testInvalidUserId() {
        Ticket t = new Ticket(
            1, "Login Problem", "Unable to login",
            "High", "Open", 0
        );

        assertFalse(t.isValidTicket());
    }

    // 9. Title setter
    @Test
    void testSetTitle() {
        ticket.setTitle("Updated Login Issue");
        assertEquals("Updated Login Issue", ticket.getTitle());
    }

    @Test
    void testSetInvalidTitle() {
        ticket.setTitle("AB");
        assertEquals("Login Problem", ticket.getTitle());
    }

    // 10. Description setter
    @Test
    void testSetDescription() {
        ticket.setDescription("Cannot access account");
        assertEquals("Cannot access account", ticket.getDescription());
    }

    @Test
    void testSetInvalidDescription() {
        ticket.setDescription("Bad");
        assertEquals("Unable to login", ticket.getDescription());
    }

    // 11. Priority update
    @Test
    void testUpdatePriority() {
        assertTrue(ticket.updatePriority("Critical"));
        assertEquals("Critical", ticket.getPriority());
    }

    @Test
    void testUpdateNullPriority() {
        assertFalse(ticket.updatePriority(null));
        assertEquals("High", ticket.getPriority());
    }

    // 12. Status update
    @Test
    void testUpdateStatus() {
        assertTrue(ticket.updateStatus("Resolved"));
        assertEquals("Resolved", ticket.getStatus());
    }

    @Test
    void testUpdateNullStatus() {
        assertFalse(ticket.updateStatus(null));
        assertEquals("Open", ticket.getStatus());
    }

    // 13. Timestamp updates
    @Test
    void testTimestampAfterTitleUpdate() {
        LocalDateTime before = ticket.getUpdatedAt();

        ticket.setTitle("New Login Problem");

        assertTrue(ticket.getUpdatedAt().isAfter(before)
                || ticket.getUpdatedAt().equals(before));
    }

    @Test
    void testTimestampAfterPriorityUpdate() {
        LocalDateTime before = ticket.getUpdatedAt();

        ticket.updatePriority("Critical");

        assertTrue(ticket.getUpdatedAt().isAfter(before)
                || ticket.getUpdatedAt().equals(before));
    }

    // 14. Date formatting
    @Test
    void testFormattedCreatedAt() {
        assertNotNull(ticket.getFormattedCreatedAt());
        assertTrue(ticket.getFormattedCreatedAt()
                .matches("\\d{2}-\\d{2}-\\d{4} \\d{2}:\\d{2}:\\d{2}"));
    }

    @Test
    void testFormattedUpdatedAt() {
        assertNotNull(ticket.getFormattedUpdatedAt());
        assertTrue(ticket.getFormattedUpdatedAt()
                .matches("\\d{2}-\\d{2}-\\d{4} \\d{2}:\\d{2}:\\d{2}"));
    }

    // 15. Ticket age
    @Test
    void testGetAge() {
        Duration age = ticket.getAge();

        assertNotNull(age);
        assertFalse(age.isNegative());
    }
}
