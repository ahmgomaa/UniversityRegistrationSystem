package ui;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import model.CourseSection;
import model.Instructor;
import model.Notification;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;

public class InstructorAnnouncementsController {

    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    @FXML
    private ComboBox<CourseSection> sectionBox;

    @FXML
    private Label recipientInfoLabel;

    @FXML
    private TextArea messageArea;

    @FXML
    private Button sendButton;

    @FXML
    private Label statusLabel;

    @FXML
    private ScrollPane inboxListScroll;

    private RowTable inboxTable;
    private AppContext context;
    private Instructor instructor;
    private boolean ready;

    public void init(AppContext context, Instructor instructor) {
        this.context = context;
        this.instructor = instructor;
        this.inboxTable = new RowTable(inboxListScroll);
        this.inboxTable.setSelectable(false);
        this.inboxTable.setColumns(new String[] {"TIME", "MESSAGE"}, new double[] {1.8, 5.2});
        UiKit.clearStatus(statusLabel);

        try {
            ArrayList<CourseSection> mine = new ArrayList<CourseSection>();
            for (CourseSection candidate : context.getSections().findAll()) {
                if (candidate.getInstructor().equals(instructor)) {
                    mine.add(candidate);
                }
            }
            Collections.sort(mine);
            sectionBox.setItems(FXCollections.observableArrayList(mine));
            if (!mine.isEmpty()) {
                sectionBox.setValue(mine.get(0));
            }
            ready = true;
            updateRecipientInfo();
            loadInbox();
        } catch (Exception ex) {
            ready = true;
            sendButton.setDisable(true);
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }
    }

    @FXML
    private void onSectionChosen() {
        if (ready) {
            UiKit.clearStatus(statusLabel);
            updateRecipientInfo();
        }
    }

    @FXML
    private void onSend() {
        UiKit.clearStatus(statusLabel);
        CourseSection section = sectionBox.getValue();
        if (section == null) {
            UiKit.showStatus(statusLabel, false, "No section available.");
            return;
        }
        String text = messageArea.getText() == null ? "" : messageArea.getText().trim();
        if (text.isEmpty()) {
            UiKit.showStatus(statusLabel, false, "Enter an announcement message first.");
            return;
        }
        if (text.length() > 400) {
            UiKit.showStatus(statusLabel, false, "Announcement message must not exceed 400 characters.");
            return;
        }
        int enrolledCount = context.getRegistration().countEnrolled(section);
        if (enrolledCount == 0) {
            UiKit.showStatus(statusLabel, false, "There are no active ENROLLED students in this section.");
            return;
        }
        if (!UiKit.confirm("Send section announcement",
                "Send this announcement to " + enrolledCount + " active enrolled student(s) in "
                        + section.getCourse().getCourseCode() + " section " + section.getSectionNo() + "?")) {
            return;
        }
        try {
            int sent = context.getGrading().sendSectionAnnouncement(instructor, section, text);
            messageArea.clear();
            UiKit.showStatus(statusLabel, true,
                    "Announcement delivered to " + sent + " enrolled student(s).");
        } catch (Exception ex) {
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }
    }

    private void updateRecipientInfo() {
        CourseSection section = sectionBox.getValue();
        if (section == null) {
            recipientInfoLabel.setText("You have no assigned sections.");
            sendButton.setDisable(true);
            return;
        }
        int count = context.getRegistration().countEnrolled(section);
        recipientInfoLabel.setText("Active enrolled recipients in "
                + section.getCourse().getCourseCode() + "-" + section.getSectionNo()
                + " (" + section.getSemester() + "): " + count);
        sendButton.setDisable(count == 0);
    }

    private void loadInbox() {
        inboxTable.clear();
        ArrayList<Notification> inbox = context.getNotifications().getInbox(instructor);
        for (int i = inbox.size() - 1; i >= 0; i--) {
            Notification n = inbox.get(i);
            inboxTable.addRow(new String[] {n.getSentAt().format(TS_FMT), n.getMessage()});
        }
        if (inbox.isEmpty()) {
            inboxTable.showEmpty("No notifications yet.");
        }
    }
}
