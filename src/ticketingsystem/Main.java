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
}
