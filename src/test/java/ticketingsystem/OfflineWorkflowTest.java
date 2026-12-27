package ticketingsystem;

import java.nio.file.Path;
import java.sql.SQLException;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import ticketingsystem.database.*;
import ticketingsystem.exception.*;
import ticketingsystem.model.*;
import ticketingsystem.model.SupportTicket.*;
import ticketingsystem.service.*;
import static org.junit.jupiter.api.Assertions.*;

class OfflineWorkflowTest {
    @TempDir Path dir;
    private final char[] password = UUID.randomUUID().toString().toCharArray();
    private final AuthService auth = new AuthService();
    private final TicketService desk = new TicketService(auth);

    @BeforeEach void start() throws Exception {
        System.setProperty("helpdesk.data", dir.toString());
        assertTrue(DatabaseInitializer.initialize());
        auth.bootstrap("owner", "Owner", "owner@example.org", password);
        assertEquals(Role.ADMIN, login("owner").role());
    }
    @AfterEach void clear() {
        System.clearProperty("helpdesk.data");
        Arrays.fill(password, '\0');
    }

    private Account login(String username) throws Exception { return auth.login(username, password); }

    private long add(String name, Role role) throws Exception {
        auth.register(name, name, name + "@example.org", password);
        var account = auth.accounts().stream().filter(a -> a.username().equals(name)).findFirst().orElseThrow();
        assertEquals(Role.USER, account.role());
        if (role != Role.USER) auth.setAccess(account.id(), role, true);
        return account.id();
    }

    private SupportTicket row(long id) throws Exception {
        return desk.list().stream().filter(t -> t.id() == id).findFirst().orElseThrow();
    }

    @Test void notificationsFollowTicketVisibilityBeforeApplyingTheFeedLimit() throws Exception {
        long technician = add("tech", Role.TECHNICIAN);
        add("student", Role.USER);
        login("student");
        long visible = desk.create("Lab outage", "No connectivity", "Network", Priority.HIGH);
        login("owner");
        desk.assign(row(visible), technician);
        long privateTicket = desk.create("Printer issue", "Paper jam", "Hardware", Priority.LOW);
        for (int i = 0; i < 100; i++) {
            desk.comment(row(privateTicket), "Update " + i);
        }

        List<TicketActivity> audit = desk.auditLog();
        assertTrue(audit.size() > 100);
        for (int i = 1; i < audit.size(); i++) {
            assertTrue(audit.get(i - 1).id() > audit.get(i).id(), "Newest event must come first");
        }
        assertEquals(100, desk.activity().size());
        assertEquals(audit.subList(0, 100), desk.activity());
        assertTrue(desk.activity().stream().allMatch(event -> event.ticketId() == privateTicket));

        List<TicketActivity> expected = audit.stream().filter(event -> event.ticketId() == visible).toList();
        assertFalse(expected.isEmpty());
        for (String username : List.of("student", "tech")) {
            login(username);
            assertEquals(expected, desk.activity(), username);
            assertEquals(expected, desk.dashboard().activity(), username);
            assertThrows(UnauthorizedActionException.class, desk::auditLog);
        }
    }

    @Test void authenticationAndAccess() throws Exception {
        assertThrows(IllegalArgumentException.class, () -> auth.bootstrap("again", "Owner", "again@example.org", password));
        long id = add("student", Role.USER);
        assertThrows(IllegalArgumentException.class, () -> auth.register("STUDENT", "Test", "other@example.org", password));
        assertThrows(IllegalArgumentException.class, () -> auth.register("another", "Test", "STUDENT@example.org", password));
        assertThrows(UserNotFoundException.class, () -> auth.setAccess(900, Role.USER, true));
        assertThrows(IllegalArgumentException.class, () -> auth.setAccess(id, Role.ADMIN, true));
        var second = new AuthService();
        second.login("STUDENT", password);
        assertThrows(UnauthorizedActionException.class, () -> second.setAccess(id, Role.ADMIN, true));
        assertThrows(UnauthorizedActionException.class, second::accounts);
        auth.setAccess(id, Role.USER, false);
        assertThrows(UnauthorizedActionException.class, second::requireAccount);
        assertThrows(IllegalArgumentException.class, () -> second.login("student", password));
        assertThrows(IllegalArgumentException.class, () -> auth.login("owner", "incorrect".toCharArray()));
        assertThrows(SecurityException.class, auth::requireAccount);
    }

