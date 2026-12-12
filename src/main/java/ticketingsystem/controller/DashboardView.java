package ticketingsystem.controller;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Consumer;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.shape.Polygon;
import ticketingsystem.model.*;
import ticketingsystem.model.SupportTicket.Priority;
import ticketingsystem.model.SupportTicket.Status;
import ticketingsystem.service.SlaPolicy;
import ticketingsystem.service.TicketService;

final class DashboardView {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MMM, HH:mm").withZone(ZoneId.systemDefault());

    private DashboardView() {}

    static void render(VBox page, Account actor, TicketService.Dashboard dashboard, Node table,
                       Runnable viewAll, Consumer<Long> open, boolean analytics) {
        List<SupportTicket> rows = dashboard.rows();
        if (!analytics) {
            VBox banner = new VBox(7, text("Welcome back, " + actor.fullName(), "hero-title"),
                    text(role(actor.role()) + "  /  IT Help Desk Ticketing System", "muted"));
            banner.getStyleClass().add("hero");
            page.getChildren().add(banner);
        }
        FlowPane metrics = new FlowPane(10, 10);
        metrics.getStyleClass().add("metrics");
        var summary = dashboard.summary();
        metrics.getChildren().add(kpi("◇", "Total Tickets", summary.total(), "gold"));
        metrics.getChildren().add(kpi("▣", "Open", summary.byStatus().getOrDefault(Status.OPEN, 0L), "blue"));
        metrics.getChildren().add(kpi("◇", "Assigned", summary.byStatus().getOrDefault(Status.ASSIGNED, 0L), "blue"));
        metrics.getChildren().add(kpi("↻", "In Progress", summary.byStatus().getOrDefault(Status.IN_PROGRESS, 0L), "gold"));
        metrics.getChildren().add(kpi("✓", "Resolved", summary.byStatus().getOrDefault(Status.RESOLVED, 0L), "green"));
        metrics.getChildren().add(kpi("□", "Closed", summary.byStatus().getOrDefault(Status.CLOSED, 0L), "silver"));
        page.getChildren().addAll(metrics, row(page, 850, trends(rows), priorities(rows), sla(rows)));
        metrics.widthProperty().addListener((obs, oldWidth, width) -> {
            int columns = width.doubleValue() >= 1010 ? 6 : width.doubleValue() >= 540 ? 3 : Math.max(1, (width.intValue() + 10) / 180);
            double cardWidth = Math.floor((width.doubleValue() - (columns - 1) * 10) / columns);
            for (Node card : metrics.getChildren()) ((Region) card).setPrefWidth(Math.max(150, cardWidth));
        });
        if (analytics) {
            VBox workload = panel("Resolution and workload");
            workload.getChildren().add(new Label(summary.meanResolutionHours() == null
                    ? "No tickets with a recorded resolution."
                    : String.format(Locale.ROOT, "Mean resolution time · %.1f hours", summary.meanResolutionHours())));
            summary.workload().forEach((name, count) -> workload.getChildren().add(new Label(name + " · " + count + " active")));
            if (summary.workload().isEmpty()) workload.getChildren().add(new Label("No active technicians."));
            VBox categories = panel("Tickets by category");
            summary.categories().forEach((name, count) -> categories.getChildren().add(new Label(name + " · " + count)));
            if (summary.categories().isEmpty()) categories.getChildren().add(new Label("No tickets yet."));
            page.getChildren().add(row(page, 720, workload, categories));
        } else {
            VBox recent = panel("Recent Tickets");
            Button all = new Button("View All →");
            all.setOnAction(event -> viewAll.run());
            recent.getChildren().addAll(table, all);
            VBox feed = panel("Recent Activities");
            addActivities(feed, dashboard.activity().stream().limit(5).toList(), open);
            page.getChildren().add(row(page, 720, recent, feed));
        }
    }

    private static FlowPane row(VBox page, double breakpoint, Region... panels) {
        FlowPane flow = new FlowPane(12, 12);
        flow.getChildren().addAll(panels);
        double[] weights = panels.length == 3 ? new double[]{.44, .29, .27} : new double[]{.73, .27};
        Runnable resize = () -> {
            double width = Math.max(260, page.getWidth() - page.getInsets().getLeft() - page.getInsets().getRight() - 3);
            double available = width - (panels.length - 1) * 12;
            for (int index = 0; index < panels.length; index++)
                panels[index].setPrefWidth(width >= breakpoint ? Math.floor(available * weights[index]) : width);
        };
        page.widthProperty().addListener((obs, oldValue, value) -> resize.run());
        resize.run();
        return flow;
    }

    private static VBox trends(List<SupportTicket> rows) {
        VBox panel = panel("Ticket Trends");
        ComboBox<Integer> period = new ComboBox<>(FXCollections.observableArrayList(7, 14, 30));
        period.setValue(30);
        period.setAccessibleText("Trend period in days");
        CategoryAxis dates = new CategoryAxis();
        NumberAxis values = new NumberAxis();
        AreaChart<String, Number> chart = new AreaChart<>(dates, values);
        chart.setAnimated(false);
        chart.setLegendVisible(false);
        chart.setCreateSymbols(false);
        chart.setPrefHeight(175);
        chart.setMinHeight(175);
        Runnable refresh = () -> {
            int days = period.getValue();
            LocalDate today = LocalDate.now();
            Map<LocalDate, Long> byDay = new HashMap<>();
            rows.forEach(ticket -> byDay.merge(ticket.created().atZone(ZoneId.systemDefault()).toLocalDate(), 1L, Long::sum));
            var series = new XYChart.Series<String, Number>();
            DateTimeFormatter dayLabel = DateTimeFormatter.ofPattern("d MMM");
            for (int offset = days - 1; offset >= 0; offset -= days == 30 ? 3 : 1) {
                LocalDate day = today.minusDays(offset);
                int interval = days == 30 ? Math.min(3, offset + 1) : 1;
                long count = 0;
                for (int index = 0; index < interval; index++) count += byDay.getOrDefault(day.plusDays(index), 0L);
                series.getData().add(new XYChart.Data<>(day.format(dayLabel), count));
            }
            chart.getData().setAll(List.of(series));
        };
        period.setOnAction(event -> refresh.run());
        refresh.run();
        panel.getChildren().addAll(new HBox(8, text("Days", "muted"), period), chart);
        return panel;
    }

