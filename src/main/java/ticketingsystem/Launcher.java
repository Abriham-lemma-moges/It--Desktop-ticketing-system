package ticketingsystem;

import java.io.*;
import java.nio.file.*;
import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import ticketingsystem.database.DatabaseConnection;

/** Classpath entry point used by jpackage. */
public final class Launcher {
    private Launcher() {}
    private static volatile Path smokeDir;
    private static volatile boolean verified;

    public static void main(String[] args) throws IOException {
        String folder = System.getenv("HELPDESK_SMOKE_DIR");
        if (folder == null || folder.isBlank()) {
            Main.main(args);
            return;
        }

        smokeDir = Path.of(folder).toAbsolutePath();
        try (var log = new PrintStream(Files.newOutputStream(smokeDir.resolve("startup.log"),
                StandardOpenOption.CREATE_NEW), true, java.nio.charset.StandardCharsets.UTF_8)) {
            System.setErr(log);
            System.setProperty("helpdesk.data", smokeDir.toString());
            System.err.println("JVM " + Runtime.version() + " PID " + ProcessHandle.current().pid());
            System.err.println("SQLite path: " + DatabaseConnection.file());
            Main.main(args);
            if (!verified) throw new IllegalStateException("JavaFX stopped before startup verification");
            System.err.println("JavaFX shutdown complete");
            Files.createFile(smokeDir.resolve("passed"));
        } catch (Throwable failure) {
            Files.writeString(smokeDir.resolve("failure.log"), failure.toString());
            throw failure;
        }
    }

    public static void startupFailed(Throwable failure) {
        if (smokeDir == null) return;
        failure.printStackTrace(System.err);
        Platform.exit();
    }

    public static void checkStartup(Parent root, boolean firstRun) {
        if (smokeDir == null) return;
        System.err.println("SQLite initialization committed. First run: " + firstRun);
        Platform.runLater(() -> {
            try {
                var window = root.getScene().getWindow();
                root.applyCss();
                root.layout();
                System.err.println("JavaFX showing=" + window.isShowing() + " size=" +
                        window.getWidth() + "x" + window.getHeight());
                if (!window.isShowing() || window.getWidth() <= 0 || window.getHeight() <= 0 ||
                        !firstRun || root.lookupAll(".button").stream().noneMatch(node ->
                        node instanceof Button b && b.isVisible() && !b.isDisabled()
                                && "Create administrator".equals(b.getText())))
                    throw new IllegalStateException("First-run form not ready");
                try (var db = DatabaseConnection.getConnection(); var sql = db.createStatement();
                     var rows = sql.executeQuery("""
                        SELECT (SELECT count(*) FROM users), (SELECT count(*) FROM categories),
                               (SELECT count(*) FROM tickets), (SELECT count(*) FROM ticket_events)
                        """)) {
                    if (!rows.next() || rows.getInt(1) != 0 || rows.getInt(2) < 3
                            || rows.getInt(3) != 0 || rows.getInt(4) != 0)
                        throw new IllegalStateException("Unexpected initial database contents");
                }
                System.err.println("First-run form and reopened SQLite database verified");
                verified = true;
                Platform.exit();
            } catch (Throwable failure) {
                startupFailed(failure);
            }
        });
    }
}
