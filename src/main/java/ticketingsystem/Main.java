package ticketingsystem;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;
import ticketingsystem.controller.WorkspaceController;

public class Main extends Application {
    public static final String APP_NAME = "IT Help Desk Ticketing System";

    @Override public void start(Stage stage) throws Exception {
        var loader = new FXMLLoader(Main.class.getResource("/ticketingsystem/fxml/workspace.fxml"));
        var scene = new Scene(loader.load(), 1180, 760);
        scene.getStylesheets().add(Main.class.getResource("/ticketingsystem/css/obsidian.css").toExternalForm());
        stage.setTitle(APP_NAME);
        stage.setMinWidth(760);
        stage.setMinHeight(540);
        stage.setScene(scene);
        stage.show();
    }

    @Override public void stop() {
        WorkspaceController.shutdown();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
