package ticketingsystem.service;

import java.time.Duration;
import java.util.*;
import ticketingsystem.model.*;
import ticketingsystem.model.SupportTicket.*;

public final class ReportService implements Reportable {
    @Override public DashboardSummary summarize(List<SupportTicket> rows, List<Account> accounts) {
        var counts = new EnumMap<Status, Long>(Status.class);
        var categories = new TreeMap<String, Long>();
        var workload = new TreeMap<String, Long>();
        for (Account account : accounts) {
            if (account.role() == Role.TECHNICIAN && account.active()) workload.put(account.username(), 0L);
        }
        long urgent = 0, resolved = 0;
        double hours = 0;
        for (SupportTicket row : rows) {
            counts.merge(row.status(), 1L, Long::sum);
            categories.merge(row.category(), 1L, Long::sum);
            if (row.priority() == Priority.CRITICAL || row.priority() == Priority.HIGH) urgent++;
            if (row.status() == Status.ASSIGNED || row.status() == Status.IN_PROGRESS)
                workload.merge(row.technician(), 1L, Long::sum);
            if (row.resolved() != null) {
                hours += Duration.between(row.created(), row.resolved()).toMillis() / 3600000.0;
                resolved++;
            }
        }
        return new DashboardSummary(rows.size(), Map.copyOf(counts), urgent, resolved == 0 ? null : hours / resolved,
                Collections.unmodifiableMap(categories), Collections.unmodifiableMap(workload));
    }
}
