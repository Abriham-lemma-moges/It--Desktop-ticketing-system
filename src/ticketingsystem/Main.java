 package ticketingsystem;

import java.lang.classfile.Label;

import javax.swing.table.TableColumn;
import javax.swing.text.TableView;

import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;

public class Main extends Application {

    private Stage stage;
    private BorderPane root;

    private String currentUsername;
    private String currentRole;

    private int totalTickets = 12;
    private int openTickets = 5;
    private int resolvedTickets = 7;

    @Override
    public void start(Stage stage) {

        this.stage = stage;

        showWelcomeScreen();

        stage.setTitle("IT Desktop Ticketing System");
        stage.setWidth(950);
        stage.setHeight(650);
        stage.show();
    }

    // ================= WELCOME SCREEN =================

    private void showWelcomeScreen() {

        VBox layout = new VBox(20);
        layout.setAlignment(Pos.CENTER);
        layout.setPadding(new Insets(40));

        Label title = new Label("IT DESKTOP TICKETING SYSTEM");
        title.setStyle("-fx-font-size: 28px; -fx-font-weight: bold;");

        Label subtitle = new Label(
            "IT Support and Service Management Platform"
        );

        Button login = new Button("Login");
        Button register = new Button("Register");

        login.setPrefWidth(200);
        register.setPrefWidth(200);

        login.setOnAction(e -> showLoginScreen());
        register.setOnAction(e -> showRegisterScreen());

        layout.getChildren().addAll(
            title, subtitle, login, register
        );

        stage.setScene(new Scene(layout, 950, 650));
    }

    // ================= LOGIN SCREEN =================

    private void showLoginScreen() {

        VBox layout = new VBox(15);
        layout.setAlignment(Pos.CENTER);
        layout.setPadding(new Insets(30));

        Label title = new Label("User Login");
        title.setStyle("-fx-font-size: 25px; -fx-font-weight: bold;");

        TextField username = new TextField();
        username.setPromptText("Enter username");
        username.setMaxWidth(280);

        PasswordField password = new PasswordField();
        password.setPromptText("Enter password");
        password.setMaxWidth(280);

        ComboBox<String> role = new ComboBox<>();
        role.getItems().addAll("Admin", "Technician", "User");
        role.setPromptText("Select your role");
        role.setMaxWidth(280);

        Button loginButton = new Button("Login");
        Button backButton = new Button("Back");

        loginButton.setOnAction(e -> {

            if (username.getText().trim().isEmpty()
                     password.getText().isEmpty()
                     role.getValue() == null) {

                showMessage("Please fill in all fields.");
                return;
            }

            currentUsername = username.getText();
            currentRole = role.getValue();

            showDashboard();
        });

        backButton.setOnAction(e -> showWelcomeScreen());

        layout.getChildren().addAll(
            title, username, password, role,
            loginButton, backButton
        );

        stage.setScene(new Scene(layout, 950, 650));
    }

    // ================= REGISTRATION SCREEN =================

    private void showRegisterScreen() {

        VBox layout = new VBox(12);
        layout.setAlignment(Pos.CENTER);
        layout.setPadding(new Insets(30));

        Label title = new Label("Create New Account");
        title.setStyle("-fx-font-size: 25px; -fx-font-weight: bold;");

        TextField username = new TextField();
        username.setPromptText("Username");
        username.setMaxWidth(280);

        TextField email = new TextField();
        email.setPromptText("Email address");
        email.setMaxWidth(280);

        PasswordField password = new PasswordField();
        password.setPromptText("Password");
        password.setMaxWidth(280);
[11/30/2026 12:46 AM] Abriham Lemma: ComboBox<String> role = new ComboBox<>();
        role.getItems().addAll("User", "Technician");
        role.setPromptText("Select account type");
        role.setMaxWidth(280);

        Button registerButton = new Button("Register");
        Button backButton = new Button("Back");

        registerButton.setOnAction(e -> {

            if (username.getText().trim().isEmpty()
                     email.getText().trim().isEmpty()
                     password.getText().isEmpty()
                     role.getValue() == null) {

                showMessage("Please complete all fields.");
                return;
            }

            if (!email.getText().contains("@")) {
                showMessage("Please enter a valid email.");
                return;
            }

            showMessage("Registration form completed. "
                    + "Database registration will be added next.");

            showWelcomeScreen();
        });

        backButton.setOnAction(e -> showWelcomeScreen());

        layout.getChildren().addAll(
            title, username, email, password,
            role, registerButton, backButton
        );

        stage.setScene(new Scene(layout, 950, 650));
    }

