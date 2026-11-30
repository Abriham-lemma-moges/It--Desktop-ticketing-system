package ticketingsystem.model;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class Ticket {

    private int ticketId;
    private String title;
    private String description;
    private String priority;
    private String status;
    private int userId;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss");

    // Constructor for creating a brand-new ticket
    public Ticket(int ticketId, String title, String description,
                  String priority, String status, int userId) {
        this(ticketId, title, description, priority, status, userId,
             LocalDateTime.now(), LocalDateTime.now());
    }

    // Overloaded constructor for loading existing tickets from the database
    public Ticket(int ticketId, String title, String description,
                  String priority, String status, int userId,
                  LocalDateTime createdAt, LocalDateTime updatedAt) {
        this.ticketId = ticketId;
        this.title = title;
        this.description = description;
        this.priority = priority;
        this.status = status;
        this.userId = userId;
        this.createdAt = (createdAt != null) ? createdAt : LocalDateTime.now();
        this.updatedAt = (updatedAt != null) ? updatedAt : this.createdAt;
    }

    // Getters
    public int getTicketId() { return ticketId; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getPriority() { return priority; }
    public String getStatus() { return status; }
    public int getUserId() { return userId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }

    // Setters (consistent with length rules)
    public void setTitle(String title) {
        if (title != null && title.trim().length() >= 3) {
            String trimmed = title.trim();
            if (!trimmed.equals(this.title)) {
                this.title = trimmed;
                updateTimestamp();
            }
        }
    }

    public void setDescription(String description) {
        if (description != null && description.trim().length() >= 5) {
            String trimmed = description.trim();
            if (!trimmed.equals(this.description)) {
                this.description = trimmed;
                updateTimestamp();
            }
        }
    }

    public void setPriority(String priority) {
        updatePriority(priority);
    }

    public void setStatus(String status) {
        updateStatus(status);
    }

    // Validate ticket priority
    public boolean isValidPriority() {
        return priority != null &&
                (priority.equalsIgnoreCase("Low") ||
                 priority.equalsIgnoreCase("Medium") ||
                 priority.equalsIgnoreCase("High") ||
                 priority.equalsIgnoreCase("Critical"));
    }

    // Validate ticket status
    public boolean isValidStatus() {
        return status != null &&
                (status.equalsIgnoreCase("Open") ||
                 status.equalsIgnoreCase("In Progress") ||
                 status.equalsIgnoreCase("Resolved") ||
                 status.equalsIgnoreCase("Closed"));
    }

    // Validate ticket title
    public boolean isValidTitle() {
        return title != null && title.trim().length() >= 3;
    }

    // Validate ticket description
    public boolean isValidDescription() {
        return description != null && description.trim().length() >= 5;
    }

    // Validate complete ticket
    public boolean isValidTicket() {
        return isValidTitle() &&
                isValidDescription() &&
                isValidPriority() &&
                isValidStatus() &&
                ticketId > 0 &&
                userId > 0;
    }

    public boolean validateTicket() {
        return isValidTicket();
    }

    // Update priority safely
    public boolean updatePriority(String newPriority) {
        if (newPriority == null) {
            return false;
        }
        String oldPriority = priority;
        priority = newPriority;

        if (isValidPriority()) {
            updateTimestamp();
            return true;
        }
        priority = oldPriority;
        return false;
    }

    // Update status safely
    public boolean updateStatus(String newStatus) {
        if (newStatus == null) {
            return false;
        }
        String oldStatus = status;
        status = newStatus;

        if (isValidStatus()) {
            updateTimestamp();
            return true;
        }
        status = oldStatus;
        return false;
    }

    // Refresh the "last updated" time (was called above but never defined)
    private void updateTimestamp() {
        this.updatedAt = LocalDateTime.now();
    }

    // Formatted dates (uses DATE_FORMAT)
    public String getFormattedCreatedAt() {
        return createdAt.format(DATE_FORMAT);
    }

    public String getFormattedUpdatedAt() {
        return updatedAt.format(DATE_FORMAT);
    }

    // Time since the ticket was created (uses Duration)
    public Duration getAge() {
        return Duration.between(createdAt, LocalDateTime.now());
    }
}