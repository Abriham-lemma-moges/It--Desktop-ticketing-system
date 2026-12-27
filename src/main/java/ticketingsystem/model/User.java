package ticketingsystem.model;

import java.util.Set;

public abstract sealed class User permits Customer, Technician, Admin {
    public enum Permission { CREATE, WORK, CLOSE, REOPEN, MANAGE }
    private final Account account;

    protected User(Account account, Role expected) {
        if (!account.active() || account.role() != expected) throw new IllegalArgumentException("Invalid account role.");
        this.account = account;
    }

    public static User from(Account account) {
        return switch (account.role()) {
            case ADMIN -> new Admin(account);
            case TECHNICIAN -> new Technician(account);
            case USER -> new Customer(account);
        };
    }

    public final long id() { return account.id(); }
    public abstract Set<Permission> getPermissions();
    public abstract boolean canRead(SupportTicket row);
    public final boolean allows(Permission permission) { return getPermissions().contains(permission); }
}
