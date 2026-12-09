package ui;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.layout.BorderPane;
import model.Instructor;

import java.util.ArrayList;

public class InstructorController {

    private interface ScreenLoader {
        void load();
    }

    @FXML
    private BorderPane instructorRoot;

    @FXML
    private Button navGrades;

    @FXML
    private Button navSchedule;

    @FXML
    private Button navAnnouncements;

    @FXML
    private Button navStats;

    @FXML
    private Button navSettings;

    private AppContext context;
    private JavaFxApp app;
    private Instructor instructor;
    private Button activeNav;
    private final ArrayList<Button> navButtons = new ArrayList<Button>();

    public void init(AppContext context, JavaFxApp app, Instructor instructor) {
        this.context = context;
        this.app = app;
        this.instructor = instructor;
        navButtons.clear();
        navButtons.add(navGrades);
        navButtons.add(navSchedule);
        navButtons.add(navAnnouncements);
        navButtons.add(navStats);
        navButtons.add(navSettings);
        showGrades();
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

    @FXML
    private void onGrades() {
        showGrades();
    }

    @FXML
    private void onSchedule() {
        showSchedule();
    }

    @FXML
    private void onAnnouncements() {
        showAnnouncements();
    }

    @FXML
    private void onStats() {
        showStats();
    }

    @FXML
    private void onSettings() {
        showSettings();
    }

    @FXML
    private void onSignOut() {
        app.signOut();
    }

    public void showGrades() {
        navigate(navGrades, new ScreenLoader() {
            @Override
            public void load() {
                Fxml<InstructorGradesController> screen = Fxml.load("InstructorGrades");
                screen.getController().init(context, instructor);
                instructorRoot.setCenter(screen.getRoot());
            }
        });
    }

    public void showSchedule() {
        navigate(navSchedule, new ScreenLoader() {
            @Override
            public void load() {
                Fxml<InstructorScheduleController> screen = Fxml.load("InstructorSchedule");
                screen.getController().init(context, instructor);
                instructorRoot.setCenter(screen.getRoot());
            }
        });
    }

    public void showAnnouncements() {
        navigate(navAnnouncements, new ScreenLoader() {
            @Override
            public void load() {
                Fxml<InstructorAnnouncementsController> screen = Fxml.load("InstructorAnnouncements");
                screen.getController().init(context, instructor);
                instructorRoot.setCenter(screen.getRoot());
            }
        });
    }

    public void showStats() {
        navigate(navStats, new ScreenLoader() {
            @Override
            public void load() {
                Fxml<InstructorStatsController> screen = Fxml.load("InstructorStats");
                screen.getController().init(context, instructor);
                instructorRoot.setCenter(screen.getRoot());
            }
        });
    }

    public void showSettings() {
        navigate(navSettings, new ScreenLoader() {
            @Override
            public void load() {
                Fxml<AccountSettingsController> screen = Fxml.load("AccountSettings");
                screen.getController().init(context, app, instructor);
                instructorRoot.setCenter(screen.getRoot());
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
            if (instructorRoot.getCenter() == null) {
                throw new IllegalStateException(UiKit.friendlyError(ex), ex);
            }
            UiKit.error("Cannot open page", UiKit.friendlyError(ex));
        }
    }
}
