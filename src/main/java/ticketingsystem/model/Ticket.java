package ticketingsystem.model;

public class Ticket {

    private int ticketId;
    private String title;
    private String description;
    private String priority;
    private String status;
    private int userId;

    public Ticket(int ticketId, String title, String description,
                  String priority, String status, int userId) {

        this.ticketId = ticketId;
        this.title = title;
        this.description = description;
        this.priority = priority;
        this.status = status;
        this.userId = userId;
    }

    public int getTicketId() {
        return ticketId;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public String getPriority() {
        return priority;
    }

    public String getStatus() {
        return status;
    }

    public int getUserId() {
        return userId;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public void setPriority(String priority) {
        this.priority = priority;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public boolean isValidPriority() {
        return priority != null &&
            (priority.equalsIgnoreCase("Low") ||
             priority.equalsIgnoreCase("Medium") ||
             priority.equalsIgnoreCase("High") ||
             priority.equalsIgnoreCase("Critical"));
    }

    public boolean isValidStatus() {
        return status != null &&
            (status.equalsIgnoreCase("Open") ||
             status.equalsIgnoreCase("In Progress") ||
             status.equalsIgnoreCase("Resolved") ||
             status.equalsIgnoreCase("Closed"));
    }

    public boolean isValidTicket() {
        return title != null && !title.trim().isEmpty()
            && description != null && !description.trim().isEmpty()
            && isValidPriority() && isValidStatus();
    }
 // Validate ticket title
    public boolean isValidTitle() {
        return title != null &&
               title.trim().length() >= 3;
    }

    // Validate ticket description
    public boolean isValidDescription() {
        return description != null &&
               description.trim().length() >= 5;
    }

    // Update ticket priority safely
    public boolean updatePriority(String newPriority) {
        if (newPriority == null) {
            return false;
        }

        String oldPriority = priority;
        priority = newPriority;

        if (isValidPriority()) {
            return true;
        }

        priority = oldPriority;
        return false;
    }

    // Update ticket status safely
    public boolean updateStatus(String newStatus) {
        if (newStatus == null) {
            return false;
        }

        String oldStatus = status;
        status = newStatus;

        if (isValidStatus()) {
            return true;
        }

        status = oldStatus;
        return false;
    }

    // Validate complete ticket information
    public boolean validateTicket() {
        return isValidTitle() &&
               isValidDescription() &&
               isValidPriority() &&
               isValidStatus();
    }

    // Display ticket information
    public void displayTicketInfo() {
        System.out.println("Ticket ID: " + ticketId);
        System.out.println("Title: " + title);
        System.out.println("Description: " + description);
        System.out.println("Priority: " + priority);
        System.out.println("Status: " + status);
        System.out.println("User ID: " + userId);
    }

}


