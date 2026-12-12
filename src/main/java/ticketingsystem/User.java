package ticketingsystem;

import ticketingsystem.model.Account;

/** Compatibility entry point for callers migrating to the shared domain model. */
@Deprecated
public final class User {
    private User() {}
    public static ticketingsystem.model.User from(Account account) {
        return ticketingsystem.model.User.from(account);
    }
}
