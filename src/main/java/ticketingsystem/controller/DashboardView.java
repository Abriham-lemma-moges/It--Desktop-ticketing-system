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
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.scene.paint.Color;
import ticketingsystem.model.*;
import ticketingsystem.model.SupportTicket.Status;
import ticketingsystem.service.SlaPolicy;
import ticketingsystem.service.TicketService;

final class DashboardView {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MMM, HH:mm").withZone(ZoneId.systemDefault());

    private DashboardView() {}

    static void render(VBox page, Account actor, TicketService.Dashboard dashboard, Node table,
                       Runnable viewAll, Runnable createTicket, Consumer<Long> open, boolean analytics) {
        List<SupportTicket> rows = dashboard.rows();
        VBox core = new VBox();
        core.getStyleClass().add("operations-core");
        if (!analytics) {
            String dashboardRole = actor.role() == Role.USER ? "User" : role(actor.role());
            Label heading = text(dashboardRole + " Dashboard", "hero-title");
            heading.getStyleClass().add("dashboard-heading");
            Label welcome = text("Welcome, " + actor.fullName(), "hero-description");
            welcome.setWrapText(false);
            welcome.setMinWidth(0);
            welcome.setTooltip(new Tooltip(welcome.getText()));
            VBox titles = new VBox(4, heading, welcome);
            Button view = new Button("View tickets");
            view.setOnAction(event -> viewAll.run());
            FlowPane quickActions = new FlowPane(10, 6);
            quickActions.setAlignment(Pos.CENTER_LEFT);
            quickActions.setMinWidth(0);
            if (actor.role() != Role.TECHNICIAN) {
                Button create = new Button("New ticket");
                create.getStyleClass().add("primary");
                create.setOnAction(event -> createTicket.run());
                quickActions.getChildren().add(create);
            }
            quickActions.getChildren().add(view);
            VBox.setMargin(quickActions, new javafx.geometry.Insets(3, 0, 0, 0));
            titles.getChildren().add(quickActions);
            titles.setAlignment(Pos.CENTER_LEFT);
            titles.setMinWidth(0);
            titles.setMaxWidth(360);
            titles.setPrefWidth(335);
            Region shade = new Region();
            shade.setMouseTransparent(true);
            shade.getStyleClass().add("core-hero-shade");
            StackPane banner = new StackPane(shade, titles);
            StackPane.setAlignment(titles, Pos.CENTER_LEFT);
            banner.getStyleClass().addAll("hero", "core-hero");
            banner.setMinWidth(0);
            var wide = banner.widthProperty().greaterThanOrEqualTo(650);
            titles.maxWidthProperty().bind(javafx.beans.binding.Bindings.when(wide)
                    .then(javafx.beans.binding.Bindings.max(440, banner.widthProperty().multiply(.44).subtract(20)))
                    .otherwise(banner.widthProperty().subtract(48)));
            wide.addListener((obs, wasWide, isWide) -> {
                if (isWide) shade.getStyleClass().remove("core-hero-shade-compact");
                else shade.getStyleClass().add("core-hero-shade-compact");
            });
            shade.getStyleClass().add("core-hero-shade-compact");
            Region routes = CoreVisuals.routes();
            routes.visibleProperty().bind(wide);
            routes.managedProperty().bind(wide);
            core.getChildren().addAll(banner, routes);
        }
        FlowPane metrics = new FlowPane(10, 10);
        metrics.getStyleClass().add("metrics");
        metrics.setMinWidth(0);
        var summary = dashboard.summary();
        metrics.getChildren().add(kpi(CoreVisuals.Icon.TICKET, "Total Tickets", summary.total(), "gold"));
        metrics.getChildren().add(kpi(CoreVisuals.Icon.REQUEST, "Open", summary.byStatus().getOrDefault(Status.OPEN, 0L), "blue"));
        metrics.getChildren().add(kpi(CoreVisuals.Icon.ASSIGN, "Assigned", summary.byStatus().getOrDefault(Status.ASSIGNED, 0L), "blue"));
        metrics.getChildren().add(kpi(CoreVisuals.Icon.TRACK, "In Progress", summary.byStatus().getOrDefault(Status.IN_PROGRESS, 0L), "violet"));
        metrics.getChildren().add(kpi(CoreVisuals.Icon.RESOLVE, "Resolved", summary.byStatus().getOrDefault(Status.RESOLVED, 0L), "green"));
        metrics.getChildren().add(kpi(CoreVisuals.Icon.ARCHIVE, "Closed", summary.byStatus().getOrDefault(Status.CLOSED, 0L), "silver"));
        core.getChildren().add(metrics);
        page.getChildren().addAll(core, row(page, 850, distribution(summary.categories(), rows), trends(rows), sla(rows)));
        metrics.widthProperty().addListener((obs, oldWidth, width) -> {
            int columns = width.doubleValue() >= 900 ? 6 : width.doubleValue() >= 450 ? 3 : 2;
            double cardWidth = Math.floor((width.doubleValue() - (columns - 1) * 10) / columns);
            for (Node card : metrics.getChildren()) ((Region) card).setPrefWidth(Math.max(120, cardWidth));
        });
        if (analytics) {
            VBox workload = panel("Resolution and workload");
            workload.getChildren().add(new Label(summary.meanResolutionHours() == null
                    ? "No tickets with a recorded resolution."
                    : String.format(Locale.ROOT, "Mean resolution time · %.1f hours", summary.meanResolutionHours())));
            summary.workload().forEach((name, count) -> workload.getChildren().add(new Label(name + " · " + count + " active")));
            if (summary.workload().isEmpty()) workload.getChildren().add(new Label("No active technicians."));
            VBox categories = panel("Tickets by priority");
            for (SupportTicket.Priority priority : SupportTicket.Priority.values()) {
                long count = rows.stream().filter(ticket -> ticket.priority() == priority).count();
                categories.getChildren().add(new Label(priority + " · " + count));
            }

            page.getChildren().add(row(page, 720, workload, categories));
        } else {
            VBox recent = panel("Recent Tickets");
            Button all = new Button("View All →");
            all.setOnAction(event -> viewAll.run());
            Label title = (Label) recent.getChildren().remove(0);
            HBox header = new HBox(10, title, all);
            header.setAlignment(Pos.CENTER_LEFT);
            HBox.setHgrow(title, javafx.scene.layout.Priority.ALWAYS);
            title.setMaxWidth(Double.MAX_VALUE);
            recent.getChildren().addAll(header, table);
            VBox feed = panel("Recent Activities");
            addActivities(feed, dashboard.activity().stream().limit(5).toList(), open);
            page.getChildren().add(row(page, 810, recent, feed));
        }
    }

