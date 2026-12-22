package ticketingsystem.controller;

import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;

/** Small, non-interactive JavaFX vector graphics shared by the core views. */
final class CoreVisuals {
    enum Icon {
        USER, PROFILE, MAIL, LOCK, TICKET, REQUEST, ASSIGN, TRACK, RESOLVE, ARCHIVE
    }

    private CoreVisuals() {}

    static Group mark() {
        Polygon top = facet("#47e0fc", "#227bdb", 17, 0, 34, 9, 25, 14, 17, 10, 9, 14, 0, 9);
        Polygon left = facet("#9974ee", "#2761c4", 0, 11, 9, 16, 9, 26, 24, 35, 17, 40, 0, 30);
        Polygon right = facet("#31d6ef", "#1654b1", 34, 11, 34, 30, 26, 35, 26, 22, 17, 17, 17, 12);
        Polygon inner = facet("#a1ebff", "#4b7fe0", 11, 17, 24, 24, 24, 32, 11, 24);
        Group group = new Group(top, left, right, inner);
        group.setMouseTransparent(true);
        return group;
    }

    private static Polygon facet(String light, String dark, double... points) {
        Polygon shape = new Polygon(points);
        shape.setFill(new LinearGradient(0, 0, 1, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web(light)), new Stop(1, Color.web(dark))));
        return shape;
    }

    static StackPane icon(Icon type) {
        SVGPath glyph = new SVGPath();
        glyph.setContent(switch (type) {
            case USER -> "M 12 3 A 4 4 0 1 1 12 11 A 4 4 0 1 1 12 3 M 4 21 V 19 C 4 15 8 13 12 13 S 20 15 20 19 V 21 Z";
            case PROFILE -> "M 3 5 H 21 V 19 H 3 Z M 7 9 A 2 2 0 1 1 7 13 A 2 2 0 1 1 7 9 M 5 16 H 10 M 13 9 H 18 M 13 13 H 18";
            case MAIL -> "M 3 5 H 21 V 19 H 3 Z M 3 6 L 12 13 L 21 6 M 3 19 L 9 12 M 21 19 L 15 12";
            case LOCK -> "M 6 10 V 7 A 6 6 0 0 1 18 7 V 10 M 4 10 H 20 V 22 H 4 Z M 12 14 V 18";
            case TICKET -> "M 3 5 H 21 V 9 A 3 3 0 0 0 21 15 V 19 H 3 V 15 A 3 3 0 0 0 3 9 Z M 9 9 H 15 M 9 15 H 15";
            case REQUEST -> "M 3 13 V 10 A 9 9 0 0 1 21 10 V 13 M 3 13 H 7 V 20 H 3 Z M 17 13 H 21 V 20 H 17 Z M 21 20 L 15 22";
            case ASSIGN -> "M 12 2 L 22 7 L 12 12 L 2 7 Z M 2 11 L 12 16 L 22 11 M 2 15 L 12 20 L 22 15";
            case TRACK -> "M 3 4 H 21 V 17 H 3 Z M 8 21 H 16 M 12 17 V 21 M 5 11 H 8 L 10 7 L 13 14 L 15 9 H 19";
            case RESOLVE -> "M 12 2 L 21 5 V 11 C 21 17 16 21 12 23 C 8 21 3 17 3 11 V 5 Z M 7 12 L 10 15 L 17 8";
            case ARCHIVE -> "M 3 4 H 21 V 8 H 3 Z M 5 8 V 21 H 19 V 8 M 9 12 H 15";
        });
        glyph.setFill(Color.TRANSPARENT);
        glyph.setStroke(Color.web("#82e4fc"));
        glyph.setStrokeWidth(1.65);
        glyph.setStrokeLineCap(StrokeLineCap.ROUND);
        glyph.setStrokeLineJoin(StrokeLineJoin.ROUND);
        glyph.getStyleClass().add("core-glyph");
        StackPane box = new StackPane(glyph);
        box.getStyleClass().add("core-icon");
        box.setMinSize(28, 28);
        box.setPrefSize(28, 28);
        box.setMaxSize(28, 28);
        box.setMouseTransparent(true);
        return box;
    }

    static HBox workflow() {
        HBox strip = new HBox(8,
                step(Icon.REQUEST, "Request", "request"),
                step(Icon.ASSIGN, "Assign", "assign"),
                step(Icon.TRACK, "Track", "track"),
                step(Icon.RESOLVE, "Resolve", "resolve"));
        strip.setAlignment(Pos.CENTER_LEFT);
        strip.getStyleClass().add("core-workflow");
        strip.setMouseTransparent(true);
        return strip;
    }

    private static VBox step(Icon icon, String name, String style) {
        Label label = new Label(name);
        label.getStyleClass().add("core-step-label");
        VBox step = new VBox(5, icon(icon), label);
        step.setAlignment(Pos.CENTER);
        step.setMinWidth(0);
        step.setPrefWidth(105);
        step.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(step, javafx.scene.layout.Priority.ALWAYS);
        step.getStyleClass().addAll("core-step", style);
        return step;
    }
}
