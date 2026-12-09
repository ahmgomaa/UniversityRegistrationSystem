package ui;

import data.DataAccessException;
import db.DatabaseConnection;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import model.CourseSection;
import model.MeetingTime;
import model.Semester;
import model.exceptions.ModelException;
import model.exceptions.RegistrationException;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;

public final class UiKit {

    public static final String GREEN = "#1E7A1E";

    public static final String ORANGE = "#9A4D00";

    public static final String RED = "#B30000";

    public static final String GRAY = "#595960";

    private UiKit() {
    }

    public static Font textFont(FontWeight weight, double size) {
        return Font.font("System", weight, size);
    }

    public static Font textFont(double size) {
        return Font.font("System", FontWeight.NORMAL, size);
    }

    public static Region separator() {
        Region line = new Region();
        line.setPrefHeight(1);
        line.setMinHeight(1);
        line.setMaxWidth(Double.MAX_VALUE);
        line.getStyleClass().add("row-separator");
        VBox.setMargin(line, new Insets(0, 0, 0, 16));
        return line;
    }

    public static Label columnLabel(String text, double width) {
        Label label = new Label(text == null ? "" : text);
        label.setFont(textFont(13));
        label.setWrapText(true);
        label.setMinHeight(Region.USE_PREF_SIZE);
        label.setPrefWidth(width);
        label.setMinWidth(width);
        label.setMaxWidth(Double.MAX_VALUE);
        return label;
    }

    public static Label softPill(String text, String color) {
        Label label = new Label(text);
        label.setFont(textFont(FontWeight.SEMI_BOLD, 11));
        label.setStyle("-fx-background-color: " + tint(color) + ";"
                + "-fx-text-fill: " + color + ";"
                + "-fx-background-radius: 999;"
                + "-fx-padding: 3 10;");
        return label;
    }

    private static String tint(String hex) {
        int r = Integer.parseInt(hex.substring(1, 3), 16);
        int g = Integer.parseInt(hex.substring(3, 5), 16);
        int b = Integer.parseInt(hex.substring(5, 7), 16);
        return "rgba(" + r + "," + g + "," + b + ",0.15)";
    }

    public static void showStatus(Label label, boolean ok, String text) {
        if (label == null) {
            return;
        }
        String clean = (text == null || text.trim().isEmpty())
                ? (ok ? "Done." : "An unexpected error occurred.")
                : text.trim();
        label.setWrapText(true);
        label.setMinHeight(Region.USE_PREF_SIZE);
        label.setVisible(true);
        label.setManaged(true);
        label.setText((ok ? "\u2713 " : "\u2717 ") + clean);
        label.getStyleClass().removeAll("status-ok", "status-bad", "error-text");
        label.getStyleClass().add(ok ? "status-ok" : "status-bad");
    }

    public static void clearStatus(Label label) {
        if (label == null) {
            return;
        }
        label.setText("");
        label.setMinHeight(0);
        label.getStyleClass().removeAll("status-ok", "status-bad");
    }

    public static Label emptyState(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("empty-state");
        label.setWrapText(true);
        label.setMinHeight(Region.USE_PREF_SIZE);
        label.setAlignment(Pos.CENTER);
        label.setMaxWidth(Double.MAX_VALUE);
        return label;
    }

    public static String formatGpa(double value) {
        return String.format("%.2f", value);
    }

    public static String formatMeetings(CourseSection section, String delimiter, String emptyFallback) {
        StringBuffer sb = new StringBuffer();
        for (MeetingTime meeting : section.getMeetings()) {
            if (sb.length() > 0) {
                sb.append(delimiter);
            }
            sb.append(meeting);
        }
        return sb.length() == 0 ? emptyFallback : sb.toString();
    }

    public static String ruleText(String heading, RegistrationException ex) {
        return heading + ":\n" + friendlyError(ex);
    }

    public static Semester pickDefaultSemester(ArrayList<Semester> semesters) {
        if (semesters == null || semesters.isEmpty()) {
            return null;
        }
        LocalDate today = LocalDate.now();
        for (Semester s : semesters) {
            if (s != null && s.getRegistrationPeriod() != null
                    && s.getRegistrationPeriod().isOpen(today)) {
                return s;
            }
        }
        for (Semester s : semesters) {
            if (s != null && s.contains(today)) {
                return s;
            }
        }
        ArrayList<Semester> sorted = new ArrayList<Semester>(semesters);
        Collections.sort(sorted);
        return sorted.get(sorted.size() - 1);
    }

    public static String friendlyError(Throwable error) {
        if (error == null) {
            return "An unexpected error occurred.";
        }
        Throwable root = unwrap(error);
        if (root instanceof RegistrationException) {
            RegistrationException regEx = (RegistrationException) root;
            if (regEx.getErrors() != null && !regEx.getErrors().isEmpty()) {
                StringBuffer sb = new StringBuffer();
                for (int i = 0; i < regEx.getErrors().size(); i++) {
                    if (i > 0) {
                        sb.append("\n");
                    }
                    sb.append("- ").append(regEx.getErrors().get(i));
                }
                return sb.toString();
            }
        }
        if (root instanceof DataAccessException || root instanceof SQLException) {
            return DatabaseConnection.describeError(root);
        }
        if (error instanceof DataAccessException) {
            String msg = error.getMessage();
            if (msg != null && !msg.trim().isEmpty()) {
                return msg.trim();
            }
            return DatabaseConnection.describeError(error);
        }
        if (root instanceof ModelException || root instanceof IllegalArgumentException) {
            String msg = root.getMessage();
            if (msg != null && !msg.trim().isEmpty()) {
                return msg.trim();
            }
        }
        String msg = root.getMessage();
        if (msg == null || msg.trim().isEmpty()) {
            msg = error.getMessage();
        }
        if (msg == null || msg.trim().isEmpty()) {
            return "Unexpected error (" + root.getClass().getSimpleName() + ").";
        }
        return msg.trim();
    }

    private static Throwable unwrap(Throwable error) {
        Throwable curr = error;
        int depth = 0;
        while (curr.getCause() != null && depth < 8) {
            if (curr instanceof RegistrationException
                    || curr instanceof ModelException
                    || curr instanceof DataAccessException
                    || curr instanceof SQLException) {
                return curr;
            }
            curr = curr.getCause();
            depth++;
        }
        return curr;
    }

    public static boolean confirm(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.getDialogPane().setMinHeight(Region.USE_PREF_SIZE);
        alert.getDialogPane().setPrefWidth(460);
        java.util.Optional<javafx.scene.control.ButtonType> result = alert.showAndWait();
        return result.isPresent()
                && result.get() == javafx.scene.control.ButtonType.OK;
    }

    public static void error(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.getDialogPane().setMinHeight(Region.USE_PREF_SIZE);
        alert.getDialogPane().setPrefWidth(480);
        alert.showAndWait();
    }
}