    // ================= MAIN DASHBOARD =================

    private void showDashboard() {

        root = new BorderPane();

        VBox sidebar = new VBox(15);
        sidebar.setPadding(new Insets(25));
        sidebar.setPrefWidth(220);
        sidebar.setStyle("-fx-background-color: #1e293b;");

        Label appName = new Label("TICKETING SYSTEM");
        appName.setStyle(
            "-fx-text-fill: white; -fx-font-size: 17px; "
            + "-fx-font-weight: bold;"
        );

        Label userInfo = new Label(
            currentUsername + "\n" + currentRole
        );
        userInfo.setStyle("-fx-text-fill: white;");

        Button dashboard = createMenuButton("Dashboard");
        Button createTicket = createMenuButton("Create Ticket");
        Button viewTickets = createMenuButton("View Tickets");
        Button manageTickets = createMenuButton("Manage Tickets");
        Button adminPanel = createMenuButton("Admin Panel");
        Button logout = createMenuButton("Logout");

        dashboard.setOnAction(e -> showDashboardContent());
        createTicket.setOnAction(e -> showCreateTicket());
        viewTickets.setOnAction(e -> showViewTickets());

        manageTickets.setOnAction(e -> {

            if (currentRole.equals("Technician")
                     currentRole.equals("Admin")) {
                showManageTickets();
            } else {
                showMessage("Only technicians and administrators "
                        + "can manage tickets.");
            }
        });

        adminPanel.setOnAction(e -> {

            if (currentRole.equals("Admin")) {
                showAdminPanel();
            } else {
                showMessage("Administrator access required.");
            }
        });

        logout.setOnAction(e -> {
            currentUsername = null;
            currentRole = null;
            showWelcomeScreen();
        });

        sidebar.getChildren().addAll(
            appName,
            userInfo,
            new Separator(),
            dashboard,
            createTicket,
            viewTickets
        );
[11/30/2026 12:46 AM] Abriham Lemma: if (currentRole.equals("Technician")
                 currentRole.equals("Admin")) {
            sidebar.getChildren().add(manageTickets);
        }

        if (currentRole.equals("Admin")) {
            sidebar.getChildren().add(adminPanel);
        }

        sidebar.getChildren().add(logout);

        root.setLeft(sidebar);

        showDashboardContent();

        stage.setScene(new Scene(root, 950, 650));
    }

    // ================= DASHBOARD CONTENT =================

    private void showDashboardContent() {

        VBox content = new VBox(20);
        content.setPadding(new Insets(30));

        Label heading = new Label("Dashboard");
        heading.setStyle("-fx-font-size: 27px; -fx-font-weight: bold;");

        Label welcome = new Label(
            "Welcome, " + currentUsername
        );

        HBox cards = new HBox(20);

        cards.getChildren().addAll(
            createCard("Total Tickets", totalTickets),
            createCard("Open Tickets", openTickets),
            createCard("Resolved Tickets", resolvedTickets)
        );

        Label information = new Label(
            "Manage your IT support requests from this dashboard."
        );

        content.getChildren().addAll(
            heading, welcome, cards, information
        );

        root.setCenter(content);
    }

    // ================= CREATE TICKET =================

    private void showCreateTicket() {

        VBox content = new VBox(15);
        content.setPadding(new Insets(30));

        Label heading = new Label("Create Support Ticket");
        heading.setStyle("-fx-font-size: 25px; -fx-font-weight: bold;");

        TextField title = new TextField();
        title.setPromptText("Ticket title");

        TextArea description = new TextArea();
        description.setPromptText("Describe your problem");
        description.setPrefRowCount(4);

        ComboBox<String> priority = new ComboBox<>();
        priority.getItems().addAll(
            "Low", "Medium", "High", "Critical"
        );
        priority.setPromptText("Select priority");

        Button submit = new Button("Submit Ticket");

        submit.setOnAction(e -> {

            if (title.getText().trim().isEmpty()
                     description.getText().trim().isEmpty()
                    || priority.getValue() == null) {

                showMessage("Please complete all ticket fields.");
                return;
            }

            totalTickets++;
            openTickets++;

            showMessage("Ticket submitted successfully!");

            showDashboardContent();
        });

        content.getChildren().addAll(
            heading, new Label("Title"), title,
            new Label("Description"), description,
            new Label("Priority"), priority, submit
        );

        root.setCenter(content);
    }

