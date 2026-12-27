package ticketingsystem.controller;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;

/** Decorative infrastructure diagram, drawn once per layout size. */
final class InfrastructureView extends Region {
    private final Canvas canvas = new Canvas();
    private static final Color CYAN = Color.web("#67dff5");
    private static final Color BLUE = Color.web("#4a92e1");
    private static final Color VIOLET = Color.web("#aaa1f4");
    private static final Color AMBER = Color.web("#e6bd78");

    InfrastructureView() {
        getChildren().add(canvas);
        setMinSize(0, 0);
        setPrefSize(430, 210);
        setMouseTransparent(true);
        setAccessibleText("Illustration of connected computers and server racks");
    }

    /** Detailed artwork for the hero and authentication screens. */
    static StackPane artwork() {
        ImageView illustration = new ImageView(Artwork.IMAGE);
        illustration.setPreserveRatio(true);
        illustration.setSmooth(true);
        illustration.setMouseTransparent(true);
        StackPane panel = new StackPane(illustration);
        panel.setMinSize(0, 0);
        panel.setPrefSize(500, 235);
        illustration.fitWidthProperty().bind(panel.widthProperty());
        illustration.fitHeightProperty().bind(panel.heightProperty());
        panel.setMouseTransparent(true);
        panel.setAccessibleText("Illustration of interconnected servers, laptops and workstations");
        return panel;
    }

    private static final class Artwork {
        private static final Image IMAGE = new Image(
                InfrastructureView.class.getResource("/ticketingsystem/art/nexus-infrastructure.png").toExternalForm(),
                1400, 0, true, true);
    }

    @Override protected void layoutChildren() {
        double width = getWidth(), height = getHeight();
        if (width <= 0 || height <= 0) return;
        if (canvas.getWidth() == width && canvas.getHeight() == height) return;
        canvas.setWidth(width);
        canvas.setHeight(height);
        GraphicsContext g = canvas.getGraphicsContext2D();
        g.clearRect(0, 0, width, height);
        double scale = Math.min(width / 560, height / 250);
        g.save();
        g.translate((width - 560 * scale) / 2, (height - 250 * scale) / 2);
        g.scale(scale, scale);
        draw(g);
        g.restore();
    }

    private static void draw(GraphicsContext g) {
        // Perspective grid and illuminated routing traces.
        g.setLineWidth(0.7);
        g.setStroke(Color.web("#46799a", .34));
        for (int i = -4; i <= 8; i++) {
            g.strokeLine(280 + i * 46, 85, 280 + i * 99, 250);
        }
        for (int y : new int[]{96, 111, 130, 155, 185, 223}) {
            g.strokeLine(12, y, 548, y);
        }
        for (int i = 0; i < 4; i++) {
            g.setStroke(Color.web("#4a91c4", .20));
            g.strokeOval(100 - i * 23, 80 - i * 12, 360 + i * 46, 142 + i * 24);
        }

        platform(g, 280, 162, 114, 47, AMBER);
        double[][] nodes = {{104, 176}, {444, 176}, {150, 105}, {411, 105}, {280, 225}};
        for (int i = 0; i < nodes.length; i++) {
            double x = nodes[i][0], y = nodes[i][1];
            Color color = i == 1 || i == 4 ? VIOLET : CYAN;
            g.setLineWidth(6);
            g.setStroke(Color.color(color.getRed(), color.getGreen(), color.getBlue(), .09));
            g.strokePolyline(new double[]{280, 280, x}, new double[]{162, y, y}, 3);
            g.setLineWidth(1.6);
            g.setStroke(color);
            g.strokePolyline(new double[]{280, 280, x}, new double[]{162, y, y}, 3);
            g.setFill(color);
            g.fillOval(x - 3, y - 3, 6, 6);
        }
        server(g, 232, 48, 50, 101, BLUE);
        server(g, 286, 33, 57, 123, AMBER);
        workstation(g, 150, 105, .72, BLUE);
        workstation(g, 411, 105, .72, CYAN);
        workstation(g, 104, 176, 1.0, CYAN);
        workstation(g, 444, 176, 1.0, VIOLET);
        workstation(g, 280, 225, .82, BLUE);
    }

