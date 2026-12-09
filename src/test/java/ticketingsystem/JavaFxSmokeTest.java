package ticketingsystem.controller;

import ticketingsystem.Main;
import ticketingsystem.model.Account;
import ticketingsystem.model.DashboardSummary;
import ticketingsystem.model.Role;
import ticketingsystem.service.TicketService;
import java.util.List;
import java.util.Map;
import javafx.scene.layout.VBox;

import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import javafx.application.Platform;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "TICKETING_GUI_CHECK", matches = "true")
class JavaFxSmokeTest {
    @Test void opensThemedSignInAndRegistrationAtDesktopSizes() throws Exception {
        FutureTask<Void> check = new FutureTask<>(() -> {
            Stage stage = new Stage();
            try {
                new Main().start(stage);
                assertTrue(stage.isShowing());
                assertEquals(Main.APP_NAME, stage.getTitle());
                assertTrue(stage.getScene().getStylesheets().get(0).endsWith("obsidian.css"));
                BorderPane root = (BorderPane) stage.getScene().getRoot();

                for (double width : new double[]{760, 1180}) {
                    stage.setWidth(width);
                    stage.setHeight(width == 760 ? 540 : 760);
                    findButton(root, "Create a requester account").fire();
                    root.applyCss();
                    root.layout();
                    assertInstanceOf(ScrollPane.class, root.getCenter());
                    assertTrue(root.lookupAll(".heading").stream()
                            .anyMatch(node -> node instanceof Label label && label.getText().equals("Create your account")));
                    assertFalse(findButton(root, "Create account").isDisabled());
                    findButton(root, "Back to sign in").fire();
                    assertTrue(findButton(root, "Sign in").isDefaultButton());
                }
                VBox dashboard = new VBox();
                root.setCenter(dashboard);
                DashboardView.render(dashboard, new Account(1, "user", "Test User", "example@example.org", Role.USER, true),
                        new TicketService.Dashboard(new DashboardSummary(0, Map.of(), 0, null), List.of(), List.of()),
                        new javafx.scene.control.TableView<>(), () -> {}, id -> {}, false);
                root.applyCss();
                root.layout();
                assertEquals(5, dashboard.lookupAll(".kpi").size());
                assertEquals(1, dashboard.lookupAll(".hero").size());
            } finally {
                stage.close();
            }
            return null;
        });
        Platform.startup(check);
        try {
            check.get(20, TimeUnit.SECONDS);
        } finally {
            Platform.exit();
        }
    }

    private static Button findButton(BorderPane root, String text) {
        root.applyCss();
        root.layout();
        return root.lookupAll(".button").stream()
                .filter(node -> node instanceof Button button && text.equals(button.getText()))
                .map(Button.class::cast)
                .findFirst().orElseThrow(() -> new AssertionError("Missing button: " + text));
    }
}
