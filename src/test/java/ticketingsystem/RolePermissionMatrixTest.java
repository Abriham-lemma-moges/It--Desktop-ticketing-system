package ticketingsystem;

import java.util.Set;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import ticketingsystem.model.Account;
import ticketingsystem.model.Admin;
import ticketingsystem.model.Customer;
import ticketingsystem.model.Role;
import ticketingsystem.model.Technician;
import ticketingsystem.model.User;
import ticketingsystem.model.User.Permission;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static ticketingsystem.model.User.Permission.*;

class RolePermissionMatrixTest {
    @ParameterizedTest
    @EnumSource(Role.class)
    void roleGrantsExactlyItsExpectedPermissions(Role role) {
        User user = User.from(new Account(1, "alex", "Alex", "alex@example.org", role, true));
        Set<Permission> expected = switch (role) {
            case ADMIN -> {
                assertInstanceOf(Admin.class, user);
                yield Set.of(CREATE, WORK, CLOSE, REOPEN, MANAGE);
            }
            case TECHNICIAN -> {
                assertInstanceOf(Technician.class, user);
                yield Set.of(WORK);
            }
            case USER -> {
                assertInstanceOf(Customer.class, user);
                yield Set.of(CREATE, CLOSE, REOPEN);
            }
        };

        assertEquals(expected, user.getPermissions());
        for (Permission permission : Permission.values()) {
            assertEquals(expected.contains(permission), user.allows(permission),
                    role + " permission " + permission);
        }
    }
}
