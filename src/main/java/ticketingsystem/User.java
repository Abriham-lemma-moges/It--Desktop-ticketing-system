
package ticketingsystem;

public class User {

    private int userId;
    private String username;
    private String passwordHash;
    private String email;
    private String role;

    // Constructor
    public User(int userId, String username,
                String passwordHash, String email, String role) {

        this.userId = userId;
        this.username = username;
        this.passwordHash = passwordHash;
        this.email = email;
        this.role = role;
    }

    // Getters and Setters
    public int getUserId() {
        return userId;
    }

    public void setUserId(int userId) {
        this.userId = userId;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    // Display user information
    @Override
    public String toString() {
        return "User ID: " + userId
                + ", Username: " + username
                + ", Email: " + email
                + ", Role: " + role;
    }

    // Validate username
    public boolean isValidUsername() {
        return username != null &&
               username.trim().length() >= 3;
    }

    // Validate email
    public boolean isValidEmail() {
        return email != null &&
               email.matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    }

    // Validate user role
    public boolean isValidRole() {
        return role != null &&
               (role.equalsIgnoreCase("Admin") ||
                role.equalsIgnoreCase("Technician") ||
                role.equalsIgnoreCase("User"));
    }

    // Validate the complete user account
    public boolean validateAccount() {
        return isValidUsername() &&
               isValidEmail() &&
               isValidRole();
    }

    // Update password
    public void updatePassword(String newPasswordHash) {
        if (newPasswordHash != null &&
            !newPasswordHash.trim().isEmpty()) {

            this.passwordHash = newPasswordHash;
        }
    }

    // Display user information without displaying password
    public void displayUserInfo() {
        System.out.println("User ID: " + userId);
        System.out.println("Username: " + username);
        System.out.println("Email: " + email);
        System.out.println("Role: " + role);
    }
}
