package ticketingsystem.service;

import java.util.List;
import ticketingsystem.model.*;

public interface Reportable {
    DashboardSummary summarize(List<SupportTicket> rows, List<Account> accounts);
}