    // ================= VIEW TICKETS =================

    private void showViewTickets() {

        VBox content = new VBox(15);
        content.setPadding(new Insets(30));

        Label heading = new Label("View Tickets");
        heading.setStyle("-fx-font-size: 25px; -fx-font-weight: bold;");

        TableView<Ticket> table = new TableView<>();

        TableColumn<Ticket, Number> idColumn =
            new TableColumn<>("Ticket ID");
        idColumn.setCellValueFactory(
            data -> new javafx.beans.property.SimpleIntegerProperty(
                data.getValue().getTicketId()
            )
        );

        TableColumn<Ticket, String> titleColumn =
            new TableColumn<>("Title");
        titleColumn.setCellValueFactory(
            data -> new javafx.beans.property.SimpleStringProperty(
                data.getValue().getTitle()
            )
        );

        TableColumn<Ticket, String> priorityColumn =
            new TableColumn<>("Priority");
        priorityColumn.setCellValueFactory(
            data -> new javafx.beans.property.SimpleStringProperty(
                data.getValue().getPriority()
            )
        );
[11/30/2026 12:46 AM] Abriham Lemma: TableColumn<Ticket, String> statusColumn =
            new TableColumn<>("Status");
        statusColumn.setCellValueFactory(
            data -> new javafx.beans.property.SimpleStringProperty(
                data.getValue().getStatus()
            )
        );

        table.getColumns().addAll(
            idColumn, titleColumn, priorityColumn, statusColumn
        );

        content.getChildren().addAll(heading, table);

        root.setCenter(content);
    }

    // ================= MANAGE TICKETS =================

    private void showManageTickets() {

        VBox content = new VBox(15);
        content.setPadding(new Insets(30));

        Label heading = new Label("Manage Support Tickets");
        heading.setStyle("-fx-font-size: 25px; -fx-font-weight: bold;");

        Label information = new Label(
            "Technicians can update ticket statuses here."
        );

        ComboBox<String> status = new ComboBox<>();
        status.getItems().addAll(
            "Open", "In Progress", "Resolved", "Closed"
        );
        status.setPromptText("Select new status");

        Button update = new Button("Update Status");

        update.setOnAction(e -> {

            if (status.getValue() == null) {
                showMessage("Please select a status.");
            } else {
                showMessage(
                    "Status selected: " + status.getValue()
                    + ". Connect ticket manager to save changes."
                );
            }
        });

        content.getChildren().addAll(
            heading, information, status, update
        );

        root.setCenter(content);
    }

    // ================= ADMIN PANEL =================

    private void showAdminPanel() {

        VBox content = new VBox(15);
        content.setPadding(new Insets(30));

        Label heading = new Label("Administrator Panel");
        heading.setStyle("-fx-font-size: 25px; -fx-font-weight: bold;");

        Label information = new Label(
            "Welcome to the system administration panel."
        );

        Button users = new Button("Manage Users");
        Button reports = new Button("View Reports");

        users.setOnAction(e ->
            showMessage("User management will be connected next.")
        );

        reports.setOnAction(e ->
            showMessage("Reports will be implemented next.")
        );

        content.getChildren().addAll(
            heading, information, users, reports
        );

        root.setCenter(content);
    }

    // ================= REUSABLE COMPONENTS =================

    private Button createMenuButton(String text) {

        Button button = new Button(text);
        button.setMaxWidth(Double.MAX_VALUE);
        return button;
    }

    private VBox createCard(String title, int value) {

        VBox card = new VBox(10);

        Label name = new Label(title);
        Label number = new Label(String.valueOf(value));

        name.setStyle("-fx-font-size: 15px;");
        number.setStyle(
            "-fx-font-size: 28px; -fx-font-weight: bold;"
        );

        card.setPadding(new Insets(20));
        card.setPrefWidth(180);
        card.setStyle(
            "-fx-background-color: #e2e8f0; "
            + "-fx-background-radius: 10;"
        );
git config user.namegit config user.name
        card.getChildren().addAll(name, number);

        return card;
    }

    private void showMessage(String message) {

        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("IT Ticketing System");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    public static void main(String[] args) {
        launch(args);
    }
}