    private static void platform(GraphicsContext g, double x, double y, double w, double h, Color accent) {
        g.setFill(Color.web("#102139"));
        g.fillOval(x - w / 2, y - h / 2 + 5, w, h);
        g.setFill(gradient("#3c688c", "#172d4b"));
        g.fillOval(x - w / 2, y - h / 2, w, h);
        g.setStroke(accent);
        g.setLineWidth(1.4);
        g.strokeOval(x - w / 2, y - h / 2, w, h);
        g.setStroke(Color.color(accent.getRed(), accent.getGreen(), accent.getBlue(), .28));
        g.strokeOval(x - w / 2 - 6, y - h / 2 - 4, w + 12, h + 8);
    }

    private static void server(GraphicsContext g, double x, double y, double w, double h, Color accent) {
        g.setFill(Color.web("#294b72"));
        g.fillPolygon(new double[]{x, x + 14, x + w + 14, x + w},
                new double[]{y, y - 10, y - 10, y}, 4);
        g.setFill(Color.web("#162b49"));
        g.fillPolygon(new double[]{x + w, x + w + 14, x + w + 14, x + w},
                new double[]{y, y - 10, y + h - 10, y + h}, 4);
        g.setFill(gradient("#375d85", "#152943"));
        g.fillRoundRect(x, y, w, h, 5, 5);
        g.setStroke(accent);
        g.setLineWidth(1.2);
        g.strokeRoundRect(x, y, w, h, 5, 5);
        for (double rack = y + 7; rack < y + h - 12; rack += 19) {
            g.setFill(Color.web("#101f36"));
            g.fillRoundRect(x + 5, rack, w - 10, 15, 3, 3);
            g.setStroke(Color.web("#41658a"));
            g.strokeRoundRect(x + 5, rack, w - 10, 15, 3, 3);
            g.setFill(CYAN);
            g.fillOval(x + 9, rack + 5, 4, 4);
            g.setFill(accent);
            g.fillOval(x + 16, rack + 5, 3, 3);
            g.setStroke(Color.web("#527b9e"));
            for (int vent = 0; vent < 3; vent++) {
                g.strokeLine(x + w - 19, rack + 4 + vent * 3, x + w - 9, rack + 4 + vent * 3);
            }
        }
    }

    private static void workstation(GraphicsContext g, double x, double y, double scale, Color accent) {
        g.save();
        g.translate(x, y);
        g.scale(scale, scale);
        platform(g, 0, 0, 100, 35, accent);
        g.setFill(Color.web("#42688c"));
        g.fillPolygon(new double[]{-30, 30, 42, -42}, new double[]{-12, -12, 1, 1}, 4);
        g.setFill(gradient("#4e789b", "#132b48"));
        g.fillRoundRect(-36, -62, 72, 49, 5, 5);
        g.setStroke(accent);
        g.setLineWidth(1.4);
        g.strokeRoundRect(-36, -62, 72, 49, 5, 5);
        g.setFill(gradient("#214666", "#10263f"));
        g.fillRoundRect(-31, -57, 62, 39, 3, 3);
        g.setStroke(accent);
        g.setLineWidth(1.2);
        g.strokePolyline(new double[]{-24, -13, -5, 7, 15, 25},
                new double[]{-28, -37, -32, -46, -37, -44}, 6);
        g.setFill(Color.web("#89d7f1", .7));
        g.fillRect(-24, -51, 17, 2);
        g.fillRect(-24, -47, 11, 2);
        g.fillRect(-3, -12, 6, 9);
        g.fillRoundRect(-15, -3, 30, 4, 3, 3);
        g.restore();
    }

    private static LinearGradient gradient(String top, String bottom) {
        return new LinearGradient(0, 0, 1, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web(top)), new Stop(1, Color.web(bottom)));
    }
}
