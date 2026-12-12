import java.nio.file.Path;
import ticketingsystem.database.DatabaseConnection;
import ticketingsystem.database.DatabaseInitializer;
import ticketingsystem.model.Role;
import ticketingsystem.model.SupportTicket.Priority;
import ticketingsystem.service.AuthService;
import ticketingsystem.service.TicketService;

/** Disposable upgrade fixture. This class is never bundled with the application. */
public final class UpgradeProbe {
    public static void main(String[] args) throws Exception {
        boolean seed = "seed".equals(args[0]);
        if (!DatabaseConnection.file().equals(Path.of(args[1]).toAbsolutePath()))
            throw new IllegalStateException("Unexpected SQLite location");
        if (!seed && !java.nio.file.Files.isRegularFile(DatabaseConnection.file()))
            throw new IllegalStateException("Upgraded database is missing");
        System.out.println("SQLite " + args[0] + " path: " + DatabaseConnection.file());
        if (DatabaseInitializer.initialize() != seed)
            throw new IllegalStateException("Unexpected account setup state");
        var auth = new AuthService();
        var tickets = new TicketService(auth);
        var password = System.getenv("UPGRADE_TEST_SECRET").toCharArray();
        if (seed) auth.bootstrap("upgradeadmin", "Upgrade Test", "upgrade@example.org", password);
        if (auth.login("upgradeadmin", password).role() != Role.ADMIN)
            throw new IllegalStateException("Administrator access lost");
        if (seed) {
            tickets.create("Upgrade check", "Test ticket for upgrade verification", "Hardware", Priority.HIGH);
            tickets.comment(tickets.list().get(0), "Preserve this comment");
        }
        var rows = tickets.list();
        if (rows.size() != 1 || rows.get(0).id() != 1 || !rows.get(0).title().equals("Upgrade check")
                || tickets.history(1).stream().noneMatch(text -> text.contains("Preserve this comment")))
            throw new IllegalStateException("Ticket or history missing");
        System.out.println("Verified administrator login, ticket and history: " + args[0]);
    }
}
