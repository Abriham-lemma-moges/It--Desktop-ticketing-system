package ticketingsystem.model;

import java.util.Set;

public final class Technician extends User {
    public Technician(Account account) { super(account, Role.TECHNICIAN); }
    @Override public Set<Permission> getPermissions() { return Set.of(Permission.WORK); }
    @Override public boolean canRead(SupportTicket row) { return java.util.Objects.equals(id(), row.assigneeId()); }
}
