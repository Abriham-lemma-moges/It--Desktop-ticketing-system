package ticketingsystem.controller;

import ticketingsystem.Main;
import java.nio.file.Path;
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
        System.setProperty("glass.platform", "Monocle");
        System.setProperty("monocle.platform", "Headless");
        System.setProperty("prism.order", "sw");
        String secret = UUID.randomUUID().toString();
        Platform.startup(() -> Platform.setImplicitExit(false));
        try {
            fx(() -> {
                stage = new Stage();
                new Main().start(stage);
                assertTrue(stage.isShowing());
                assertEquals(Main.APP_NAME, stage.getTitle());
                assertTrue(stage.getScene().getStylesheets().get(0).endsWith("obsidian.css"));
                root = (BorderPane) stage.getScene().getRoot();
                return null;
            });
            ready();
            fx(() -> {
                fill("username", "owner");
                fill("fullName", "Test Owner");
                fill("email", "owner@example.org");
                fill("password", secret);
                fill("confirmation", secret);
                button("Create administrator").fire();
                return null;
            });
            ready();
            fx(() -> {
                for (double width : new double[]{760, 1180}) {
                    stage.setWidth(width);
                    stage.setHeight(width == 760 ? 540 : 760);
                    button("Create a requester account").fire();
                    layout();
                    assertInstanceOf(ScrollPane.class, root.getCenter());
                    assertFalse(button("Create account").isDisabled());
                    button("Back to sign in").fire();
                    assertTrue(button("Sign in").isDefaultButton());
                }
                fill("username", "owner");
                fill("password", secret);
                button("Sign in").fire();
                return null;
            });
            ready();
            fx(() -> {
                assertEquals(6, root.lookupAll(".kpi").size());
                assertEquals(1, root.lookupAll(".hero").size());
                return null;
            });
            for (String screen : new String[]{"Users & Roles","Categories","Reports","Analytics","Create Ticket","All Tickets","Sign out"}) {
                fx(() -> { button(screen).fire(); return null; });
                ready();
            }
            fx(() -> { assertTrue(button("Sign in").isDefaultButton()); return null; });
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

    private void ready() throws Exception {
        for (int i = 0; i < 400; i++) {
            if (fx(() -> { layout(); return !root.isDisabled(); })) return;
            Thread.sleep(50);
        }
        fail("UI still busy");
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
