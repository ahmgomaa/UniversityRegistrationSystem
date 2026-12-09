# University Registration System

A Java console application that manages university course registration — students register in course sections, instructors record grades, and academic staff manage students, all backed by a MySQL database.

Built for COMP 301 (Advanced Programming) at Ain Shams University.

## What it does

- **Browse sections & Sign Up** — visitors can view offered course sections by semester or create a new Student, Instructor, or Academic Staff account via self-service Sign Up.
- **Students** — sign in, register in course sections, view weekly schedule & export registration receipt, withdraw from enrollments, view the transcript and graduation eligibility, read notifications, and change password.
- **Instructors** — view sections & rosters (with search + grade-sheet export), record grades, view teaching schedule (+ export), send section announcements & view inbox, view section statistics & grade distributions, and change password.
- **Academic staff** — view/search students, review approvals (advisor), update student standing, assign advisors, view rosters, manage courses/sections/capacities/semesters, and change password.

### Registration rules

A registration is accepted only if all of these hold:

1. The student's academic status allows registration (ACTIVE or PROBATION).
2. The registration window is open on the current date.
3. The section has a free seat.
4. No timetable conflict with an already active enrollment.
5. The same course is not taken twice in the same semester.
6. Every prerequisite of the course has been passed.
7. The projected credits for the semester do not exceed the program limit (a lower limit applies on probation).

If any rule fails, the system reports every failed rule at once.

### Grading and graduation

- Recording a grade completes the enrollment and recomputes the GPA and CGPA.
- Academic standing updates automatically: a CGPA below the program threshold puts an ACTIVE student on probation, and reaching the threshold restores ACTIVE status.
- The graduation audit checks earned credits, CGPA, all required courses passed, and elective credits, and reports every unmet requirement.

## How it is built

Layered architecture — each layer depends only on the layers below it.

| Layer | Package / class | Responsibility |
| --- | --- | --- |
| Bootstrap | `Main`, `ui.JavaFxApp` | Opens a MySQL JDBC connection, ensures schema/seed exist, wires repositories and services, and launches CLI or JavaFX. |
| Presentation | `ConsoleUI`, `ui.*` | Console menus and pure JavaFX FXML screens styled with `ui.css`, ChangeListeners, and search/filter controls. |
| Services | `service` | Registration, advisor approval, withdrawal, grading, graduation audit, transcripts/receipts, catalog admin, notifications. |
| Domain model | `model`, `model.enums` | Serializable students, courses, sections, enrollments, grades, and `Comparable`/`Comparator` ordering. |
| Data access | `data`, `db` | JDBC repositories (`Connection`-backed) and schema initializer. |

The full design — class structure, relationships, the 13-table database schema, and the object-oriented concepts applied — is in [`docs/Project_Report.md`](docs/Project_Report.md). The class diagram is in [`UML-diagram.pdf`](UML-diagram.pdf).

## Run the JavaFX UI

The graphical interface uses pure OpenJFX (FXML + CSS) aligned with COMP 301 Lectures 1–9. Run it with:

```bash
mvn javafx:run
```

The console version still works as before: `mvn exec:java` runs `Main`.

## Requirements

- Java
- MySQL, running locally
- MySQL Connector/J on the classpath (JDBC driver)

## Setup

1. Start MySQL.
2. Edit `src/main/resources/db.properties` with your connection settings:

   ```properties
   db.url=jdbc:mysql://localhost:3306/university_registration
   db.user=root
   db.password=
   ```

   Environment variables can override these settings — see `DatabaseConnection`.
3. On the first run the application creates the database if it is missing, runs `schema.sql`, and loads the sample data from `demo_data.sql`.

## Run

From the repository root, compile the sources and run `Main`, with the MySQL Connector/J jar and the resources on the classpath:

```bash
javac -cp mysql-connector-j.jar -d out $(find src/main/java -name "*.java")
cp -r src/main/resources/* out/
java -cp out:mysql-connector-j.jar Main
```

Replace `mysql-connector-j.jar` with the path to your Connector/J jar.

## Project structure

```text
src/main/java/
├── Main.java            # CLI entry point
├── ConsoleUI.java       # Console menus for all four user types
├── data/                # JDBC repositories for every table
├── db/                  # DatabaseConnection, SchemaInitializer
├── model/               # User, Student, Instructor, AcademicStaff, Course, CourseSection, ...
├── model/enums/         # AcademicStatus, EnrollmentStatus, Term, StaffRole, LetterGrade
├── model/exceptions/    # Domain and authorization exceptions
├── service/             # RegistrationService, GradingService, CatalogAdminService, ...
└── ui/                  # JavaFxApp, controllers, RowTable, UiKit
src/main/resources/
├── db.properties        # Database connection settings
├── schema.sql           # Database schema (13 tables)
└── demo_data.sql        # Sample data loaded on first run
docs/
└── Project_Report.md    # Full project report
UML-diagram.pdf          # Class diagram
```
