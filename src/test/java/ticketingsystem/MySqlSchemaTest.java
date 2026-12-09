package ticketingsystem;

import java.sql.Connection;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import ticketingsystem.database.DatabaseConnection;
import ticketingsystem.model.Account;
import ticketingsystem.model.Role;
import ticketingsystem.repository.TicketRepository;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "TICKETING_MYSQL_CHECK", matches = "true")
class MySqlSchemaTest {
    @Test void runtimeAccountCanReadInitializedSchema() throws Exception {
        try (Connection connection = DatabaseConnection.getConnection();
             var statement = connection.prepareStatement("SELECT COUNT(*) FROM ticket_events");
             var rows = statement.executeQuery()) {
            assertTrue(rows.next());
        }
        var repository = new TicketRepository();
        var actor = new Account(0, "", "", "", Role.ADMIN, true);
        assertNotNull(repository.list(actor));
        assertNotNull(repository.summary(actor));
    }
}
