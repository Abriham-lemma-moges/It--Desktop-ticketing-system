package ticketingsystem.controller;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Insets;



import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;

import ticketingsystem.Main;
import ticketingsystem.database.DatabaseFailure;
import ticketingsystem.model.Account;
import ticketingsystem.model.User;
import ticketingsystem.model.Ticket;
import ticketingsystem.service.SlaPolicy;
import ticketingsystem.model.Role;
import ticketingsystem.model.SupportTicket;
import ticketingsystem.model.SupportTicket.Priority;
import ticketingsystem.model.SupportTicket.Status;
import ticketingsystem.service.AuthService;
import ticketingsystem.service.DatabaseRecovery;
import ticketingsystem.service.TicketService;

import java.io.IOException;
import java.sql.SQLException;

import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Function;


public final class WorkspaceController {
    private static final java.util.concurrent.ExecutorService WORKER = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "ticketing-worker");
        thread.setDaemon(true);
        return thread;
    });
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm").withZone(ZoneId.systemDefault());
    @FXML private BorderPane root;
    private AuthService auth;
    private TicketService tickets;
    private Account actor;
    private final Label feedback = new Label();
    private Button activeRoute;
    private final Map<String, Button> routes = new HashMap<>();
    private long lastReadActivity;
    private Button notificationButton;
    private boolean compact;
    private String queueName;

    @FXML private void initialize() {
        feedback.getStyleClass().add("feedback");
        feedback.setWrapText(true);
        feedback.managedProperty().bind(feedback.textProperty().isNotEmpty());
        feedback.visibleProperty().bind(feedback.managedProperty());
        root.setBottom(feedback);
        startDatabase();
    }

    private void startDatabase() {
        root.setCenter(button("Retry opening database", this::startDatabase));
        work(ticketingsystem.database.DatabaseInitializer::initialize, firstRun -> {
            login(firstRun, firstRun);
            ticketingsystem.Launcher.checkStartup(root, firstRun);
        });
    }

    public static void shutdown() {
        WORKER.shutdownNow();
    }

    private void login(boolean registration) {
        login(registration, false);
    }

    private void login(boolean registration, boolean setup) {
        actor = null;
        root.setLeft(null);
        root.setTop(null);
        lastReadActivity = 0;
        compact = false;
        feedback.setText("");
        TextField username = new TextField();
        TextField name = new TextField();
        TextField email = new TextField();
        PasswordEntry password = new PasswordEntry();
        PasswordEntry confirmation = new PasswordEntry();
        username.setId("username");
        name.setId("fullName");
        email.setId("email");
        password.masked.setId("password");
        confirmation.masked.setId("confirmation");
        Button submit = primary(setup ? "Create administrator" : registration ? "Create account" : "Sign in");
        submit.setDefaultButton(true);
        Runnable submitForm = () -> {
            if (registration && !password.value().equals(confirmation.value())) {
                feedback.setText("The passwords do not match.");
                return;
            }
            char[] secret = password.value().toCharArray();
            password.clear();
            confirmation.clear();
            String user = username.getText();
            String fullName = name.getText();
            String address = email.getText();
            work(() -> {
                if (auth == null) {
                    auth = new AuthService();
                    tickets = new TicketService(auth);
                }
                try {
                    if (registration) {
                        if (setup) auth.bootstrap(user, fullName, address, secret);
                        else auth.register(user, fullName, address, secret);
                        return null;
                    }
                    return auth.login(user, secret);
                } finally {
                    Arrays.fill(secret, '\0');
                }
            }, account -> {
                if (registration) {
                    login(false);
                    feedback.setText("Account created. Sign in to continue.");
                } else {
                    actor = account;
                    shell();
                    dashboard();
                }
            });
        };
        submit.setOnAction(event -> submitForm.run());
        VBox card = new VBox(10);
        card.getStyleClass().add("auth-panel");
        HBox compactBrand = new HBox(10, DashboardView.diamond(), label("NEXUS APEX", "auth-compact-brand"));
        compactBrand.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        Label heading = DashboardView.text(setup ? "Set up your administrator"
                : registration ? "Create your account" : "Welcome back", "auth-heading");
        Label instruction = DashboardView.text(setup ? "Create the first administrator account."
                : registration ? "Register to submit and track support requests."
                : "Sign in to your IT help desk workspace.", "auth-instruction");
        VBox formTitle = new VBox(5, heading, instruction);
        formTitle.getStyleClass().add("auth-form-title");
        card.getChildren().addAll(compactBrand, formTitle, authField(CoreVisuals.Icon.USER, field("Username", username)));
        if (registration) card.getChildren().addAll(authField(CoreVisuals.Icon.PROFILE, field("Full name", name)),
                authField(CoreVisuals.Icon.MAIL, field("Email", email)));
        card.getChildren().add(authField(CoreVisuals.Icon.LOCK,
                password.field("Password (" + AuthService.PASSWORD_LENGTH_HINT + ")")));
        if (registration) card.getChildren().add(authField(CoreVisuals.Icon.LOCK, confirmation.field("Confirm password")));
        card.getChildren().add(submit);
        if (!setup) {
            Button alternate = button(registration ? "Back to sign in" : "Create a requester account",
                    () -> login(!registration));
            alternate.getStyleClass().add("auth-alternate");
            card.getChildren().add(alternate);
        }
        card.setMinWidth(0);
        card.setPrefWidth(438);
        card.setMaxWidth(438);
        card.setMaxHeight(Region.USE_PREF_SIZE);

        HBox brand = new HBox(13, CoreVisuals.mark(), label("NEXUS APEX", "auth-wordmark"));
        brand.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        VBox brandPlate = new VBox(6, brand, DashboardView.text("IT Help Desk Ticketing System", "auth-product"),
                DashboardView.text("Network  ·  Support  ·  Service  ·  Resolution", "auth-workflow"));
        brandPlate.getStyleClass().add("core-brand-plate");
        brandPlate.setMaxWidth(560);
        Region space = new Region();
        VBox.setVgrow(space, javafx.scene.layout.Priority.ALWAYS);
        VBox pathway = new VBox(7, DashboardView.text("Network Intelligence Core", "core-caption"),
                CoreVisuals.workflow());
        pathway.setMaxWidth(560);
        pathway.getStyleClass().add("core-pathway");
        VBox identity = new VBox(14, brandPlate, space, pathway);
        identity.setAlignment(javafx.geometry.Pos.TOP_LEFT);
        identity.setMinWidth(0);
        identity.setPrefWidth(560);
        identity.setMaxHeight(Double.MAX_VALUE);
        HBox.setHgrow(identity, javafx.scene.layout.Priority.ALWAYS);
        HBox layout = new HBox(44, identity, card);
        layout.setAlignment(javafx.geometry.Pos.CENTER);
        layout.setMinWidth(0);
        layout.setMaxWidth(1250);
        layout.setMaxHeight(Double.MAX_VALUE);
        layout.getStyleClass().add("auth-layout");

        Region scrim = new Region();
        scrim.setMouseTransparent(true);
        scrim.getStyleClass().add("auth-scrim");
        StackPane wrap = new StackPane(scrim, layout);
        wrap.getStyleClass().add("auth-backdrop");
        wrap.setMinWidth(0);
        var wide = wrap.widthProperty().greaterThanOrEqualTo(880);
        card.minWidthProperty().bind(javafx.beans.binding.Bindings.when(wide).then(400).otherwise(0));
        pathway.visibleProperty().bind(wrap.widthProperty().greaterThanOrEqualTo(1040));
        pathway.managedProperty().bind(pathway.visibleProperty());
        identity.visibleProperty().bind(wide);
        identity.managedProperty().bind(wide);
        compactBrand.visibleProperty().bind(wide.not());
        compactBrand.managedProperty().bind(wide.not());
        wide.addListener((obs, wasWide, isWide) -> {
            if (isWide) scrim.getStyleClass().remove("auth-scrim-compact");
            else scrim.getStyleClass().add("auth-scrim-compact");
        });
        scrim.getStyleClass().add("auth-scrim-compact");

        ScrollPane scroll = new ScrollPane(wrap);
        scroll.getStyleClass().add("auth-scroll");
        scroll.setFitToWidth(true);
        scroll.setFitToHeight(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setPannable(true);
        root.setCenter(scroll);
    }

    private void shell() {
        queueName = switch (actor.role()) {
            case ADMIN -> "All Tickets";
            case TECHNICIAN -> "Assigned Tickets";
            case USER -> "My Tickets";
        };
        routes.clear();
        VBox sidebar = new VBox(5);
        sidebar.getStyleClass().add("sidebar");
        Label product = DashboardView.text(Main.APP_NAME, "sidebar-product");
        product.setMinHeight(Region.USE_PREF_SIZE);
        VBox wordmark = new VBox(3, product, label("NEXUS APEX", "sidebar-brand-name"));
        wordmark.setMinWidth(0);
        HBox.setHgrow(wordmark, javafx.scene.layout.Priority.ALWAYS);
        HBox brand = new HBox(8, DashboardView.diamond(), wordmark);
        brand.getStyleClass().add("sidebar-brand");
        Label name = DashboardView.text(actor.fullName(), "identity-name");
        Label role = label(DashboardView.role(actor.role()), "identity-role");
        VBox profileInfo = new VBox(3, name, role);
        HBox identity = new HBox(9, CoreVisuals.icon(CoreVisuals.Icon.USER), profileInfo);
        identity.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        identity.getStyleClass().add("identity");
        sidebar.getChildren().addAll(brand, identity, route("Dashboard", this::dashboard));
        if (actor.role() != Role.TECHNICIAN) sidebar.getChildren().add(route("Create Ticket", () -> editor(null)));
        sidebar.getChildren().add(route(queueName, this::queue));
        if (actor.role() == Role.ADMIN) sidebar.getChildren().addAll(route("My Tickets", () -> queue("", true)),
                route("Users & Roles", this::accounts), route("Categories", this::categories), route("Reports", this::reports));
        if (actor.role() != Role.USER) sidebar.getChildren().add(route("Analytics", () -> showDashboard(true)));
        sidebar.getChildren().add(route("Knowledge Base", this::help));
        if (actor.role() == Role.ADMIN) sidebar.getChildren().add(route("Audit Log", () -> activity(false)));
        sidebar.getChildren().addAll(route("Settings", this::settings), button("Sign out", this::signOut));
        Region spacer = new Region();
        VBox.setVgrow(spacer, javafx.scene.layout.Priority.ALWAYS);
        InfrastructureView sidebarArt = new InfrastructureView();
        sidebarArt.setPrefSize(180, 87);
        sidebar.getChildren().addAll(spacer, sidebarArt);
        ScrollPane nav = new ScrollPane(sidebar);
        nav.getStyleClass().add("sidebar-scroll");
        nav.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        nav.setFitToWidth(true);
        nav.setFitToHeight(true);
        root.setLeft(nav);

        TextField search = new TextField();
        search.setPromptText("Search tickets by title, requester, or ID");
        search.setId("global-search");
        search.setAccessibleText("Global ticket search");
        search.setOnAction(event -> queue(search.getText(), false));
        HBox.setHgrow(search, javafx.scene.layout.Priority.ALWAYS);
        notificationButton = button("Notifications", () -> activity(true));
        notificationButton.setId("notifications");
        notificationButton.setAccessibleText("Ticket notifications");
        Button help = button("?", this::help);
        help.setAccessibleText("Help");
        MenuItem profile = new MenuItem("Profile");
        profile.setOnAction(event -> profile());
        MenuItem settings = new MenuItem("Settings");
        settings.setOnAction(event -> settings());
        MenuItem signOut = new MenuItem("Sign out");
        signOut.setOnAction(event -> signOut());
        MenuButton account = new MenuButton(actor.username() + " · " + DashboardView.role(actor.role()),
                label(actor.username().substring(0, 1).toUpperCase(Locale.ROOT), "avatar"), profile, settings, signOut);
        account.setMaxWidth(238);
        HBox header = new HBox(10, search, notificationButton, help, account);
        header.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        header.getStyleClass().add("topbar");
        root.setTop(header);
    }

    private void signOut() {
        work(() -> { auth.logout(); return null; }, ignored -> login(false));
    }

    private Button route(String title, Runnable action) {
        Button button = new Button(title, CoreVisuals.icon(switch (title) {
            case "Dashboard" -> CoreVisuals.Icon.HOME;
            case "Create Ticket" -> CoreVisuals.Icon.ADD;
            case "Assigned Tickets" -> CoreVisuals.Icon.ASSIGN;
            case "My Tickets", "All Tickets" -> CoreVisuals.Icon.TICKET;
            case "Users & Roles" -> CoreVisuals.Icon.USER;
            case "Categories" -> CoreVisuals.Icon.ARCHIVE;
            case "Reports" -> CoreVisuals.Icon.REPORT;
            case "Analytics" -> CoreVisuals.Icon.TRACK;
            case "Knowledge Base" -> CoreVisuals.Icon.BOOK;
            case "Audit Log" -> CoreVisuals.Icon.CLOCK;
            default -> CoreVisuals.Icon.SETTINGS;
        }));
        routes.put(title, button);
        button.getStyleClass().add("nav");
        button.setMaxWidth(Double.MAX_VALUE);
        button.setOnAction(event -> action.run());
        return button;
    }

    private void dashboard() {
        showDashboard(false);
    }

    private void showDashboard(boolean analytics) {
        work(tickets::dashboard, data -> {
            VBox content = page(analytics ? "Analytics" : null);
            refreshUnread(data.activity());
            TableView<SupportTicket> latest = ticketTable();
            latest.setItems(FXCollections.observableArrayList(data.rows().stream().limit(5).toList()));
            latest.setPrefHeight(236);
            // The dashboard is a summary; the full queue retains all columns.
            latest.getColumns().get(2).setVisible(false);
            latest.getColumns().get(6).visibleProperty().bind(latest.widthProperty().greaterThanOrEqualTo(710));
            double[] recentWidths = {62, 145, 0, 79, 74, 96, 125, 58};
            for (int i = 0; i < recentWidths.length; i++) {
                latest.getColumns().get(i).setMinWidth(recentWidths[i]);
            }
            DashboardView.render(content, actor, data, latest, this::queue, () -> editor(null), this::openTicket, analytics);
        });
    }

    private void refreshUnread(List<ticketingsystem.model.TicketActivity> entries) {
        long unread = entries.stream().filter(entry -> entry.id() > lastReadActivity).count();
        notificationButton.setText(unread == 0 ? "Notifications" : "Notifications · " + unread);
    }

    private void activity(boolean notifications) {
        work(() -> notifications ? tickets.activity() : tickets.auditLog(), entries -> {
            if (notifications) {
                entries.stream().mapToLong(ticketingsystem.model.TicketActivity::id).max()
                        .ifPresent(latest -> lastReadActivity = latest);
                refreshUnread(entries);
            }
            DashboardView.addActivities(page(notifications ? "Notifications" : "Audit Log"), entries, this::openTicket);
        });
    }

    private void openTicket(long id) {
        work(tickets::list, rows -> rows.stream().filter(ticket -> ticket.id() == id).findFirst()
                .ifPresentOrElse(this::detail, () -> feedback.setText("This ticket is no longer available.")));
    }

    private void reports() {
        work(tickets::list, rows -> {
            VBox content = page("Reports");
            var months = rows.stream().map(WorkspaceController::createdMonth).distinct()
                    .sorted(Comparator.reverseOrder()).toArray(YearMonth[]::new);
            ComboBox<YearMonth> month = choice(months);
            month.setPromptText("All months");
            content.getChildren().addAll(field("Creation month", month),
                    button("All months", () -> month.setValue(null)), button("Export CSV", () -> export(month.getValue())));
        });
    }

    private void categories() {
        work(() -> tickets.categories(true), categories -> {
            VBox content = page("Categories");
            var list = new ListView<>(FXCollections.observableArrayList(categories));
            list.setPlaceholder(new Label("No categories configured."));
            list.setPrefHeight(245);
            TextField name = new TextField();
            CheckBox active = new CheckBox("Active");
            var type = choice(ticketingsystem.model.TicketType.values());
            type.setValue(ticketingsystem.model.TicketType.HARDWARE);
            active.setSelected(true);
            list.getSelectionModel().selectedItemProperty().addListener((obs, old, selected) -> {
                if (selected != null) {
                    name.setText(selected.name());
                    type.setValue(selected.type());
                    active.setSelected(selected.active());
                }
            });
            content.getChildren().addAll(list, field("Category name", name), field("Ticket type", type), active, button("Save category", () -> {
                String value = name.getText();
                boolean enabled = active.isSelected();
                var selectedType = type.getValue();
                work(() -> { tickets.saveCategory(value, enabled, selectedType); return null; }, ignored -> categories());
            }));
        });
    }

    private void help() {
        Accordion articles = new Accordion(
                article("Report an issue", "Open Create Ticket. Include the device, what happened, and when the issue started."),
                article("Track a ticket", "Open the ticket queue and search by title or ID. View details to read activity and add comments."),
                article("Work an assigned ticket", "Technicians can start assigned tickets, add progress comments, and resolve tickets with a note."),
                article("Database setup", "Records are saved offline in your local application data folder. Close the app before backing up helpdesk.db."));
        page("Knowledge Base").getChildren().add(articles);
    }

    private static TitledPane article(String heading, String body) {
        return new TitledPane(heading, DashboardView.text(body, "article"));
    }

    private void settings() {
        CheckBox density = new CheckBox("Compact ticket rows");
        density.setSelected(compact);
        density.setOnAction(event -> compact = density.isSelected());
        VBox content = page("Settings");
        content.getChildren().addAll(density, button("Edit profile", this::profile));
        if (actor.role() == Role.ADMIN) {
            VBox recovery = DashboardView.panel("Database backup and recovery");
            recovery.getChildren().addAll(
                    DashboardView.text("Backups include accounts, credentials, tickets and history. Keep them private.", "muted"),
                    new FlowPane(8, 8, button("Back up database", this::backupDatabase),
                            button("Restore database", this::restoreDatabase)));
            content.getChildren().add(recovery);
        }
    }

    private FileChooser databaseChooser() {
        FileChooser chooser = new FileChooser();
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("SQLite database", "*.db"));
        return chooser;
    }

    private void backupDatabase() {
        FileChooser chooser = databaseChooser();
        chooser.setInitialFileName("helpdesk-" + java.time.LocalDate.now() + ".db");
        var file = chooser.showSaveDialog(root.getScene().getWindow());
        if (file == null) return;
        work(() -> {
            try {
                new DatabaseRecovery(auth).backup(file.toPath());
            } catch (IOException failure) {
                throw new IllegalArgumentException("Backup failed. Choose a new file in a writable folder and check free space.", failure);
            }
            return null;
        }, ignored -> feedback.setText("Verified backup saved to " + file.getAbsolutePath()));
    }

    private void restoreDatabase() {
        var file = databaseChooser().showOpenDialog(root.getScene().getWindow());
        if (file == null) return;
        ButtonType restore = new ButtonType("Restore database", ButtonBar.ButtonData.OK_DONE);
        Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION,
                "This replaces all accounts, credentials, tickets, categories and history. "
                        + "A safety backup will be saved first. Sign in again with the restored credentials.",
                ButtonType.CANCEL, restore);
        confirmation.setTitle("Confirm database restoration");
        confirmation.setHeaderText("Restore " + file.getName() + "?");
        style(confirmation);
        ((Button) confirmation.getDialogPane().lookupButton(restore)).setDefaultButton(false);
        ((Button) confirmation.getDialogPane().lookupButton(ButtonType.CANCEL)).setDefaultButton(true);
        if (confirmation.showAndWait().orElse(ButtonType.CANCEL) != restore) return;
        work(() -> {
            try {
                return new DatabaseRecovery(auth).restore(file.toPath());
            } catch (IOException failure) {
                throw new IllegalArgumentException("Restore failed. Check the backup file and available space for a safety copy.", failure);
            }
        }, safety -> {
            login(false);
            feedback.setText("Database restored. Sign in again. Safety backup: " + safety);
        });
    }

    private void queue() {
        queue("", false);
    }

    private void queue(String initialSearch, boolean own) {
        queue(initialSearch, own, null, null, false);
    }

    private void queue(String initialSearch, boolean own, Status initialStatus, Priority initialPriority, boolean overdueOnly) {
        work(tickets::list, rows -> {
            VBox content = page(own ? "My Tickets" : queueName);
            TextField search = new TextField();
            search.setPromptText("Search title, requester, category, or ticket ID");
            search.setId("ticket-search");
            search.setText(initialSearch);
            ComboBox<Status> status = choice(Status.values());
            status.setId("status-filter");
            status.setValue(initialStatus);
            status.setPromptText("All statuses");
            ComboBox<Priority> priority = choice(Priority.values());
            priority.setId("priority-filter");
            priority.setValue(initialPriority);
            priority.setPromptText("All priorities");
            CheckBox overdue = new CheckBox("Overdue only");
            overdue.setSelected(overdueOnly);
            FilteredList<SupportTicket> filtered = new FilteredList<>(FXCollections.observableArrayList(rows.stream()
                    .filter(ticket -> !own || ticket.requesterId() == actor.id()).toList()));
            Runnable filter = () -> filtered.setPredicate(ticket -> (status.getValue() == null || ticket.status() == status.getValue())
                    && (!overdue.isSelected() || SlaPolicy.isOverdue(ticket, java.time.Instant.now()))
                    && (priority.getValue() == null || ticket.priority() == priority.getValue())
                    && ("HD-" + ticket.id() + " " + ticket.title() + " " + ticket.category() + " " + ticket.requester()).toLowerCase(Locale.ROOT)
                            .contains(search.getText().strip().toLowerCase(Locale.ROOT)));
            search.textProperty().addListener((obs, before, after) -> filter.run());
            status.setOnAction(event -> filter.run());
            priority.setOnAction(event -> filter.run());
            overdue.setOnAction(event -> filter.run());
            filter.run();
            TableView<SupportTicket> table = ticketTable();
            SortedList<SupportTicket> sorted = new SortedList<>(filtered);
            sorted.comparatorProperty().bind(table.comparatorProperty());
            table.setItems(sorted);
            table.setPrefHeight(460);
            Button open = primary("Open selected");
            open.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
            open.setOnAction(event -> detail(table.getSelectionModel().getSelectedItem()));
            FlowPane toolbar = new FlowPane(8, 8, search, status, priority, button("Clear filters", () -> {
                search.clear();
                status.setValue(null);
                priority.setValue(null);
                overdue.setSelected(false);
            }), button("Refresh", () ->
                    queue(search.getText(), own, status.getValue(), priority.getValue(), overdue.isSelected())));
            if (actor.role() != Role.USER) toolbar.getChildren().add(3, overdue);
            if (actor.role() == Role.ADMIN) {
                Button export = button("Export filtered CSV", () -> {
                    List<Long> ids = table.getItems().stream().map(SupportTicket::id).toList();
                    export("filtered-tickets.csv", () -> tickets.exportFilteredCsv(ids));
                });
                export.disableProperty().bind(javafx.beans.binding.Bindings.isEmpty(sorted));
                toolbar.getChildren().add(export);
            }
            content.getChildren().addAll(toolbar, table, open);
        });
    }

    private TableView<SupportTicket> ticketTable() {
        TableView<SupportTicket> table = new TableView<>();
        table.setPlaceholder(new Label("No matching tickets."));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setMinWidth(0);

        TableColumn<SupportTicket, Number> id = new TableColumn<>("Ticket ID");
        id.setCellValueFactory(cell -> new javafx.beans.property.ReadOnlyLongWrapper(cell.getValue().id()));
        id.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Number value, boolean empty) {
                super.updateItem(value, empty);
                SupportTicket row = getTableRow() == null ? null : getTableRow().getItem();
                boolean overdue = !empty && row != null && SlaPolicy.isOverdue(row, java.time.Instant.now());
                setText(empty || value == null ? null : (overdue ? "⚠ " : "") + "HD-" + value);
                setTooltip(overdue ? new Tooltip("Overdue · resolution target exceeded") : null);
                setStyle(overdue ? "-fx-text-fill: #ff9b86;" : "");
            }
        });
        TableColumn<SupportTicket, Priority> urgency = new TableColumn<>("Priority");
        urgency.setCellValueFactory(cell -> new javafx.beans.property.ReadOnlyObjectWrapper<>(cell.getValue().priority()));
        TableColumn<SupportTicket, java.time.Instant> created = new TableColumn<>("Created");
        created.setCellValueFactory(cell -> new javafx.beans.property.ReadOnlyObjectWrapper<>(cell.getValue().created()));
        created.setCellFactory(column -> new TableCell<>() {
            @Override protected void updateItem(java.time.Instant value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty || value == null ? null : DATE.format(value));
            }
        });
        urgency.setCellFactory(col -> badge("priority"));
        TableColumn<SupportTicket, Status> state = new TableColumn<>("Status");
        state.setCellValueFactory(cell -> new javafx.beans.property.ReadOnlyObjectWrapper<>(cell.getValue().status()));
        state.setCellFactory(col -> badge("status"));
        TableColumn<SupportTicket, Void> actions = new TableColumn<>("Actions");
        actions.setSortable(false);
        actions.setCellFactory(col -> new TableCell<>() {
            private final Button open = button("View", () -> {
                SupportTicket ticket = getTableRow().getItem();
                if (ticket != null) detail(ticket);
            });
            @Override protected void updateItem(Void value, boolean empty) {
                super.updateItem(value, empty);
                setGraphic(empty ? null : open);
            }
        });
        table.getColumns().setAll(List.of(id, column("Title", SupportTicket::title),
                column("Requester", SupportTicket::requester), column("Category", SupportTicket::category),
                urgency, state, created, actions));
        double[] minimumWidths = {70, 138, 95, 85, 78, 95, 125, 65};
        for (int i = 0; i < minimumWidths.length; i++) {
            table.getColumns().get(i).setMinWidth(minimumWidths[i]);
        }
        table.widthProperty().addListener((obs, old, width) -> {
            double required = table.getVisibleLeafColumns().stream().mapToDouble(TableColumn::getMinWidth).sum();
            table.setColumnResizePolicy(width.doubleValue() < required + 16
                    ? TableView.UNCONSTRAINED_RESIZE_POLICY : TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        });
        if (compact) table.setFixedCellSize(30);
        return table;
    }

    private static <T extends Enum<T>> TableCell<SupportTicket, T> badge(String prefix) {
        return new TableCell<>() {
            @Override protected void updateItem(T value, boolean empty) {
                super.updateItem(value, empty);
                if (empty || value == null) {
                    setGraphic(null);
                    return;
                }
                Label badge = label(value.toString(), "badge");
                badge.getStyleClass().add(prefix + "-" + value.name().toLowerCase(Locale.ROOT));
                setGraphic(badge);
            }
        };
    }

    private void editor(SupportTicket ticket) {
        work(tickets::categoryChoices, choices -> showEditor(ticket, choices));
    }

    private void showEditor(SupportTicket ticket, List<String> choices) {
        VBox content = page(ticket == null ? "New ticket" : "Edit ticket #" + ticket.id());
        TextField title = new TextField(ticket == null ? "" : ticket.title());
        TextArea description = new TextArea(ticket == null ? "" : ticket.description());
        description.setWrapText(true);
        description.setPrefRowCount(5);
        ComboBox<String> category = new ComboBox<>(FXCollections.observableArrayList(choices));
        category.setEditable(false);
        category.setValue(ticket == null ? null : ticket.category());
        ComboBox<Priority> priority = choice(Priority.values());
        priority.setValue(ticket == null ? Priority.MEDIUM : ticket.priority());
        title.setId("ticket-title");
        description.setId("ticket-description");
        category.setId("ticket-category");
        Button save = primary("Save ticket");
        save.setOnAction(event -> {
            String subject = title.getText(), body = description.getText(), group = category.getValue();
            Priority urgency = priority.getValue();
            work(() -> {
                if (ticket == null) return tickets.create(subject, body, group, urgency);
                tickets.edit(ticket, subject, body, group, urgency);
                return ticket.id();
            }, id -> {
                refreshDetail(id, "Ticket saved.");
            });
        });
        VBox form = panel();
        form.getStyleClass().add("form-card");
        form.getChildren().addAll(field("Title", title), field("Description", description),
                field("Category", category), field("Priority", priority), save);
        content.getChildren().add(form);
    }

    private static String slaSummary(SupportTicket ticket) {
        var now = java.time.Instant.now();
        var deadline = SlaPolicy.deadline(ticket);
        var band = SlaPolicy.classify(ticket, now);
        String target = "SLA deadline " + DATE.format(deadline);
        if (ticket.resolved() != null)
            return target + (band == SlaPolicy.Band.BREACHED ? " · Resolved late" : " · Resolved on time");
        long minutes = java.time.Duration.between(now, deadline).abs().toMinutes();
        String duration = minutes / 60 + "h " + minutes % 60 + "m";
        return target + (band == SlaPolicy.Band.BREACHED ? " · Overdue by " + duration
                : " · " + duration + " remaining" + (band == SlaPolicy.Band.AT_RISK ? " · At risk" : ""));
    }

    private void detail(SupportTicket ticket) {
        detail(ticket, "");
    }

    private void detail(SupportTicket ticket, String confirmation) {
        work(() -> tickets.history(ticket.id()), history -> {
            VBox content = page("#" + ticket.id() + " · " + ticket.title());
            Label heading = (Label) content.getChildren().get(0);
            heading.setWrapText(true);
            heading.setMinHeight(Region.USE_PREF_SIZE);
            feedback.setText(confirmation);
            Label summary = DashboardView.text(ticket.description(), "ticket-description");
            Label status = label(ticket.status().toString(), "badge");
            status.getStyleClass().add("status-" + ticket.status().name().toLowerCase(Locale.ROOT));
            Label urgency = label(ticket.priority().toString(), "badge");
            urgency.getStyleClass().add("priority-" + ticket.priority().name().toLowerCase(Locale.ROOT));
            FlowPane metadata = new FlowPane(9, 6, status, urgency, DashboardView.text(ticket.category(), "muted"));
            VBox overview = DashboardView.panel("Ticket details");
            overview.getChildren().addAll(metadata,
                    DashboardView.text("Requester: " + ticket.requester(), "ticket-description"),
                    DashboardView.text(slaSummary(ticket), "muted"),
                    DashboardView.text("Technician: " + Objects.toString(ticket.technician(), "Unassigned"), "ticket-description"),
                    DashboardView.text("Created " + DATE.format(ticket.created()) + " · Updated " + DATE.format(ticket.updated()), "muted"),
                    summary);
            FlowPane actions = new FlowPane(8, 8);
            content.getChildren().addAll(button("Back to tickets", this::queue), overview, actions);
            if (TicketService.canEdit(actor, ticket)) actions.getChildren().add(button("Edit details", () -> editor(ticket)));
            Ticket domain = Ticket.from(ticket);
            User user = User.from(actor);
            if (domain.canAssign(user)) {
                actions.getChildren().addAll(button("Assign technician", () -> assign(ticket)),
                        button(ticket.assigneeId() == null ? "Assign least busy technician" : "Reassign to least busy alternative", () -> work(() -> {
                            tickets.autoAssign(ticket);
                            return null;
                        }, ignored -> refreshDetail(ticket.id(), "Technician assigned."))));
            }
            for (Status target : Status.values()) {
                if (domain.permits(user, target)) {
                    String action = target == Status.OPEN ? "Reopen" : target == Status.CLOSED ? "Close ticket" : "Move to " + target;
                    actions.getChildren().add(button(action, () -> transition(ticket, target)));
                }
            }
            VBox timeline = DashboardView.panel("Activity");
            content.getChildren().add(timeline);
            history.forEach(entry -> {
                Label line = new Label(entry);
                line.setWrapText(true);
                line.getStyleClass().add("history-entry");
                timeline.getChildren().add(line);
            });
            if (ticket.status() != Status.CLOSED) {
                TextArea comment = new TextArea();
                comment.setPrefRowCount(2);
                comment.setWrapText(true);
                timeline.getChildren().addAll(field("Comment", comment), button("Add comment", () -> {
                    String value = comment.getText();
                    work(() -> { tickets.comment(ticket, value); return null; },
                            ignored -> refreshDetail(ticket.id(), "Comment added."));
                }));
            }
        });
    }

    private void refreshDetail(long id, String confirmation) {
        work(tickets::list, rows -> rows.stream().filter(ticket -> ticket.id() == id)
                .findFirst().ifPresentOrElse(ticket -> detail(ticket, confirmation), this::queue));
    }

    private void transition(SupportTicket ticket, Status target) {
        Optional<String> note = target == Status.RESOLVED
                ? input("Resolve ticket", "Resolution note")
                : target == Status.OPEN ? input("Reopen ticket", "Reason for reopening") : Optional.of("");
        note.ifPresent(value -> work(() -> { tickets.transition(ticket, target, value); return null; },
                ignored -> refreshDetail(ticket.id(), "Ticket status updated.")));
    }

    private void assign(SupportTicket ticket) {
        work(auth::accounts, accounts -> {
            var technicians = accounts.stream().filter(account -> account.active() && account.role() == Role.TECHNICIAN && !Objects.equals(ticket.assigneeId(), account.id())).toList();
            if (technicians.isEmpty()) {
                feedback.setText("No eligible technicians are available.");
                return;
            }
            var choices = new LinkedHashMap<String, Account>();
            technicians.forEach(account -> choices.put(account.fullName() + " (" + account.username() + ")", account));
            ChoiceDialog<String> dialog = new ChoiceDialog<>(choices.keySet().iterator().next(), choices.keySet());
            dialog.setTitle("Assign technician");
            dialog.setHeaderText("Choose an active technician");
            style(dialog);
            dialog.showAndWait().ifPresent(choice -> work(() -> {
                tickets.assign(ticket, choices.get(choice).id());
                return null;
            }, ignored -> refreshDetail(ticket.id(), "Technician assigned.")));
        });
    }

    private void accounts() {
        work(auth::accounts, accounts -> {
            VBox content = page("Accounts");
            ListView<Account> list = new ListView<>(FXCollections.observableArrayList(accounts));
            list.setCellFactory(view -> new ListCell<>() {
                @Override protected void updateItem(Account account, boolean empty) {
                    super.updateItem(account, empty);
                    setText(empty || account == null ? null : account.fullName() + " · " + account.username()
                            + " · " + account.role() + (account.active() ? " · Active" : " · Disabled"));
                }
            });
            ComboBox<Role> role = choice(new Role[]{Role.USER, Role.TECHNICIAN});
            CheckBox active = new CheckBox("Active");
            Button save = primary("Save account access");
            save.setDisable(true);
            list.getSelectionModel().selectedItemProperty().addListener((obs, before, account) -> {
                save.setDisable(account == null || account.role() == Role.ADMIN);
                if (account != null) {
                    role.setValue(account.role() == Role.ADMIN ? null : account.role());
                    active.setSelected(account.active());
                }
            });
            save.setOnAction(event -> {
                Account account = list.getSelectionModel().getSelectedItem();
                Role selected = role.getValue();
                boolean enabled = active.isSelected();
                work(() -> { auth.setAccess(account.id(), selected, enabled); return null; }, ignored -> accounts());
            });
            content.getChildren().addAll(list, field("Role", role), active, save);
        });
    }

    private void profile() {
        work(auth::requireAccount, account -> {
            VBox content = page("Profile");
            TextField name = new TextField(account.fullName());
            TextField email = new TextField(account.email());
            Button save = primary("Save profile");
            save.setOnAction(event -> {
                String fullName = name.getText(), address = email.getText();
                work(() -> {
                    auth.updateProfile(fullName, address);
                    return auth.requireAccount();
                }, updated -> {
                    actor = updated;
                    shell();
                    feedback.setText("Profile saved.");
                });
            });
            content.getChildren().addAll(new Label(account.username()), field("Full name", name), field("Email", email), save);
        });
    }

    private static YearMonth createdMonth(SupportTicket ticket) {
        return YearMonth.from(ticket.created().atZone(ZoneId.systemDefault()));
    }

    private void export(YearMonth month) {
        export(month == null ? "ticket-report.csv" : "ticket-report-" + month + ".csv",
                () -> tickets.exportCsv(month));
    }

    private void export(String name, Callable<String> report) {
        FileChooser chooser = new FileChooser();
        chooser.setInitialFileName(name);
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV", "*.csv"));
        var file = chooser.showSaveDialog(root.getScene().getWindow());
        if (file == null) return;
        work(() -> {
            String csv = report.call();
            TicketService.writeCsv(file.toPath(), csv);
            return null;
        }, ignored -> feedback.setText("CSV saved to " + file.getAbsolutePath()));
    }
    private <T> void work(Callable<T> action, Consumer<T> success) {
        root.setDisable(true);
        feedback.setText("Working…");
        Task<T> task = new Task<>() {
            @Override protected T call() throws Exception { return action.call(); }
        };
        task.setOnSucceeded(event -> {
            root.setDisable(false);
            feedback.setText("");
            success.accept(task.getValue());
        });
        task.setOnFailed(event -> {
            root.setDisable(false);
            Throwable cause = task.getException();
            ticketingsystem.Launcher.startupFailed(cause);
            if (cause instanceof SecurityException && cause.getMessage().contains("Sign in")) login(false);
            if (cause instanceof IllegalArgumentException || cause instanceof SecurityException) feedback.setText(cause.getMessage());
            else if (cause instanceof IOException) {
                feedback.setText("Could not save the CSV. Choose a writable .csv file and close it in other applications.");
            } else if (cause instanceof SQLException sql) {
                DatabaseFailure failure = DatabaseFailure.from(sql);
                System.getLogger(getClass().getName()).log(System.Logger.Level.WARNING,
                        "Database operation failed: {0} (SQL state {1}, code {2})",
                        failure, sql.getSQLState(), sql.getErrorCode());
                feedback.setText(failure.message());
            } else {
                System.getLogger(getClass().getName()).log(System.Logger.Level.WARNING, "Operation failed: {0}", cause.getClass().getSimpleName());
                feedback.setText("The operation could not be completed.");
            }
        });
        WORKER.execute(task);
    }

    private VBox page(String title) {
        String route = title == null ? "Dashboard" : title.equals("New ticket") ? "Create Ticket"
                : title.equals("Accounts") ? "Users & Roles" : title;
        Button selected = routes.get(route);
        if (activeRoute != null) activeRoute.getStyleClass().remove("active");
        activeRoute = selected;
        if (selected != null) selected.getStyleClass().add("active");
        VBox content = new VBox(14);
        if (title != null) content.getChildren().add(label(title, "heading"));
        content.getStyleClass().add("page");
        content.setMinWidth(0);
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        root.setCenter(scroll);
        return content;
    }

    private static VBox panel() {
        VBox box = new VBox(14);
        box.getStyleClass().add("panel");
        return box;
    }

    private static VBox metric(String title, long count) {
        VBox box = panel();
        box.getStyleClass().add("metric");
        box.getChildren().addAll(new Label(title), label(Long.toString(count), "number"));
        return box;
    }

    private static HBox authField(CoreVisuals.Icon icon, VBox field) {
        HBox row = new HBox(9, CoreVisuals.icon(icon), field);
        row.getStyleClass().add("auth-field-row");
        row.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        field.setMinWidth(0);
        HBox.setHgrow(field, javafx.scene.layout.Priority.ALWAYS);
        return row;
    }

    private static VBox field(String title, Control control) {
        Label label = new Label(title);
        label.setLabelFor(control);
        control.setMaxWidth(Double.MAX_VALUE);
        VBox box = new VBox(5, label, control);
        box.setMaxWidth(620);
        return box;
    }

    private static Label label(String text, String style) {
        Label label = new Label(text);
        label.getStyleClass().add(style);
        return label;
    }

    private static Button button(String title, Runnable action) {
        Button button = new Button(title);
        button.setOnAction(event -> action.run());
        return button;
    }

    private static Button primary(String title) {
        Button button = new Button(title);
        button.getStyleClass().add("primary");
        return button;
    }

    private static <T> ComboBox<T> choice(T[] values) {
        return new ComboBox<>(FXCollections.observableArrayList(values));
    }

    private static TableColumn<SupportTicket, String> column(String title, Function<SupportTicket, String> value) {
        TableColumn<SupportTicket, String> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(value.apply(cell.getValue())));
        return column;
    }

    private Optional<String> input(String title, String prompt) {
        TextInputDialog dialog = new TextInputDialog();
        dialog.setTitle(title);
        dialog.setHeaderText(prompt);
        style(dialog);
        return dialog.showAndWait();
    }

    private static final class PasswordEntry {
        private final PasswordField masked = new PasswordField();
        private final TextField visible = new TextField();
        private final CheckBox show = new CheckBox("Show password");

        private PasswordEntry() {
            visible.textProperty().bindBidirectional(masked.textProperty());
            visible.visibleProperty().bind(show.selectedProperty());
            visible.managedProperty().bind(show.selectedProperty());
            masked.visibleProperty().bind(show.selectedProperty().not());
            masked.managedProperty().bind(show.selectedProperty().not());
        }

        private VBox field(String title) {
            Label label = new Label(title);
            label.setLabelFor(masked);
            masked.setAccessibleText(title);
            visible.setAccessibleText(title);
            return new VBox(5, label, new StackPane(masked, visible), show);
        }

        private String value() { return masked.getText(); }
        private void clear() { masked.clear(); }
    }

    private void style(Dialog<?> dialog) {
        dialog.initOwner(root.getScene().getWindow());
        dialog.getDialogPane().getStylesheets().addAll(root.getScene().getStylesheets());
    }
}
