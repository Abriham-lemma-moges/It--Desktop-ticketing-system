package ticketingsystem;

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
}

}
