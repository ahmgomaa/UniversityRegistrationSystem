package ui;

import data.DataAccessException;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import model.Notification;
import model.Student;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;

public class StudentNotificationsController {

    private static final DateTimeFormatter SENT_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    @FXML
    private ScrollPane notificationsListScroll;

    @FXML
    private Label statusLabel;

    private RowTable notificationsList;

    public void init(AppContext context, Student student) {
        notificationsList = new RowTable(notificationsListScroll);
        notificationsList.setSelectable(false);
        notificationsList.setColumns(new String[] {"SENT", "MESSAGE"},
                new double[] {3, 8});
        UiKit.clearStatus(statusLabel);
        try {
            ArrayList<Notification> inbox = context.getNotifications().getInbox(student);
            for (int i = inbox.size() - 1; i >= 0; i--) {
                Notification notification = inbox.get(i);
                String timestamp = notification.getSentAt() == null
                        ? "-" : notification.getSentAt().format(SENT_FMT);
                notificationsList.addRow(new String[] {timestamp, notification.getMessage()});
            }
            if (inbox.isEmpty()) {
                notificationsList.showEmpty("No notifications.");
            }
        } catch (DataAccessException | IllegalArgumentException ex) {
            notificationsList.showEmpty("Could not load notifications.");
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        } catch (Exception ex) {
            notificationsList.showEmpty("Could not load notifications.");
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }
    }
}