    private static FlowPane row(VBox page, double breakpoint, Region... panels) {
        FlowPane flow = new FlowPane(12, 12);
        flow.setMinWidth(0);
        flow.getChildren().addAll(panels);
        double[] weights = panels.length == 3 ? new double[]{.29, .43, .28} : new double[]{.73, .27};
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

    private static void chartHeader(VBox panel, ComboBox<?> selector) {
        Label title = (Label) panel.getChildren().remove(0);
        title.setMaxWidth(Double.MAX_VALUE);
        if ("Ticket Distribution".equals(title.getText())) {
            title.textProperty().bind(javafx.beans.binding.Bindings.when(panel.widthProperty().lessThan(320))
                    .then("Distribution").otherwise("Ticket Distribution"));
        }
        HBox.setHgrow(title, javafx.scene.layout.Priority.ALWAYS);
        HBox header = new HBox(6, title, selector);
        header.setAlignment(Pos.CENTER_LEFT);
        panel.getChildren().add(header);
    }

    private static VBox trends(List<SupportTicket> rows) {
        VBox panel = panel("Ticket Trends");
        ComboBox<Integer> period = new ComboBox<>(FXCollections.observableArrayList(7, 14, 30));
        period.setId("trend-days");
        period.setConverter(new javafx.util.StringConverter<Integer>() {
            @Override public String toString(Integer value) { return value == null ? "" : value + " days"; }
            @Override public Integer fromString(String value) { return Integer.valueOf(value.replace(" days", "")); }
        });
        period.setPrefWidth(114);
        period.setMinWidth(Region.USE_PREF_SIZE);
        period.setValue(30);
        period.setAccessibleText("Trend period in days");
        CategoryAxis dates = new CategoryAxis();
        NumberAxis values = new NumberAxis();
        values.setMinorTickVisible(false);
        values.setTickLabelFormatter(new javafx.util.StringConverter<Number>() {
            @Override public String toString(Number value) { return value.doubleValue() % 1 == 0 ? value.toString().replace(".0", "") : ""; }
            @Override public Number fromString(String value) { return Double.valueOf(value); }
        });
        AreaChart<String, Number> chart = new AreaChart<>(dates, values);
        chart.setAnimated(false);
        chart.setLegendVisible(false);
        chart.setCreateSymbols(true);
        chart.setPrefHeight(170);
        chart.setMinHeight(170);
        Runnable refresh = () -> {
            int days = period.getValue();
            LocalDate today = LocalDate.now();
            Map<LocalDate, Long> byDay = new HashMap<>();
            rows.forEach(ticket -> byDay.merge(ticket.created().atZone(ZoneId.systemDefault()).toLocalDate(), 1L, Long::sum));
            var series = new XYChart.Series<String, Number>();
            DateTimeFormatter dayLabel = DateTimeFormatter.ofPattern("d MMM");
            for (int offset = days - 1; offset >= 0; offset -= days == 30 ? 5 : 1) {
                LocalDate day = today.minusDays(offset);
                int interval = days == 30 ? Math.min(5, offset + 1) : 1;
                long count = 0;
                for (int index = 0; index < interval; index++) count += byDay.getOrDefault(day.plusDays(index), 0L);
                series.getData().add(new XYChart.Data<>(day.plusDays(interval - 1).format(dayLabel), count));
            }
            chart.getData().setAll(List.of(series));
        };
        period.setOnAction(event -> refresh.run());
        refresh.run();
        chartHeader(panel, period);
        panel.getChildren().add(chart);
        return panel;
    }

    private static VBox distribution(Map<String, Long> totals, List<SupportTicket> rows) {
        VBox panel = panel("Ticket Distribution");
        if (totals.isEmpty()) {
            panel.getChildren().add(text("No tickets in this view.", "muted"));
            return panel;
        }
        ComboBox<String> grouping = new ComboBox<>(FXCollections.observableArrayList("Category", "Priority"));
        grouping.setId("distribution-group");
        grouping.setPrefWidth(126);
        grouping.setMinWidth(Region.USE_PREF_SIZE);
        grouping.setValue("Category");
        grouping.setAccessibleText("Group ticket distribution");
        var slices = FXCollections.<PieChart.Data>observableArrayList();
        PieChart pie = new PieChart(slices);
        pie.setLegendVisible(false);
        pie.setLabelsVisible(false);
        pie.setAnimated(false);
        pie.setPrefSize(112, 112);
        pie.setMaxSize(112, 112);
        VBox center = new VBox(text(Integer.toString(rows.size()), "number"), text("Tickets", "muted"));
        center.setAlignment(Pos.CENTER);
        center.getStyleClass().add("donut-center");
        center.setMaxSize(60, 60);
        center.setMouseTransparent(true);
        StackPane donut = new StackPane(pie, center);
        donut.setMinSize(122, 122);
        donut.setPrefSize(122, 122);
        donut.setMaxSize(122, 122);
        VBox legend = new VBox(7);
        String[] colors = {"#43c9ec", "#7e91f1", "#35b9a7", "#e7bd72", "#ab8fe1", "#8199b4", "#ed8f94", "#a5c979"};
        Runnable refresh = () -> {
            Map<String, Long> counts = new LinkedHashMap<>();
            if ("Priority".equals(grouping.getValue())) {
                for (SupportTicket.Priority priority : SupportTicket.Priority.values()) {
                    counts.put(priority.name(), rows.stream().filter(ticket -> ticket.priority() == priority).count());
                }
            } else {
                counts.putAll(new TreeMap<>(totals));
            }
            slices.clear();
            legend.getChildren().clear();
            counts.forEach((name, count) -> slices.add(new PieChart.Data(name, count)));
            for (int i = 0; i < slices.size(); i++) {
                PieChart.Data slice = slices.get(i);
                Label mark = new Label("●");
                mark.setStyle("-fx-text-fill: " + colors[i % colors.length]);
                Label name = text(slice.getName(), "muted");
                name.setMaxWidth(Double.MAX_VALUE);
                HBox.setHgrow(name, javafx.scene.layout.Priority.ALWAYS);
                legend.getChildren().add(new HBox(7, mark, name, new Label(Long.toString((long) slice.getPieValue()))));
            }
        };
        grouping.setOnAction(event -> refresh.run());
        refresh.run();
        FlowPane chartAndLegend = new FlowPane(10, 8, donut, legend);
        chartAndLegend.setAlignment(Pos.CENTER_LEFT);
        chartAndLegend.setMinWidth(0);
        legend.setMinWidth(100);
        legend.setPrefWidth(115);
        chartHeader(panel, grouping);
        panel.getChildren().add(chartAndLegend);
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
        long within = totals.getOrDefault(SlaPolicy.Band.WITHIN, 0L);
        double fraction = within / (double) rows.size();
        Circle track = new Circle(42, Color.TRANSPARENT);
        track.setStroke(Color.web("#294e69"));
        track.setStrokeWidth(9);
        Arc arc = new Arc(0, 0, 42, 42, 90, -360 * fraction);
        arc.setType(ArcType.OPEN);
        arc.setFill(Color.TRANSPARENT);
        arc.setStroke(Color.web("#58d6e9"));
        arc.setStrokeWidth(9);
        arc.setStrokeLineCap(javafx.scene.shape.StrokeLineCap.ROUND);
        arc.setManaged(false);
        StackPane ring = new StackPane(track, new VBox(1, text(Math.round(fraction * 100) + "%", "number"),
                text("Within SLA", "muted")));
        ((VBox) ring.getChildren().get(1)).setAlignment(Pos.CENTER);
        ring.getChildren().add(arc);
        arc.centerXProperty().bind(ring.widthProperty().divide(2));
        arc.centerYProperty().bind(ring.heightProperty().divide(2));
        ring.setMinSize(100, 100);
        ring.setMaxSize(100, 100);
        VBox legend = new VBox(9);
        String[] labels = {"Within SLA", "At risk", "Breached"};
        String[] colors = {"#85e4ce", "#f4ce84", "#ff9ba8"};
        for (SlaPolicy.Band band : SlaPolicy.Band.values()) {
            Label dot = new Label("●");
            dot.setStyle("-fx-text-fill: " + colors[band.ordinal()]);
            Label name = text(labels[band.ordinal()], "muted");
            HBox.setHgrow(name, javafx.scene.layout.Priority.ALWAYS);
            long count = totals.getOrDefault(band, 0L);
            Label value = new Label(Long.toString(count));
            value.setTooltip(new Tooltip(Math.round(count * 100.0 / rows.size()) + "%"));
            legend.getChildren().add(new HBox(6, dot, name, value));
        }
        FlowPane summary = new FlowPane(10, 8, ring, legend);
        summary.setAlignment(Pos.CENTER_LEFT);
        summary.setMinWidth(0);
        panel.getChildren().add(summary);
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
            VBox entry = new VBox(3, item, text(event.actor() + "  ·  " + DATE.format(event.created()), "muted"));
            entry.getStyleClass().add("activity-entry");
            pane.getChildren().add(entry);
        }
    }

