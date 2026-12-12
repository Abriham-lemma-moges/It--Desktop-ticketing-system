package ticketingsystem.model;

import java.util.Set;

public final class Customer extends User {
    public Customer(Account account) { super(account, Role.USER); }
    @Override public Set<Permission> getPermissions() { return Set.of(Permission.CREATE, Permission.CLOSE, Permission.REOPEN); }
    @Override public boolean canRead(SupportTicket row) { return id() == row.requesterId(); }
}
