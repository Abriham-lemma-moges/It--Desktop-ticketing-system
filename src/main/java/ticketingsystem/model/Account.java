package ticketingsystem.model;

public record Account(long id, String username, String fullName, String email, Role role, boolean active) {}
