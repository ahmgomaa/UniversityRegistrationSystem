package ui;

import atlantafx.base.theme.CupertinoDark;
import atlantafx.base.theme.CupertinoLight;
import data.CourseRepository;
import data.DepartmentRepository;
import data.InstructorRepository;
import data.NotificationRepository;
import data.ProgramRepository;
import data.SectionRepository;
import data.SemesterRepository;
import data.StaffRepository;
import data.StudentRepository;
import db.DatabaseConnection;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.stage.Stage;
import model.AcademicStaff;
import model.Instructor;
import model.Student;
import model.User;
import service.GradingService;
import service.GraduationService;
import service.InAppNotificationService;
import service.RegistrationService;
import service.ReportService;
import service.UserService;

import java.sql.Connection;
import java.sql.SQLException;

public class JavaFxApp extends Application {

    private Connection connection;
    private AppContext context;
    private Stage stage;
    private ShellController shell;
    private LoginController currentLogin;
    private boolean darkAppearance;
    private User signedInUser;

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage primaryStage) {
        Thread.currentThread().setUncaughtExceptionHandler((thread, throwable) -> {
            throwable.printStackTrace();
            Platform.runLater(() -> UiKit.error("Application Error", UiKit.friendlyError(throwable)));
        });

        Application.setUserAgentStylesheet(new CupertinoLight().getUserAgentStylesheet());
        this.stage = primaryStage;
        stage.setTitle("University Registration System");

        String startupError = null;
        try {
            ensureContext();
        } catch (Exception e) {
            startupError = UiKit.friendlyError(e);
        }

        try {
            Fxml<ShellController> shellScreen = Fxml.load("Shell");
            shell = shellScreen.getController();
            shell.init(this);
            Scene scene = new Scene(shellScreen.getRoot(), 1020, 700);
            stage.setScene(scene);
            showLogin();
            if (startupError != null && currentLogin != null) {
                currentLogin.showError(startupError);
            }
            stage.show();
            if (startupError != null) {
                final String dialogMessage = startupError;
                Platform.runLater(() -> UiKit.error("Database Connection Error", dialogMessage));
            }
        } catch (Exception e) {
            UiKit.error("Cannot start application", UiKit.friendlyError(e));
        }
    }

    @Override
    public void stop() {
        closeConnectionQuietly();
    }

    public AppContext ensureContext() throws Exception {
        if (context != null && isConnectionAlive(connection)) {
            return context;
        }
        closeConnectionQuietly();
        this.connection = DatabaseConnection.open();
        this.context = buildContext(this.connection);
        return this.context;
    }

    private static boolean isConnectionAlive(Connection conn) {
        if (conn == null) {
            return false;
        }
        try {
            return !conn.isClosed() && conn.isValid(2);
        } catch (SQLException e) {
            return false;
        }
    }

    private void closeConnectionQuietly() {
        if (connection != null) {
            try {
                connection.close();
            } catch (SQLException ignored) {
            }
            connection = null;
        }
    }

    private static AppContext buildContext(Connection connection) {
        DepartmentRepository departments = new DepartmentRepository(connection);
        CourseRepository courses = new CourseRepository(connection, departments);
        ProgramRepository programs = new ProgramRepository(connection, departments, courses);
        SemesterRepository semesters = new SemesterRepository(connection);
        InstructorRepository instructors = new InstructorRepository(connection, departments);
        StaffRepository staff = new StaffRepository(connection, departments);
        SectionRepository sections =
                new SectionRepository(connection, courses, instructors, semesters);
        StudentRepository students =
                new StudentRepository(connection, programs, staff, sections);
        NotificationRepository notificationRows =
                new NotificationRepository(connection, students, instructors, staff);

        InAppNotificationService notifications =
                new InAppNotificationService(notificationRows);
        RegistrationService registration =
                new RegistrationService(notifications, students);
        GradingService grading =
                new GradingService(notifications, students);
        GraduationService graduation = new GraduationService();
        ReportService reports = new ReportService();
        UserService users =
                new UserService(students, instructors, staff, notifications);

        return new AppContext(departments, programs, students, instructors, staff, sections,
                semesters, notifications, registration, grading, graduation, reports, users);
    }

    public void toggleAppearance() {
        darkAppearance = !darkAppearance;
        if (stage != null && stage.getScene() != null) {
            if (darkAppearance) {
                if (!stage.getScene().getRoot().getStyleClass().contains("dark")) {
                    stage.getScene().getRoot().getStyleClass().add("dark");
                }
            } else {
                stage.getScene().getRoot().getStyleClass().remove("dark");
            }
        }
        if (darkAppearance) {
            Application.setUserAgentStylesheet(new CupertinoDark().getUserAgentStylesheet());
        } else {
            Application.setUserAgentStylesheet(new CupertinoLight().getUserAgentStylesheet());
        }
    }

    public boolean isDarkAppearance() {
        return darkAppearance;
    }

    private void setScreen(String title, javafx.scene.Node content) {
        shell.show(title, content, darkAppearance);
    }

    public void showLogin() {
        signedInUser = null;
        Fxml<LoginController> screen = Fxml.load("Login");
        currentLogin = screen.getController();
        currentLogin.init(context, this);
        setScreen("University Registration", screen.getRoot());
    }

    public void showBrowse() {
        try {
            AppContext activeContext = ensureContext();
            Fxml<BrowseController> screen = Fxml.load("Browse");
            screen.getController().init(activeContext, this);
            currentLogin = null;
            setScreen("Browse Sections", screen.getRoot());
        } catch (Exception e) {
            throw new IllegalStateException(UiKit.friendlyError(e), e);
        }
    }

    public void signedIn(User user) {
        if (user == null) {
            throw new IllegalArgumentException("User account must not be null.");
        }
        try {
            AppContext activeContext = ensureContext();
            if (user instanceof Student) {
                Fxml<StudentController> screen = Fxml.load("Student");
                screen.getController().init(activeContext, this, (Student) user);
                signedInUser = user;
                currentLogin = null;
                setScreen("Student — " + user.getName(), screen.getRoot());
            } else if (user instanceof Instructor) {
                Fxml<InstructorController> screen = Fxml.load("Instructor");
                screen.getController().init(activeContext, this, (Instructor) user);
                signedInUser = user;
                currentLogin = null;
                setScreen("Instructor — " + user.getName(), screen.getRoot());
            } else if (user instanceof AcademicStaff) {
                Fxml<StaffController> screen = Fxml.load("Staff");
                screen.getController().init(activeContext, this, (AcademicStaff) user);
                signedInUser = user;
                currentLogin = null;
                setScreen("Academic Staff — " + user.getName(), screen.getRoot());
            } else {
                throw new IllegalArgumentException("Unsupported user account type.");
            }
        } catch (Exception e) {
            throw new IllegalStateException(UiKit.friendlyError(e), e);
        }
    }

    public void signOut() {
        try {
            showLogin();
        } catch (Exception e) {
            UiKit.error("Sign Out Error", UiKit.friendlyError(e));
        }
    }

    public User getSignedInUser() {
        return signedInUser;
    }
}
