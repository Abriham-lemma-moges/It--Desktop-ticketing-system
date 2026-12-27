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

    @Test void reassignmentTransfersAccessAndPreservesTheTicketAndHistory() throws Exception {
        long first = add("first", Role.TECHNICIAN);
        long second = add("second", Role.TECHNICIAN);
        add("student", Role.USER);
        login("student");
        long id = desk.create("Lab outage", "No connectivity", "Network", Priority.HIGH);
        login("owner");
        desk.assign(row(id), first);
        login("first");
        desk.transition(row(id), Status.IN_PROGRESS, "");
        desk.comment(row(id), "Checked the switch");
        SupportTicket before = row(id);
        List<String> history = desk.history(id);
        assertThrows(UnauthorizedActionException.class, () -> desk.assign(before, second));
        login("student");
        assertThrows(UnauthorizedActionException.class, () -> desk.assign(before, second));

        Account admin = login("owner");
        assertEquals(before, row(id));
        assertEquals(history, desk.history(id));
        desk.assign(before, second);
        SupportTicket after = row(id);
        assertEquals(new SupportTicket(id, before.requesterId(), second, "second", before.requester(),
                before.title(), before.description(), before.category(), before.priority(), Status.ASSIGNED,
                before.created(), after.updated(), before.resolved(), before.version() + 1, before.type()), after);
        List<String> updated = desk.history(id);
        assertEquals(history.size() + 2, updated.size());
        assertEquals(history, updated.subList(0, history.size()));
        assertTrue(updated.get(history.size()).endsWith("Assigned to technician #" + second));
        List<TicketActivity> audit = desk.auditLog();
        assertEquals(List.of("STATUS", "ASSIGNED"), audit.stream().limit(2).map(TicketActivity::kind).toList());
        verifyReassignmentEvents(id, admin.id(), first, second);

        login("first");
        assertTrue(desk.list().isEmpty());
        assertTrue(desk.activity().isEmpty());
        assertThrows(UnauthorizedActionException.class, () -> desk.history(id));
        assertThrows(UnauthorizedActionException.class, () -> desk.comment(before, "Stale access"));
        login("student");
        assertEquals(audit, desk.activity());
        login("second");
        assertEquals(after, row(id));
        assertEquals(updated, desk.history(id));
        assertEquals(audit, desk.activity());
        desk.transition(after, Status.IN_PROGRESS, "");
        assertEquals(Status.IN_PROGRESS, row(id).status());
    }

    private void verifyReassignmentEvents(long ticketId, long admin, long first, long second) throws SQLException {
        try (var connection = DatabaseConnection.getConnection();
             var query = connection.prepareStatement("""
                     SELECT actor_id, kind, old_status, new_status, old_assignee_id, new_assignee_id
                     FROM ticket_events WHERE ticket_id=? ORDER BY id DESC LIMIT 2
                     """)) {
            query.setLong(1, ticketId);
            try (var events = query.executeQuery()) {
                for (String kind : List.of("STATUS", "ASSIGNED")) {
                    assertTrue(events.next());
                    assertEquals(admin, events.getLong("actor_id"));
                    assertEquals(kind, events.getString("kind"));
                    assertEquals("IN_PROGRESS", events.getString("old_status"));
                    assertEquals("ASSIGNED", events.getString("new_status"));
                    assertEquals(first, events.getLong("old_assignee_id"));
                    assertEquals(second, events.getLong("new_assignee_id"));
                }
            }
        }
    }

    @Test void changingPriorityRecalculatesDeadlineFromCreationAndRejectsMissingPriority() throws Exception {
        long id = desk.create("Lab outage", "No connection", "Network", Priority.LOW);
        SupportTicket original = row(id);
        assertThrows(IllegalArgumentException.class, () -> desk.edit(original, original.title(),
                original.description(), original.category(), null));
        assertEquals(original, row(id));
        desk.edit(original, original.title(), original.description(), original.category(), Priority.CRITICAL);
        SupportTicket updated = row(id);
        assertEquals(original.created(), updated.created());
        assertEquals(original.created().plusSeconds(4 * 3600), SlaPolicy.deadline(updated));
        assertFalse(SlaPolicy.isOverdue(updated, SlaPolicy.deadline(updated)));
        assertTrue(SlaPolicy.isOverdue(updated, SlaPolicy.deadline(updated).plusMillis(1)));
        assertFalse(SlaPolicy.isOverdue(original, SlaPolicy.deadline(updated).plusMillis(1)));
    }

    @Test void concurrentEditorsCannotBothCommitTheSameVersion() throws Exception {
        long id = desk.create("Printer", "Paper jam", "Hardware", Priority.MEDIUM);
        SupportTicket snapshot = row(id);
        var other = new AuthService();
        other.login("owner", password);
        var secondDesk = new TicketService(other);
        var start = new java.util.concurrent.CountDownLatch(1);
        var pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            var writes = new ArrayList<java.util.concurrent.Future<Boolean>>();
            for (TicketService service : List.of(desk, secondDesk)) {
                writes.add(pool.submit(() -> {
                    start.await();
                    try {
                        service.comment(snapshot, "Concurrent update");
                        return true;
                    } catch (IllegalArgumentException stale) {
                        assertTrue(stale.getMessage().contains("Refresh"));
                        return false;
                    }
                }));
            }
            start.countDown();
            assertNotEquals(writes.get(0).get(15, java.util.concurrent.TimeUnit.SECONDS),
                    writes.get(1).get(15, java.util.concurrent.TimeUnit.SECONDS));
            assertEquals(snapshot.version() + 1, row(id).version());
            assertEquals(1, desk.history(id).stream().filter(line -> line.contains("Concurrent update")).count());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test void aVisibleTicketCannotBeUsedToBypassOwnershipWithAForgedSnapshot() throws Exception {
        add("student", Role.USER);
        long other = desk.create("Private ticket", "Owner only", "Software", Priority.HIGH);
        SupportTicket privateTicket = row(other);
        login("student");
        long own = desk.create("My ticket", "Student issue", "Hardware", Priority.LOW);
        SupportTicket visible = row(own);
        var forged = new SupportTicket(other, visible.requesterId(), null, null, visible.requester(),
                visible.title(), visible.description(), visible.category(), visible.priority(), visible.status(),
                visible.created(), visible.updated(), null, privateTicket.version(), visible.type());
        assertThrows(UnauthorizedActionException.class, () -> desk.edit(forged, "New title",
                "Changed description", "Hardware", Priority.LOW));
        assertThrows(UnauthorizedActionException.class, () -> desk.transition(forged, Status.CLOSED, ""));
        assertThrows(UnauthorizedActionException.class, () -> desk.history(other));
        assertEquals(List.of(visible), desk.list());
        login("owner");
        assertEquals(privateTicket, row(other));
        assertEquals(1, desk.history(other).size());
    }

    @Test void reopeningPreservesResolutionHistoryAcrossRestartAndClearsCompletionTimes() throws Exception {
        long tech = add("tech", Role.TECHNICIAN);
        long id = desk.create("Printer", "Paper jam", "Hardware", Priority.HIGH);
        desk.assign(row(id), tech);
        desk.transition(row(id), Status.IN_PROGRESS, "");
        desk.transition(row(id), Status.RESOLVED, "Replaced feeder");
        var resolution = row(id).resolved();
        desk.transition(row(id), Status.CLOSED, "");
        assertEquals(resolution, row(id).resolved());
        assertThrows(InvalidTicketStateException.class, () -> desk.assign(row(id), tech));
        desk.transition(row(id), Status.OPEN, "Jam returned");
        assertFalse(DatabaseInitializer.initialize());
        var restarted = new AuthService();
        restarted.login("owner", password);
        var service = new TicketService(restarted);
        var reopened = service.list().get(0);
        assertEquals(Status.ASSIGNED, reopened.status());
        assertEquals(tech, reopened.assigneeId());
        assertNull(reopened.resolved());
        assertNull(service.dashboard().summary().meanResolutionHours());
        var history = service.history(id);
        assertTrue(history.stream().anyMatch(line -> line.contains("Replaced feeder")));
        assertTrue(history.get(history.size() - 1).contains("Jam returned"));
        try (var connection = DatabaseConnection.getConnection(); var sql = connection.createStatement();
             var data = sql.executeQuery("SELECT closed_at FROM tickets WHERE id=" + id)) {
            assertTrue(data.next());
            assertNull(data.getObject(1));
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

    @Test void filteredCsvPreservesOrderEscapingAndAdministratorAccess() throws Exception {
        long first = desk.create("Printer, \"Lab\"", "Line one\r\nLine two", "Hardware", Priority.HIGH);
        desk.create("Excluded", "Other details", "Hardware", Priority.LOW);
        long last = desk.create("Network", "=1+234", "Network", Priority.MEDIUM);
        String csv = desk.exportFilteredCsv(List.of(last, first));
        assertTrue(csv.startsWith("id,title,category,priority,status,technician,created_at,resolved_at,description\r\n"
                + last + ",\"Network\""));
        assertTrue(csv.contains("\"'=1+234\"\r\n" + first + ",\"Printer, \"\"Lab\"\"\""));
        assertTrue(csv.endsWith("\"Line one\r\nLine two\"\r\n"));
        assertFalse(csv.contains("Excluded"));
        assertThrows(IllegalArgumentException.class, () -> desk.exportFilteredCsv(List.of(-1L)));
        add("student", Role.USER);
        add("tech", Role.TECHNICIAN);
        for (String name : List.of("student", "tech")) {
            login(name);
            assertThrows(UnauthorizedActionException.class, () -> desk.exportFilteredCsv(List.of(first)));
        }
        auth.logout();
        assertThrows(UnauthorizedActionException.class, () -> desk.exportFilteredCsv(List.of()));
    }

    @Test void csvWriteProtectsExistingFilesAndCleansUpAfterFailure() throws Exception {
        Path target = dir.resolve("tickets.csv");
        java.nio.file.Files.writeString(target, "old");
        TicketService.writeCsv(target, "New report");
        assertEquals("New report", java.nio.file.Files.readString(target));
        Path database = DatabaseConnection.file();
        assertThrows(java.io.IOException.class, () -> TicketService.writeCsv(database, "bad"));
        assertTrue(java.nio.file.Files.size(database) > 0);
        Path blocked = java.nio.file.Files.createDirectory(dir.resolve("blocked.csv"));
        assertThrows(java.io.IOException.class, () -> TicketService.writeCsv(blocked, "bad"));
        assertTrue(java.nio.file.Files.isDirectory(blocked));
        try (var files = java.nio.file.Files.list(dir)) {
            assertFalse(files.anyMatch(path -> path.getFileName().toString().startsWith(".ticket-export-")));
        }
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
