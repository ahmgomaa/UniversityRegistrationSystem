package ui;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.layout.BorderPane;
import model.AcademicStaff;
import model.Student;
import model.enums.StaffRole;

import java.util.ArrayList;

public class StaffController {

    @FXML
    private BorderPane staffRoot;

    @FXML
    private Button navStudents;

    @FXML
    private Button navApprovals;

    @FXML
    private Button navStatus;

    @FXML
    private Button navAdvisor;

    @FXML
    private Button navRoster;

    @FXML
    private Button navCatalog;

    @FXML
    private Button navSettings;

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
        navButtons.add(navStatus);
        navButtons.add(navAdvisor);
        navButtons.add(navRoster);
        navButtons.add(navCatalog);
        navButtons.add(navSettings);
        boolean isAdvisor = staff != null && staff.hasRole(StaffRole.ADVISOR);
        boolean isRegistrar = staff != null && staff.hasRole(StaffRole.REGISTRAR);
        navApprovals.setDisable(!isAdvisor);
        navStatus.setDisable(!isRegistrar);
        navAdvisor.setDisable(!isRegistrar);
        navRoster.setDisable(!isRegistrar);
        navCatalog.setDisable(!isRegistrar);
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
    private void onCatalog() {
        showCatalogPane();
    }

    @FXML
    private void onSettings() {
        showSettingsPane();
    }

    @FXML
    private void onSignOut() {
        app.signOut();
    }

    private interface ScreenLoader {
        void load();
    }

    public void showStudents() {
        navigate(navStudents, new ScreenLoader() {
            @Override
            public void load() {
                selectedStudent = null;
                Fxml<StaffStudentsController> screen = Fxml.load("StaffStudents");
                screen.getController().init(context, StaffController.this);
                staffRoot.setCenter(screen.getRoot());
            }
        });
    }

    public void showStatusPane() {
        navigate(navStatus, new ScreenLoader() {
            @Override
            public void load() {
                Fxml<StaffStatusController> screen = Fxml.load("StaffStatus");
                screen.getController().init(context, staff, selectedStudent);
                staffRoot.setCenter(screen.getRoot());
            }
        });
    }

    public void showAdvisorPane() {
        navigate(navAdvisor, new ScreenLoader() {
            @Override
            public void load() {
                Fxml<StaffAdvisorController> screen = Fxml.load("StaffAdvisor");
                screen.getController().init(context, staff, selectedStudent);
                staffRoot.setCenter(screen.getRoot());
            }
        });
    }

    public void showRosterPane() {
        navigate(navRoster, new ScreenLoader() {
            @Override
            public void load() {
                Fxml<StaffRosterController> screen = Fxml.load("StaffRoster");
                screen.getController().init(context, staff);
                staffRoot.setCenter(screen.getRoot());
            }
        });
    }

    public void showApprovalsPane() {
        navigate(navApprovals, new ScreenLoader() {
            @Override
            public void load() {
                Fxml<StaffApprovalsController> screen = Fxml.load("StaffApprovals");
                screen.getController().init(context, staff);
                staffRoot.setCenter(screen.getRoot());
            }
        });
    }

    public void showCatalogPane() {
        navigate(navCatalog, new ScreenLoader() {
            @Override
            public void load() {
                Fxml<StaffCatalogController> screen = Fxml.load("StaffCatalog");
                screen.getController().init(context, staff);
                staffRoot.setCenter(screen.getRoot());
            }
        });
    }

    public void showSettingsPane() {
        navigate(navSettings, new ScreenLoader() {
            @Override
            public void load() {
                Fxml<AccountSettingsController> screen = Fxml.load("AccountSettings");
                screen.getController().init(context, app, staff);
                staffRoot.setCenter(screen.getRoot());
            }
        });
    }

    private void navigate(Button targetNav, ScreenLoader loader) {
        Button previous = activeNav;
        try {
            select(targetNav);
            loader.load();
        } catch (Exception ex) {
            select(previous);
            if (staffRoot.getCenter() == null) {
                throw new IllegalStateException(UiKit.friendlyError(ex), ex);
            }
            UiKit.error("Cannot open page", UiKit.friendlyError(ex));
        }
    }
}