    @Test void completeLifecycleAndReopenAfterDeactivation() throws Exception {
        long first = add("first", Role.TECHNICIAN);
        long second = add("second", Role.TECHNICIAN);
        add("student", Role.USER);
        add("other", Role.USER);
        login("student");
        long id = desk.create("Lab outage", "No connectivity", "Network", Priority.CRITICAL);
        assertThrows(UnauthorizedActionException.class, () -> desk.exportCsv(null));
        assertThrows(UnauthorizedActionException.class, desk::auditLog);
        var original = row(id);
        assertInstanceOf(NetworkTicket.class, Ticket.from(original));
        assertThrows(UnauthorizedActionException.class, () -> desk.assign(original, first));
        desk.comment(original, "All machines affected");
        assertThrows(IllegalArgumentException.class, () -> desk.comment(original, "stale write"));
        login("other");
        assertTrue(desk.activity().isEmpty());
        assertEquals(0, desk.dashboard().summary().total());
        assertThrows(UnauthorizedActionException.class, () -> desk.history(id));
        assertThrows(UnauthorizedActionException.class, () -> desk.comment(original, "Not mine"));
        login("owner");
        assertThrows(InvalidTicketStateException.class, () -> desk.transition(row(id), Status.IN_PROGRESS, ""));
        desk.assign(row(id), first);
        assertEquals(Status.ASSIGNED, row(id).status());
        assertThrows(IllegalArgumentException.class, () -> auth.setAccess(first, Role.TECHNICIAN, false));
        desk.assign(row(id), second);
        assertEquals(second, row(id).assigneeId());
        login("first");
        assertTrue(desk.list().isEmpty());
        login("second");
        desk.transition(row(id), Status.IN_PROGRESS, "");
        assertThrows(IllegalArgumentException.class, () -> desk.transition(row(id), Status.RESOLVED, " "));
        desk.transition(row(id), Status.RESOLVED, "Switch restored");
        assertNotNull(row(id).resolved());
        assertThrows(UnauthorizedActionException.class, () -> desk.transition(row(id), Status.CLOSED, ""));
        login("student");
        desk.transition(row(id), Status.CLOSED, "");
        assertEquals(Status.CLOSED, row(id).status());
        assertThrows(IllegalArgumentException.class, () -> desk.comment(row(id), "closed"));
        assertThrows(IllegalArgumentException.class, () -> desk.transition(row(id), Status.OPEN, ""));
        desk.transition(row(id), Status.OPEN, "Problem returned");
        assertEquals(Status.ASSIGNED, row(id).status());
        assertNull(row(id).resolved());
        login("second");
        desk.transition(row(id), Status.IN_PROGRESS, "");
        desk.transition(row(id), Status.RESOLVED, "Replaced switch");
        login("owner");
        auth.setAccess(second, Role.USER, false);
        login("student");
        desk.transition(row(id), Status.OPEN, "Still offline");
        assertNull(row(id).assigneeId());
        assertEquals(Status.OPEN, row(id).status());
        assertFalse(DatabaseInitializer.initialize());
        var restarted = new AuthService();
        restarted.login("student", password);
        var reopened = new TicketService(restarted);
        assertEquals(row(id), reopened.list().get(0));
        var history = String.join(" ", reopened.history(id));
        assertTrue(history.contains("Switch restored"));
        assertTrue(history.indexOf("Switch restored") < history.indexOf("Problem returned"));
        assertTrue(history.contains("Still offline"));
        try (var c = DatabaseConnection.getConnection(); var s = c.createStatement()) {
            try (var r = s.executeQuery("PRAGMA foreign_key_check")) { assertFalse(r.next()); }
            try (var r = s.executeQuery("SELECT old_status,new_status FROM ticket_status_history ORDER BY id LIMIT 1")) {
                assertTrue(r.next());
                assertEquals("OPEN", r.getString(1));
                assertEquals("ASSIGNED", r.getString(2));
            }
        }
    }

    @Test void assignmentSortingCategoriesAndReports() throws Exception {
        assertNull(desk.dashboard().summary().meanResolutionHours());
        long a = add("techA", Role.TECHNICIAN);
        long b = add("techB", Role.TECHNICIAN);
        desk.saveCategory("Applications", true, TicketType.SOFTWARE);
        long low = desk.create("Update", "Please install", "Applications", Priority.LOW);
        long urgent = desk.create("Broken", "No power", "Hardware", Priority.CRITICAL);
        assertInstanceOf(SoftwareTicket.class, Ticket.from(row(low)));
        assertInstanceOf(HardwareTicket.class, Ticket.from(row(urgent)));
        desk.saveCategory("Applications", false, TicketType.SOFTWARE);
        assertThrows(IllegalArgumentException.class, () -> desk.create("New", "More work", "Applications", Priority.HIGH));
        desk.autoAssign(row(low));
        assertEquals(a, row(low).assigneeId());
        assertEquals(0L, desk.dashboard().summary().workload().get("techB"));
        desk.autoAssign(row(urgent));
        assertEquals(b, row(urgent).assigneeId());
        desk.assign(row(urgent), a);
        var summary = desk.dashboard().summary();
        assertEquals(2L, summary.byStatus().get(Status.ASSIGNED));
        assertEquals(Map.of("Hardware",1L,"Applications",1L), summary.categories());
        assertEquals(2L, summary.workload().get("techA"));
        login("techA");
        assertEquals(urgent, desk.list().get(0).id());
        assertEquals(Set.of("techA"), desk.dashboard().summary().workload().keySet());
        assertThrows(UnauthorizedActionException.class, () -> desk.saveCategory("Devices", true, TicketType.HARDWARE));
        assertThrows(UnauthorizedActionException.class, () -> desk.create("New", "More work", "Hardware", Priority.HIGH));
    }

    @Test void csvAndAuditLog() throws Exception {
        long id = desk.create("=1+2, test", "Sample details", "Hardware", Priority.HIGH);
        assertTrue(desk.exportCsv(null).contains("\"'=1+2, test\""));
        assertEquals(1, desk.exportCsv(java.time.YearMonth.of(2000, 1)).lines().count());
        assertEquals(id, desk.auditLog().get(0).ticketId());
    }

    @Test void rollbackWhenHistoryInsertFails() throws Exception {
        long id = desk.create("Failure", "Sample details", "Hardware", Priority.HIGH);
        var before = row(id);
        try (var c = DatabaseConnection.getConnection(); var statement = c.createStatement()) {
            statement.execute("CREATE TRIGGER reject_event BEFORE INSERT ON ticket_events BEGIN SELECT RAISE(ABORT,'test'); END");
        }
        assertThrows(SQLException.class, () -> desk.edit(before, "Changed", "New details", "Hardware", Priority.LOW));
        assertEquals(before, row(id));
        assertEquals(1, desk.history(id).size());
    }
}
