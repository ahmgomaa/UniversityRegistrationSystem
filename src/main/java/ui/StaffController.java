package ui;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.layout.BorderPane;
import model.AcademicStaff;
import model.Student;

import java.util.ArrayList;

public class StaffController {

    @FXML
    private BorderPane staffRoot;

    @FXML
    private Button navStudents;

    @FXML
    private Button navApprovals;

    @FXML
    private Button navRegisterUser;

    @FXML
    private Button navStatus;

    @FXML
    private Button navAdvisor;

    @FXML
    private Button navRoster;

    private AppContext context;
    private JavaFxApp app;
    private AcademicStaff staff;
    private Student selectedStudent;
    private Button activeNav;
    private final ArrayList<Button> navButtons = new ArrayList<>();

    public void init(AppContext context, JavaFxApp app, AcademicStaff staff) {
        this.context = context;
        this.app = app;
        this.staff = staff;
        navButtons.add(navStudents);
        navButtons.add(navApprovals);
        navButtons.add(navRegisterUser);
        navButtons.add(navStatus);
        navButtons.add(navAdvisor);
        navButtons.add(navRoster);
        showStudents();
    }

    private void select(Button selected) {
        for (Button button : navButtons) {
            button.getStyleClass().remove("nav-button-selected");
        }
        if (selected != null) {
            selected.getStyleClass().add("nav-button-selected");
            activeNav = selected;
        }
    }

    public Student getSelectedStudent() {
        return selectedStudent;
    }

    public void setSelectedStudent(Student student) {
        this.selectedStudent = student;
    }

    @FXML
    private void onStudents() {
        showStudents();
    }

    @FXML
    private void onApprovals() {
        showApprovalsPane();
    }

    @FXML
    private void onRegisterUser() {
        showRegisterUserPane();
    }

    @FXML
    private void onStatus() {
        showStatusPane();
    }

    @FXML
    private void onAdvisor() {
        showAdvisorPane();
    }

    @FXML
    private void onRoster() {
        showRosterPane();
    }

    @FXML
    private void onSignOut() {
        app.signOut();
    }

    public void showStudents() {
        navigate(navStudents, () -> {
            selectedStudent = null;
            Fxml<StaffStudentsController> screen = Fxml.load("StaffStudents");
            screen.getController().init(context, this);
            staffRoot.setCenter(screen.getRoot());
        });
    }

    public void showStatusPane() {
        navigate(navStatus, () -> {
            Fxml<StaffStatusController> screen = Fxml.load("StaffStatus");
            screen.getController().init(context, staff, selectedStudent);
            staffRoot.setCenter(screen.getRoot());
        });
    }

    public void showAdvisorPane() {
        navigate(navAdvisor, () -> {
            Fxml<StaffAdvisorController> screen = Fxml.load("StaffAdvisor");
            screen.getController().init(context, selectedStudent);
            staffRoot.setCenter(screen.getRoot());
        });
    }

    public void showRosterPane() {
        navigate(navRoster, () -> {
            Fxml<StaffRosterController> screen = Fxml.load("StaffRoster");
            screen.getController().init(context, staff);
            staffRoot.setCenter(screen.getRoot());
        });
    }

    public void showApprovalsPane() {
        navigate(navApprovals, () -> {
            Fxml<StaffApprovalsController> screen = Fxml.load("StaffApprovals");
            screen.getController().init(context, staff);
            staffRoot.setCenter(screen.getRoot());
        });
    }

    public void showRegisterUserPane() {
        navigate(navRegisterUser, () -> {
            Fxml<StaffRegisterUserController> screen = Fxml.load("StaffRegisterUser");
            screen.getController().init(context, staff);
            staffRoot.setCenter(screen.getRoot());
        });
    }

    private void navigate(Button targetNav, Runnable loader) {
        Button previous = activeNav;
        try {
            select(targetNav);
            loader.run();
        } catch (Exception ex) {
            select(previous);
            if (staffRoot.getCenter() == null) {
                throw new IllegalStateException(UiKit.friendlyError(ex), ex);
            }
            UiKit.error("Cannot open page", UiKit.friendlyError(ex));
        }
    }
}