    private static VBox priorities(List<SupportTicket> rows) {
        VBox panel = panel("Tickets by Priority");
        if (rows.isEmpty()) {
            panel.getChildren().add(text("No tickets in this view.", "muted"));
            return panel;
        }
        var byPriority = new EnumMap<Priority, Long>(Priority.class);
        rows.forEach(ticket -> byPriority.merge(ticket.priority(), 1L, Long::sum));
        var slices = FXCollections.<PieChart.Data>observableArrayList();
        for (Priority priority : List.of(Priority.CRITICAL, Priority.HIGH, Priority.MEDIUM, Priority.LOW)) {
            long count = byPriority.getOrDefault(priority, 0L);
            slices.add(new PieChart.Data(priority.name(), count));
        }
        PieChart pie = new PieChart(slices);
        pie.setLegendVisible(false);
        pie.setLabelsVisible(false);
        pie.setAnimated(false);
        pie.setPrefSize(154, 154);
        pie.setMaxSize(154, 154);
        VBox center = new VBox(text(Integer.toString(rows.size()), "number"), text("Tickets", "muted"));
        center.setAlignment(Pos.CENTER);
        center.getStyleClass().add("donut-center");
        center.setMaxSize(78, 78);
        StackPane donut = new StackPane(pie, center);
        panel.getChildren().add(donut);
        for (PieChart.Data slice : slices) {
            Label mark = text("●", "priority-" + slice.getName().toLowerCase(Locale.ROOT));
            panel.getChildren().add(new HBox(7, mark, new Label(slice.getName() + "  ·  " + (long) slice.getPieValue())));
        }
        return panel;
    }

    private static VBox sla(List<SupportTicket> rows) {
        VBox panel = panel("SLA Status");
        panel.getChildren().add(text("Critical 4h · High 24h · Medium 48h · Low 72h", "muted"));
        if (rows.isEmpty()) {
            panel.getChildren().add(text("No tickets to measure.", "muted"));
            return panel;
        }
        Instant now = Instant.now();
        var totals = new EnumMap<SlaPolicy.Band, Long>(SlaPolicy.Band.class);
        rows.forEach(ticket -> totals.merge(SlaPolicy.classify(ticket, now), 1L, Long::sum));
        String[] labels = {"Within SLA", "At risk", "Breached"};
        for (SlaPolicy.Band band : SlaPolicy.Band.values()) {
            double fraction = totals.getOrDefault(band, 0L) / (double) rows.size();
            ProgressBar bar = new ProgressBar(fraction);
            bar.getStyleClass().add("sla-" + band.name().toLowerCase(Locale.ROOT));
            bar.setMaxWidth(Double.MAX_VALUE);
            panel.getChildren().addAll(new Label(labels[band.ordinal()] + "  ·  " + Math.round(fraction * 100) + "%"), bar);
        }
        return panel;
    }

    static void addActivities(VBox pane, List<TicketActivity> activity, Consumer<Long> open) {
        if (activity.isEmpty()) pane.getChildren().add(text("No ticket activity yet.", "muted"));
        for (TicketActivity event : activity) {
            Button item = new Button(event.kind() + "  ·  HD-" + event.ticketId() + "\n" + event.title());
            item.setWrapText(true);
            item.setMaxWidth(Double.MAX_VALUE);
            item.getStyleClass().add("activity-item");
            item.setOnAction(action -> open.accept(event.ticketId()));
            pane.getChildren().addAll(item, text(event.actor() + "  ·  " + DATE.format(event.created()), "muted"));
        }
    }

    private static HBox kpi(String symbol, String title, long count, String accent) {
        VBox values = new VBox(3, new Label(title), text(Long.toString(count), "number"));
        HBox box = new HBox(10, text(symbol, "kpi-symbol"), values);
        box.setAlignment(Pos.CENTER_LEFT);
        box.getStyleClass().addAll("kpi", accent);
        box.setPrefWidth(171);
        return box;
    }

    static VBox panel(String title) {
        VBox panel = new VBox(10, text(title, "subheading"));
        panel.getStyleClass().add("dashboard-panel");
        panel.setMinWidth(0);
        return panel;
    }

    static Polygon diamond() {
        Polygon shape = new Polygon(0, 15, 15, 0, 30, 15, 15, 35);
        shape.getStyleClass().add("diamond");
        return shape;
    }

    static Label text(String value, String style) {
        Label label = new Label(value);
        label.setWrapText(true);
        label.getStyleClass().add(style);
        return label;
    }

    static String role(Role role) {
        return switch (role) {
            case ADMIN -> "Administrator";
            case TECHNICIAN -> "Technician";
            case USER -> "Requester";
        };
    }
}
