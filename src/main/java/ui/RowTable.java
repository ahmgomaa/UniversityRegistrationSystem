package ui;

import javafx.event.EventHandler;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.FontWeight;

import java.util.ArrayList;

public class RowTable {

    public interface SelectionListener {
        void selected(int index);
    }

    private final VBox box = new VBox();
    private final ArrayList<HBox> dataRows = new ArrayList<>();
    private String[] headers = new String[0];
    private double[] weights = new double[0];
    private int selectedIndex = -1;
    private SelectionListener listener;
    private boolean selectable = true;

    public RowTable(ScrollPane scrollPane) {
        scrollPane.setContent(box);
    }

    public void setColumns(String[] headers, double[] weights) {
        this.headers = headers;
        this.weights = weights;
        clear();
    }

    public void setSelectable(boolean selectable) {
        this.selectable = selectable;
    }

    public void setSelectionListener(SelectionListener listener) {
        this.listener = listener;
    }

    public int getSelectedIndex() {
        return selectedIndex;
    }

    public void clear() {
        box.getChildren().clear();
        dataRows.clear();
        selectedIndex = -1;
        if (headers.length > 0) {
            box.getChildren().add(buildRow(headers, true));
            box.getChildren().add(UiKit.separator());
        }
    }

    public void addGroup(String text) {
        Label label = new Label(text == null ? "" : text);
        label.setFont(UiKit.textFont(FontWeight.BOLD, 13));
        label.getStyleClass().add("table-group");
        label.setMaxWidth(Double.MAX_VALUE);
        box.getChildren().add(label);
    }

    public void addRow(String[] cells) {
        final HBox row = buildRow(cells, false);
        final int index = dataRows.size();
        if (selectable) {
            row.getStyleClass().add("table-row-selectable");
            row.setFocusTraversable(true);
            row.setOnMouseClicked(new EventHandler<MouseEvent>() {
                @Override
                public void handle(MouseEvent event) {
                    row.requestFocus();
                    select(index);
                }
            });
            row.setOnKeyPressed(event -> {
                if (event.getCode() == KeyCode.ENTER || event.getCode() == KeyCode.SPACE) {
                    select(index);
                    event.consume();
                } else if (event.getCode() == KeyCode.DOWN && index + 1 < dataRows.size()) {
                    select(index + 1);
                    dataRows.get(index + 1).requestFocus();
                    event.consume();
                } else if (event.getCode() == KeyCode.UP && index - 1 >= 0) {
                    select(index - 1);
                    dataRows.get(index - 1).requestFocus();
                    event.consume();
                }
            });
        }
        dataRows.add(row);
        box.getChildren().add(row);
        box.getChildren().add(UiKit.separator());
    }

    public void showEmpty(String text) {
        box.getChildren().add(UiKit.emptyState(text));
    }

    public void select(int index) {
        for (HBox row : dataRows) {
            row.getStyleClass().remove("table-row-selected");
        }
        if (index < 0 || index >= dataRows.size()) {
            selectedIndex = -1;
            return;
        }
        selectedIndex = index;
        dataRows.get(index).getStyleClass().add("table-row-selected");
        if (listener != null) {
            listener.selected(index);
        }
    }

    private HBox buildRow(String[] cells, boolean header) {
        HBox row = new HBox(8);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(header ? 10 : 11, 16, header ? 10 : 11, 16));
        for (int i = 0; i < cells.length; i++) {
            String cellText = cells[i] == null ? "" : cells[i];
            Label label = new Label(cellText);
            double weight = i < weights.length ? weights[i] : 1;
            label.setPrefWidth(weight * 60);
            label.setMinWidth(0);
            label.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(label, Priority.ALWAYS);
            if (header) {
                label.getStyleClass().add("column-header");
            } else {
                label.setFont(UiKit.textFont(13));
                label.setWrapText(true);
                label.setMinHeight(Region.USE_PREF_SIZE);
                paint(label, cellText);
            }
            row.getChildren().add(label);
        }
        return row;
    }

    private void paint(Label label, String text) {
        if (text.equals("ACTIVE") || text.equals("COMPLETED")
                || text.equals("PASSED")) {
            label.setStyle("-fx-text-fill: " + UiKit.GREEN + ";-fx-font-weight: bold;");
        } else if (text.equals("PROBATION") || text.equals("ENROLLED")
                || text.equals("PENDING")) {
            label.setStyle("-fx-text-fill: " + UiKit.ORANGE + ";-fx-font-weight: bold;");
        } else if (text.equals("WITHDRAWN") || text.equals("FULL")
                || text.equals("FAILED") || text.equals("REJECTED")
                || text.equals("SUSPENDED")) {
            label.setStyle("-fx-text-fill: " + UiKit.RED + ";-fx-font-weight: bold;");
        } else if (text.equals("GRADUATED")) {
            label.setStyle("-fx-text-fill: " + UiKit.GRAY + ";-fx-font-weight: bold;");
        }
    }
}
