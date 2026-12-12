package ticketingsystem.model;

public interface Assignable {
    boolean canAssign(User actor);
    void validateAssignment(User actor, long technicianId);
}