    private static HBox kpi(CoreVisuals.Icon symbol, String title, long count, String accent) {
        Label caption = text(title, "metric-label");
        Label number = text(Long.toString(count), "number");
        caption.setWrapText(false);
        number.setWrapText(false);
        VBox values = new VBox(2, caption, number);
        values.setMinWidth(0);
        HBox.setHgrow(values, javafx.scene.layout.Priority.ALWAYS);
        StackPane icon = CoreVisuals.icon(symbol);
        icon.getStyleClass().add("metric-icon");
        HBox box = new HBox(10, icon, values);
        box.spacingProperty().bind(javafx.beans.binding.Bindings.when(box.widthProperty().lessThan(145))
                .then(4.0).otherwise(10.0));
        box.setAccessibleText(title + ": " + count);
        Tooltip.install(box, new Tooltip(box.getAccessibleText()));
        box.setAlignment(Pos.CENTER_LEFT);
        box.getStyleClass().addAll("kpi", accent);
        box.setPrefWidth(150);
        box.setMinWidth(0);
        return box;
    }

    static VBox panel(String title) {
        VBox panel = new VBox(10, text(title, "subheading"));
        panel.getStyleClass().add("dashboard-panel");
        panel.setMinWidth(0);
        return panel;
    }

    static javafx.scene.Group diamond() {
        return CoreVisuals.mark();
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
