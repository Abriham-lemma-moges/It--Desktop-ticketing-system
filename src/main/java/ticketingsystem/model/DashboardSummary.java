package ticketingsystem.model;

import java.util.Map;
import ticketingsystem.model.SupportTicket.Status;

public record DashboardSummary(long total, Map<Status, Long> byStatus, long urgent, Double meanResolutionHours,
                               Map<String, Long> categories, Map<String, Long> workload) {}
