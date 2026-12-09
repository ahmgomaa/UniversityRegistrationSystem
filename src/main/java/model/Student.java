package model;

import model.enums.AcademicStatus;
import model.enums.StaffRole;
import model.exceptions.UnauthorizedActionException;

public class Student extends User {

    private static final long serialVersionUID = 1L;

    private final String studentNumber;
    private final int admissionYear;
    private final AcademicRecord academicRecord;
    private final Program program;
    private AcademicStatus academicStatus;
    private AcademicStaff advisor;

    public Student(String userId, String name, String phoneNumber, String password,
                   String studentNumber, int admissionYear, AcademicStatus academicStatus,
                   Program program, AcademicStaff advisor) {
        super(userId, name, phoneNumber, password);
        validateStudentData(studentNumber, admissionYear, academicStatus, program);
        this.studentNumber = studentNumber.trim();
        this.admissionYear = admissionYear;
        this.academicStatus = academicStatus;
        this.program = program;
        this.advisor = checkAdvisor(advisor);
        this.academicRecord = new AcademicRecord();
    }

    public Student(String userId, String name, String phoneNumber, User.HashedPassword passwordHash,
                   String studentNumber, int admissionYear, AcademicStatus academicStatus,
                   Program program, AcademicStaff advisor) {
        super(userId, name, phoneNumber, passwordHash);
        validateStudentData(studentNumber, admissionYear, academicStatus, program);
        this.studentNumber = studentNumber.trim();
        this.admissionYear = admissionYear;
        this.academicStatus = academicStatus;
        this.program = program;
        this.advisor = checkAdvisor(advisor);
        this.academicRecord = new AcademicRecord();
    }

    private  void validateStudentData(String studentNumber, int admissionYear,
                                      AcademicStatus academicStatus, Program program) {
        if (!getUserId().matches("CS-\\d{4}")) {
            throw new IllegalArgumentException("Student ID must look like CS-1234");
        }
        if (studentNumber == null || studentNumber.trim().isEmpty()) {
            throw new IllegalArgumentException("Student number must not be empty");
        }
        if (admissionYear < 1900 || admissionYear > 2100) {
            throw new IllegalArgumentException("Admission year must be a valid year");
        }
        if (academicStatus == null) {
            throw new IllegalArgumentException("Academic status must not be null");
        }
        if (program == null) {
            throw new IllegalArgumentException("Program must not be null");
        }
    }

    private static AcademicStaff checkAdvisor(AcademicStaff staff) {
        if (staff != null && !staff.hasRole(StaffRole.ADVISOR)) {
            throw new IllegalArgumentException("Advisor must have the ADVISOR role");
        }
        return staff;
    }

    public String getStudentNumber() {
        return studentNumber;
    }

    public int getAdmissionYear() {
        return admissionYear;
    }

    public AcademicStatus getAcademicStatus() {
        return academicStatus;
    }

    public Program getProgram() {
        return program;
    }

    public AcademicStaff getAdvisor() {
        return advisor;
    }

    public AcademicRecord getAcademicRecord() {
        return academicRecord;
    }

    public void assignAdvisor(AcademicStaff registrar, AcademicStaff staff) throws UnauthorizedActionException {
        if (registrar == null || !registrar.hasRole(StaffRole.REGISTRAR)) {
            throw new UnauthorizedActionException("Only a REGISTRAR can assign an advisor");
        }
        if (staff == null) {
            throw new IllegalArgumentException("Advisor must not be null");
        }
        this.advisor = checkAdvisor(staff);
    }

    public void updateAcademicStatus(AcademicStaff registrar, AcademicStatus status) throws UnauthorizedActionException {
        if (registrar == null || !registrar.hasRole(StaffRole.REGISTRAR)) {
            throw new UnauthorizedActionException("Only a REGISTRAR can change academic status");
        }
        applyStanding(status);
    }

    public void applyStanding(AcademicStatus status) {
        if (status == null) {
            throw new IllegalArgumentException("Status must not be null");
        }
        this.academicStatus = status;
    }

    public int getLevel() {
        return program.levelFor(academicRecord.getEarnedCredits());
    }

    public int getMaxCreditsForCurrentStanding() {
        return program.maxCreditsFor(academicStatus, getLevel());
    }

    public int getCreditsToNextLevel() {
        int earned = academicRecord.getEarnedCredits();
        int target = program.creditsForNextLevel(earned);
        return target > earned ? target - earned : 0;
    }

    public boolean meetsLevelFor(Course course) {
        return getLevel() >= program.requiredLevelFor(course);
    }

    @Override
    public String toString() {
        return getName() + " [" + studentNumber + ", " + academicStatus + "]";
    }
}
