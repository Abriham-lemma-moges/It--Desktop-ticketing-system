package ticketingsystem;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
public class Main extends Application {

    @Override
    public void start(Stage primaryStage) {

        Label title = new Label("IT Desktop Ticketing System");

        Label welcome = new Label(
            "Welcome to the Ticket Management System"
        );

        VBox layout = new VBox(15);
        layout.getChildren().addAll(title, welcome);

        Scene scene = new Scene(layout, 600, 400);

        primaryStage.setTitle("IT Desktop Ticketing System");
        primaryStage.setScene(scene);
        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
 // Search tickets by status
    public ArrayList<Ticket> getTicketsByStatus(String status) {
        ArrayList<Ticket> result = new ArrayList<>();

        if (status == null) {
            return result;
        }

        for (Ticket ticket : tickets) {
            if (ticket.getStatus().equalsIgnoreCase(status)) {
                result.add(ticket);
            }
        }

        return result;
    }

    // Search tickets by priority
    public ArrayList<Ticket> getTicketsByPriority(String priority) {
        ArrayList<Ticket> result = new ArrayList<>();

        if (priority == null) {
            return result;
        }

        for (Ticket ticket : tickets) {
            if (ticket.getPriority().equalsIgnoreCase(priority)) {
                result.add(ticket);
            }
        }

        return result;
    }

    // Search tickets by user ID
    public ArrayList<Ticket> getTicketsByUserId(int userId) {
        ArrayList<Ticket> result = new ArrayList<>();

        for (Ticket ticket : tickets) {
            if (ticket.getUserId() == userId) {
                result.add(ticket);
            }
        }

        return result;
    }

    // Count all tickets
    public int getTicketCount() {
        return tickets.size();
    }

    // Count tickets by status
    public int getTicketCountByStatus(String status) {
        return getTicketsByStatus(status).size();
    }

    // Display all tickets
    public void displayAllTickets() {
        for (Ticket ticket : tickets) {
            ticket.displayTicketInfo();
            System.out.println("----------------------");
        }
    }

}
