package ticketingsystem.model;

import java.time.Instant;

public record SupportTicket(long id, long requesterId, Long assigneeId, String technician, String requester, String title,
                            String description, String category, Priority priority, Status status,
                            Instant created, Instant updated, Instant resolved, long version, TicketType type) {
    public enum Priority { LOW, MEDIUM, HIGH, CRITICAL }
    public enum Status {
        OPEN, ASSIGNED, IN_PROGRESS, RESOLVED, CLOSED;

        @Override public String toString() {
            String label = name().toLowerCase(java.util.Locale.ROOT).replace('_', ' ');
            return Character.toUpperCase(label.charAt(0)) + label.substring(1);
        }
    }
}
