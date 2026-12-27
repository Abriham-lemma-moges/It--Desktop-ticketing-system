package ticketingsystem.model;

import java.time.Instant;

public record TicketActivity(long id, long ticketId, String title, String actor, String kind, Instant created) {}
