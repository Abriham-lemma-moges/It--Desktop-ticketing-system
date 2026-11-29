package ticketingsystem;

public class User {

    private int userId;
    private String username;
    private String passwordHash;
    private String email;
    private String role;

    public User(int userId, String username, String passwordHash,
                String email, String role) {

        this.userId = userId;
        this.username = username;
        this.passwordHash = passwordHash;
        this.email = email;
        this.role = role;
    }

    public int getUserId() {
        return userId;
    }

    public String getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getEmail() {
        return email;
    }

    public String getRole() {
        return role;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public boolean isValidEmail() {
        return email != null &&
            email.matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$");
    }

    public boolean isValidUser() {
        return username != null &&
            !username.trim().isEmpty() &&
            isValidEmail();
    }
}


