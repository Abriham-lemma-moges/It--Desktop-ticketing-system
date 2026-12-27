package ticketingsystem;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import ticketingsystem.model.Account;
import ticketingsystem.model.Admin;
import ticketingsystem.model.Customer;
import ticketingsystem.model.Role;
import ticketingsystem.model.Technician;
import ticketingsystem.model.User;

import static org.junit.jupiter.api.Assertions.assertThrows;

class AccountRoleValidationTest {
    @ParameterizedTest
    @EnumSource(Role.class)
    void factoryRejectsInactiveAccounts(Role role) {
        Account inactive = account(role, false);
        assertThrows(IllegalArgumentException.class, () -> User.from(inactive));
    }

    @ParameterizedTest
    @EnumSource(Role.class)
    void adminRejectsInactiveOrWrongRole(Role role) {
        Account invalid = account(role, role != Role.ADMIN);
        assertThrows(IllegalArgumentException.class, () -> new Admin(invalid));
    }

    @ParameterizedTest
    @EnumSource(Role.class)
    void technicianRejectsInactiveOrWrongRole(Role role) {
        Account invalid = account(role, role != Role.TECHNICIAN);
        assertThrows(IllegalArgumentException.class, () -> new Technician(invalid));
    }

    @ParameterizedTest
    @EnumSource(Role.class)
    void customerRejectsInactiveOrWrongRole(Role role) {
        Account invalid = account(role, role != Role.USER);
        assertThrows(IllegalArgumentException.class, () -> new Customer(invalid));
    }

    // Keep mismatched accounts active so inactivity cannot mask a missing role check.
    private Account account(Role role, boolean active) {
        return new Account(1, "alex", "Alex", "alex@example.org", role, active);
    }
}
