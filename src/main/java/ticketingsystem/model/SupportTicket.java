package ticketingsystem.model;

import java.time.Instant;

public record SupportTicket(long id, long requesterId, Long assigneeId, String technician, String requester, String title,
                            String description, String category, Priority priority, Status status,
                            Instant created, Instant updated, Instant resolved, long version) {
    public enum Priority { LOW, MEDIUM, HIGH, CRITICAL }
    public enum Status {
        OPEN, IN_PROGRESS, RESOLVED, CLOSED;

        public boolean canMoveTo(Status next, boolean administrator) {
            return switch (this) {
                case OPEN -> next == IN_PROGRESS;
                case IN_PROGRESS -> next == RESOLVED;
                case RESOLVED -> administrator && (next == CLOSED || next == OPEN);
                case CLOSED -> administrator && next == OPEN;
            };
        }

        @Override public String toString() {
            String label = name().toLowerCase(java.util.Locale.ROOT).replace('_', ' ');
            return Character.toUpperCase(label.charAt(0)) + label.substring(1);
        }
    }
}
