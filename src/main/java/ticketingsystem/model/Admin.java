package ticketingsystem.model;

import java.util.Set;

public final class Admin extends User {
    public Admin(Account account) { super(account, Role.ADMIN); }
    @Override public Set<Permission> getPermissions() { return Set.of(Permission.CREATE, Permission.WORK, Permission.MANAGE, Permission.CLOSE, Permission.REOPEN); }
    @Override public boolean canRead(SupportTicket row) { return true; }
}
