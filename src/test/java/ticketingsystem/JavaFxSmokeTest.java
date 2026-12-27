package ticketingsystem;

import java.nio.file.Path;
import java.nio.file.Files;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import ticketingsystem.model.Role;
import ticketingsystem.model.SupportTicket;
import ticketingsystem.service.AuthService;
import ticketingsystem.service.TicketService;
import java.util.UUID;
import java.util.concurrent.*;
import javafx.application.Platform;
import javafx.scene.control.*;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class JavaFxSmokeTest {
    private Stage stage;
    private BorderPane root;

    @Test void bootstrapSignInAndNavigate(@TempDir Path dir) throws Exception {
        System.setProperty("helpdesk.data", dir.toString());
        if (!Boolean.getBoolean("helpdesk.nativeTest")) {
            System.setProperty("glass.platform", "Monocle");
            System.setProperty("monocle.platform", "Headless");
            System.setProperty("headless.geometry", "1600x1050-32");
        }
        System.setProperty("prism.order", "sw");
        String secret = UUID.randomUUID().toString();
        Platform.startup(() -> Platform.setImplicitExit(false));
        try {
            fx(() -> {
                stage = new Stage();
                new Main().start(stage);
                assertTrue(stage.isShowing());
                assertEquals(Main.APP_NAME, stage.getTitle());
                assertEquals(7, stage.getIcons().size());
                assertTrue(stage.getIcons().stream().noneMatch(image -> image.isError()));
                assertTrue(stage.getScene().getStylesheets().get(0).endsWith("obsidian.css"));
                root = (BorderPane) stage.getScene().getRoot();
                return null;
            });
            ready();
            resize(760, 540);
            fx(() -> {
                assertAuthenticationFits();
                capture("administrator-setup-compact");
                ScrollPane scroll = (ScrollPane) root.getCenter();
                scroll.setVvalue(1);
                layout();
                capture("administrator-setup-compact-bottom");
                return null;
            });
            resize(1180, 760);
            fx(() -> {
                assertAuthenticationFits();
                capture("administrator-setup");
                fill("username", "owner");
                fill("fullName", "Test Owner");
                fill("email", "owner@example.org");
                fill("password", secret);
                fill("confirmation", secret);
                button("Create administrator").fire();
                return null;
            });
            ready();
            // Exercise the actual registration form before creating the remaining fixtures.
            fx(() -> {
                button("Create a requester account").fire();
                assertAuthenticationFits();
                capture("registration");
                fill("username", "customer");
                fill("fullName", "Demo Customer");
                fill("email", "customer@example.org");
                fill("password", secret);
                fill("confirmation", "different-password");
                button("Create account").fire();
                assertTrue(((Label) root.lookup(".feedback")).getText().contains("do not match"));
                fill("password", "short");
                fill("confirmation", "short");
                button("Create account").fire();
                return null;
            });
            ready();
            fx(() -> {
                assertTrue(((Label) root.lookup(".feedback")).getText().contains("8"));
                fill("password", secret);
                fill("confirmation", secret);
                button("Create account").fire();
                return null;
            });
            ready();
            fx(() -> {
                assertTrue(button("Sign in").isDefaultButton());
                return null;
            });
            // Populate only the temporary test database with realistic demonstration records.
            AuthService fixture = new AuthService();
            fixture.register("technician", "Demo Technician", "technician@example.org", secret.toCharArray());
            fixture.register("support", "Demo Support", "support@example.org", secret.toCharArray());
            fixture.login("owner", secret.toCharArray());
            long technician = fixture.accounts().stream().filter(a -> a.username().equals("technician")).findFirst().orElseThrow().id();
            fixture.setAccess(technician, Role.TECHNICIAN, true);
            long support = fixture.accounts().stream().filter(a -> a.username().equals("support")).findFirst().orElseThrow().id();
            fixture.setAccess(support, Role.TECHNICIAN, true);
            fixture.login("customer", secret.toCharArray());
            TicketService service = new TicketService(fixture);
            service.create("Lab network outage", "Cannot connect to the lab network.", "Network", SupportTicket.Priority.HIGH);
            service.create("Workstation fails to boot", "Desktop does not power on.", "Hardware", SupportTicket.Priority.MEDIUM);
            service.create("Software installation", "Required application will not install.", "Software", SupportTicket.Priority.LOW);
            fixture.login("owner", secret.toCharArray());
            service.assign(service.list().stream().filter(t -> t.category().equals("Network")).findFirst().orElseThrow(), technician);
            // Additional real records in the temporary SQLite database make each lifecycle
            // status visible while preserving the requester and technician scope checks.
            long work = service.create("Lab switch configuration", "Configure the replacement network switch.", "Network", SupportTicket.Priority.HIGH);
            service.assign(ticket(service, work), support);
            service.transition(ticket(service, work), SupportTicket.Status.IN_PROGRESS, "");
            long repair = service.create("Replace damaged monitor", "A lab display shows a persistent hardware fault.", "Hardware", SupportTicket.Priority.MEDIUM);
            service.assign(ticket(service, repair), support);
            service.transition(ticket(service, repair), SupportTicket.Status.IN_PROGRESS, "");
            service.transition(ticket(service, repair), SupportTicket.Status.RESOLVED, "Display replaced and tested.");
            long update = service.create("Install teaching application", "Install the required application on a lab machine.", "Software", SupportTicket.Priority.LOW);
            service.assign(ticket(service, update), support);
            service.transition(ticket(service, update), SupportTicket.Status.IN_PROGRESS, "");
            service.transition(ticket(service, update), SupportTicket.Status.RESOLVED, "Application installed and verified.");
            service.transition(ticket(service, update), SupportTicket.Status.CLOSED, "");
            service.create("Printer unavailable", "The shared printer is not responding.", "Hardware", SupportTicket.Priority.MEDIUM);
            fixture.logout();
            for (double width : new double[]{760, 1180}) {
                resize(width, width == 760 ? 540 : 760);
                fx(() -> {
                    button("Create a requester account").fire();
                    layout();
                    assertInstanceOf(ScrollPane.class, root.getCenter());
                    assertFalse(button("Create account").isDisabled());
                    assertAuthenticationFits();
                    if (width == 760) {
                        capture("registration-compact");
                        ScrollPane registration = (ScrollPane) root.getCenter();
                        registration.setVvalue(1);
                        layout();
                        capture("registration-compact-bottom");
                    }
                    else capture("registration");
                    button("Back to sign in").fire();
                    assertTrue(button("Sign in").isDefaultButton());
                    assertAuthenticationFits();
                    if (width == 760) capture("login-compact");
                    return null;
                });
            }
            fx(() -> {
                assertTrue(root.lookup("#username").isFocusTraversable());
                assertTrue(root.lookup("#password").isFocusTraversable());
                assertTrue(button("Sign in").isFocusTraversable());
                capture("login");
                fill("username", "owner");
                fill("password", secret);
                button("Sign in").fire();
                return null;
            });
            ready();
            resize(1440, 1000);
            fx(() -> {
                assertCoreDashboard(7);
                capture("administrator-dashboard");
                return null;
            });
            resize(760, 540);
            fx(() -> {
                ScrollPane scroll = (ScrollPane) root.getCenter();
                assertTrue(scroll.getContent().getLayoutBounds().getWidth() <= scroll.getViewportBounds().getWidth() + 2,
                        "Dashboard must fit the compact viewport");
                capture("compact-dashboard");
                return null;
            });
            resize(1180, 760);
            fx(() -> {
                assertCoreDashboard(7);
                capture("administrator-standard");
                return null;
            });
            verifyDashboardInteractions();
            for (String screen : new String[]{"Users & Roles","Categories","Reports","Analytics","Create Ticket","All Tickets","Settings","Sign out"}) {
                fx(() -> { button(screen).fire(); return null; });
                ready();
                if (!screen.equals("Sign out")) {
                    fx(() -> { capture(screen.toLowerCase(java.util.Locale.ROOT).replace(" & ", "-").replace(" ", "-")); return null; });
                }
                if (screen.equals("Settings")) {
                    fx(() -> {
                        assertFalse(button("Back up database").isDisabled());
                        assertFalse(button("Restore database").isDisabled());
                        capture("database-recovery");
                        return null;
                    });
                }
                if (screen.equals("All Tickets")) {
                    verifyRefreshPreservesFilters();
                    fx(() -> {
                        TableView<?> queue = (TableView<?>) root.lookup(".table-view");
                        queue.getSelectionModel().selectFirst();
                        queue.fireEvent(new javafx.scene.input.KeyEvent(javafx.scene.input.KeyEvent.KEY_PRESSED,
                                "", "", javafx.scene.input.KeyCode.ENTER, false, false, false, false));
                        return null;
                    });
                    ready();
                    fx(() -> {
                        assertFalse(button("Assign technician").isDisabled());
                        capture("ticket-detail");
                        button("Add comment").fire();
                        return null;
                    });
                    verifyDetailFeedback();
                }
            }
            for (String role : new String[]{"technician", "customer"}) {
                fx(() -> {
                    assertTrue(button("Sign in").isDefaultButton());
                    fill("username", role);
                    fill("password", secret);
                    button("Sign in").fire();
                    return null;
                });
                ready();
                resize(760, 540);
                fx(() -> {
                    assertCoreDashboard(role.equals("technician") ? 1 : 3);
                    capture(role + "-compact");
                    return null;
                });
                resize(1440, 1000);
                fx(() -> {
                    assertCoreDashboard(role.equals("technician") ? 1 : 3);
                    capture(role + "-dashboard");
                    button("View tickets").fire();
                    return null;
                });
                ready();
                fx(() -> {
                    TableView<?> queue = (TableView<?>) root.lookup(".table-view");
                    assertEquals(role.equals("technician") ? 1 : 3, queue.getItems().size());
                    assertTrue(queue.isFocusTraversable());
                    assertTrue(root.lookupAll(".button").stream().noneMatch(node ->
                            node instanceof Button button && button.getText().equals("Export filtered CSV")));
                    capture(role + "-queue");
                    queue.getSelectionModel().selectFirst();
                    button("Open selected").fire();
                    return null;
                });
                ready();
                fx(() -> {
                    capture(role + "-ticket-detail");
                    assertTrue(root.lookupAll(".button").stream().noneMatch(node ->
                            node instanceof Button button && button.getText().equals("Assign technician")));
                    if (role.equals("technician")) {
                        assertTrue(root.lookupAll(".button").stream().anyMatch(node ->
                                node instanceof Button button && button.getText().startsWith("Move to ")));
                    }
                    button("Settings").fire();
                    layout();
                    assertTrue(root.lookupAll(".button").stream().noneMatch(node -> node instanceof Button b
                            && (b.getText().equals("Back up database") || b.getText().equals("Restore database"))));
                    button("Sign out").fire();
                    return null;
                });
                ready();
            }
            fx(() -> { assertTrue(button("Sign in").isDefaultButton()); return null; });
            verifyTicketActions(secret);
        } finally {
            fx(() -> { if (stage != null) stage.close(); return null; });
            Platform.exit();
            System.clearProperty("helpdesk.data");
        }
    }

    private static <T> T fx(Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        Platform.runLater(task);
        return task.get(20, TimeUnit.SECONDS);
    }

    private void verifyDetailFeedback() throws Exception {
        ready();
        fx(() -> {
            assertFalse(((Label) root.lookup(".feedback")).getText().isBlank());
            ((TextArea) root.lookup(".text-area")).setText("Confirmed the reported issue.");
            button("Add comment").fire();
            return null;
        });
        ready();
        fx(() -> {
            assertEquals("Comment added.", ((Label) root.lookup(".feedback")).getText());
            assertTrue(root.lookupAll(".history-entry").stream()
                    .anyMatch(node -> ((Label) node).getText().contains("Confirmed the reported issue.")));
            capture("comment-confirmation");
            return null;
        });
        resize(760, 540);
        fx(() -> {
            ScrollPane scroll = (ScrollPane) root.getCenter();
            assertTrue(scroll.getContent().getLayoutBounds().getWidth() <= scroll.getViewportBounds().getWidth() + 2);
            assertTrue(((Label) root.lookup(".heading")).isWrapText());
            assertTrue(root.lookupAll(".ticket-description").stream()
                    .anyMatch(node -> ((Label) node).getText().startsWith("Requester: ")));
            capture("compact-ticket-detail");
            return null;
        });
        resize(1180, 760);
    }
    private void verifyRefreshPreservesFilters() throws Exception {
        fx(() -> {
            fill("ticket-search", "network");
            ((ComboBox<?>) root.lookup("#status-filter")).getSelectionModel().select(SupportTicket.Status.ASSIGNED.ordinal());
            ((ComboBox<?>) root.lookup("#priority-filter")).getSelectionModel().select(SupportTicket.Priority.HIGH.ordinal());
            capture("filters-before-refresh");
            button("Refresh").fire();
            return null;
        });
        ready();
        fx(() -> {
            assertEquals("network", ((TextField) root.lookup("#ticket-search")).getText());
            assertEquals(SupportTicket.Status.ASSIGNED, ((ComboBox<?>) root.lookup("#status-filter")).getValue());
            assertEquals(SupportTicket.Priority.HIGH, ((ComboBox<?>) root.lookup("#priority-filter")).getValue());
            TableView<?> queue = (TableView<?>) root.lookup(".table-view");
            assertEquals(1, queue.getItems().size());
            assertEquals("Lab network outage", ((SupportTicket) queue.getItems().get(0)).title());
            assertFalse(button("Export filtered CSV").isDisabled());
            capture("filters-after-refresh");
            CheckBox overdue = (CheckBox) root.lookupAll(".check-box").stream()
                    .filter(node -> node instanceof CheckBox box && box.getText().equals("Overdue only"))
                    .findFirst().orElseThrow();
            overdue.fire();
            assertTrue(queue.getItems().isEmpty());
            overdue.fire();
            assertEquals(1, queue.getItems().size());
            fill("ticket-search", "no matching tickets");
            assertTrue(button("Export filtered CSV").isDisabled());
            button("Clear filters").fire();
            assertEquals(7, queue.getItems().size());
            capture("filters-cleared");
            return null;
        });
    }
    private void ready() throws Exception {
        for (int i = 0; i < 400; i++) {
            if (fx(() -> { layout(); return !root.isDisabled(); })) return;
            Thread.sleep(50);
        }
        fail("UI still busy");
    }

    private void resize(double width, double height) throws Exception {
        fx(() -> {
            stage.setWidth(width);
            stage.setHeight(height);
            return null;
        });
        for (int attempt = 0; attempt < 160; attempt++) {
            if (attempt > 0 && attempt % 20 == 0) {
                fx(() -> {
                    stage.setWidth(width);
                    stage.setHeight(height);
                    return null;
                });
            }
            if (fx(() -> {
                layout();
                return Math.abs(root.getWidth() - width) < 30 && Math.abs(root.getHeight() - height) < 45;
            })) return;
            Thread.sleep(30);
        }
        fail("Window did not resize to " + width + " x " + height + fx(() ->
                ", actual scene " + root.getWidth() + " x " + root.getHeight()));
    }

    private void verifyDashboardInteractions() throws Exception {
        fx(() -> {
            var pie = root.lookupAll(".chart").stream().filter(javafx.scene.chart.PieChart.class::isInstance)
                    .map(javafx.scene.chart.PieChart.class::cast).findFirst().orElseThrow();
            assertEquals(7, pie.getData().stream().mapToDouble(javafx.scene.chart.PieChart.Data::getPieValue).sum());
            select("distribution-group", "Priority");
            assertEquals(4, pie.getData().size());
            select("trend-days", 7);
            var trend = (javafx.scene.chart.AreaChart<?, ?>) root.lookupAll(".chart").stream()
                    .filter(javafx.scene.chart.AreaChart.class::isInstance).findFirst().orElseThrow();
            assertEquals(7, trend.getData().get(0).getData().size());
            ScrollPane scroll = (ScrollPane) root.getCenter();
            scroll.setVvalue(1);
            layout();
            capture("recent-activity");
            Button notifications = (Button) root.lookup("#notifications");
            assertTrue(notifications.getText().contains("23"));
            notifications.fire();
            return null;
        });
        ready();
        fx(() -> {
            assertEquals("Notifications", ((Button) root.lookup("#notifications")).getText());
            assertEquals(23, root.lookupAll(".activity-item").size());
            var search = (TextField) root.lookup("#global-search");
            search.setText("printer");
            search.fireEvent(new javafx.event.ActionEvent());
            return null;
        });
        ready();
        fx(() -> {
            TableView<?> queue = (TableView<?>) root.lookup(".table-view");
            assertEquals(1, queue.getItems().size());
            select("status-filter", SupportTicket.Status.ASSIGNED);
            assertTrue(queue.getItems().isEmpty());
            button("Clear filters").fire();
            select("priority-filter", SupportTicket.Priority.HIGH);
            assertEquals(2, queue.getItems().size());
            fill("ticket-search", "HD-1");
            assertEquals(1, queue.getItems().size());
            button("Clear filters").fire();
            assertEquals(7, queue.getItems().size());
            return null;
        });
    }

    private void verifyTicketActions(String secret) throws Exception {
        fx(() -> {
            fill("username", "owner");
            fill("password", secret);
            button("Sign in").fire();
            return null;
        });
        ready();
        fx(() -> { button("New ticket").fire(); return null; });
        ready();
        fx(() -> {
            fill("ticket-title", "Presentation test");
            ((TextArea) root.lookup("#ticket-description")).setText("Verify the ticket workflow.");
            select("ticket-category", "Hardware");
            button("Save ticket").fire();
            return null;
        });
        ready();
        fx(() -> { button("Assign least busy technician").fire(); return null; });
        ready();
        fx(() -> { button("Move to In progress").fire(); return null; });
        ready();
        fx(() -> {
            assertFalse(button("Move to Resolved").isDisabled());
            assertTrue(root.lookupAll(".history-entry").size() >= 4);
            button("Sign out").fire();
            return null;
        });
        ready();
    }

    @SuppressWarnings("unchecked")
    private <T> void select(String id, T value) {
        ComboBox<T> control = (ComboBox<T>) root.lookup("#" + id);
        control.setValue(value);
        control.fireEvent(new javafx.event.ActionEvent());
    }

    private static SupportTicket ticket(TicketService service, long id) throws Exception {
        return service.list().stream().filter(row -> row.id() == id).findFirst().orElseThrow();
    }

    private void assertCoreDashboard(long expectedTotal) {
        layout();
        assertEquals(6, root.lookupAll(".kpi").size());
        assertEquals(1, root.lookupAll(".core-hero").size());
        var total = root.lookupAll(".kpi").stream().filter(node -> node.getStyleClass().contains("gold"))
                .findFirst().orElseThrow();
        assertEquals(Long.toString(expectedTotal), ((Label) total.lookup(".number")).getText());
    }

    private void assertAuthenticationFits() {
        layout();
        ScrollPane scroll = (ScrollPane) root.getCenter();
        assertTrue(scroll.getContent().getLayoutBounds().getWidth() <= scroll.getViewportBounds().getWidth() + 2,
                "Authentication must fit the available width");
        assertTrue(root.lookup("#username").isFocusTraversable());
        assertTrue(root.lookup("#password").isFocusTraversable());
        assertNotNull(root.lookup(".auth-field-row .core-icon"));
        var card = root.lookup(".auth-panel");
        var bounds = card.localToScene(card.getLayoutBounds());
        var viewport = scroll.lookup(".viewport");
        var area = viewport.localToScene(viewport.getLayoutBounds());
        assertEquals(area.getCenterX(), bounds.getCenterX(), 2, "Card centered horizontally");
        if (bounds.getHeight() <= area.getHeight() - 36)
            assertEquals(area.getCenterY(), bounds.getCenterY(), 2, "Card centered vertically");
        assertEquals(Main.APP_NAME, ((Label) root.lookup(".auth-product")).getText());
        assertTrue(((Label) root.lookup(".auth-product")).getFont().getSize()
                > ((Label) root.lookup(".auth-compact-brand")).getFont().getSize());
    }

    private void capture(String name) throws Exception {
        String directory = System.getProperty("helpdesk.screenshots");
        if (directory == null) return;
        layout();
        javafx.scene.SnapshotParameters parameters = new javafx.scene.SnapshotParameters();
        parameters.setViewport(new javafx.geometry.Rectangle2D(0, 0, root.getWidth(), root.getHeight()));
        var snapshot = root.snapshot(parameters, null);
        int width = (int) snapshot.getWidth(), height = (int) snapshot.getHeight();
        int[] pixels = new int[width * height];
        snapshot.getPixelReader().getPixels(0, 0, width, height,
                javafx.scene.image.PixelFormat.getIntArgbInstance(), pixels, 0, width);
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, width, height, pixels, 0, width);
        Path output = Path.of(directory);
        Files.createDirectories(output);
        ImageIO.write(image, "png", output.resolve(name + ".png").toFile());
    }

    private void layout() { root.applyCss(); root.layout(); }
    private void fill(String id, String text) {
        layout();
        ((TextField)root.lookup("#" + id)).setText(text);
    }
    private Button button(String text) {
        layout();
        return root.lookupAll(".button").stream()
                .filter(node -> node instanceof Button button && text.equals(button.getText()))
                .map(Button.class::cast).findFirst().orElseThrow(() -> new AssertionError("Missing button " + text));
    }
}
