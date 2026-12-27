package ticketingsystem.controller;

import javafx.scene.Group;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.shape.Ellipse;
import javafx.scene.shape.Line;
import javafx.scene.shape.Rectangle;
import javafx.scene.transform.Scale;

/** A fixed set of vector shapes, scaled with the authentication viewport. */
final class AuthGeometry extends Region {
    private final Scale scale = new Scale();
    private final Group drawing = new Group();

    AuthGeometry() {
        setMouseTransparent(true);
        setMinSize(0, 0);
        drawing.setManaged(false);
        drawing.getTransforms().add(scale);
        getChildren().add(drawing);
        ring(328, 58, 4, "#246986");
        ring(265, 41, 1.5, "#3796ac");
        racks(1);
        racks(-1);
    }

    private void ring(double radius, double height, double width, String color) {
        Ellipse ring = new Ellipse(500, 112, radius, height);
        ring.setFill(Color.TRANSPARENT);
        ring.setStroke(Color.web(color));
        ring.setStrokeWidth(width);
        drawing.getChildren().add(ring);
    }

    private void racks(int side) {
        for (int i = 0; i < 5; i++) {
            double x = 500 + side * (465 - i * 45);
            double y = 145 + i * 24;
            Rectangle rack = new Rectangle(x - 18, y, 36, 300 - i * 36);
            rack.setFill(Color.web("#10253b"));
            rack.setStroke(Color.web("#23516a"));
            rack.setStrokeWidth(1.4);
            drawing.getChildren().add(rack);
        }
        for (int i = 0; i < 5; i++)
            line(500 + side * 500, 112 + i * 65, 500 + side * 205, 216 + i * 21, "#21536d", 2.5);
        line(500 + side * 375, 660, 500 + side * 135, 454, "#2b819d", 3);
        line(500 + side * 195, 660, 500 + side * 70, 454, "#2b819d", 3);
    }

    private void line(double x1, double y1, double x2, double y2, String color, double width) {
        Line line = new Line(x1, y1, x2, y2);
        line.setStroke(Color.web(color));
        line.setStrokeWidth(width);
        drawing.getChildren().add(line);
    }

    @Override protected void layoutChildren() {
        scale.setX(getWidth() / 1000);
        scale.setY(getHeight() / 660);
    }
}
