package model;

import model.enums.EnrollmentStatus;
import model.exceptions.InvalidEnrollmentException;

import java.time.LocalDate;

public class Enrollment {

    private final CourseSection courseSection;
    private final LocalDate enrolledOn;
    private LocalDate withdrawnOn;
    private EnrollmentStatus status;
    private Grade grade;

    public Enrollment(CourseSection courseSection, LocalDate enrolledOn) {
        if (courseSection == null || enrolledOn == null) {
            throw new IllegalArgumentException("Section and enrollment date are required");
        }
        this.courseSection = courseSection;
        this.enrolledOn = enrolledOn;
        this.status = EnrollmentStatus.PENDING;
    }

    //in DataBase
    public void restoreState(EnrollmentStatus status, Grade grade, LocalDate withdrawnOn) {
        if (status == null) {
            throw new IllegalArgumentException("Status must not be null");
        }
        if (status == EnrollmentStatus.COMPLETED && (grade == null || withdrawnOn != null)) {
            throw new IllegalArgumentException("Completed enrollment must have a grade and no withdrawal date");
        }
        if (status == EnrollmentStatus.WITHDRAWN && (withdrawnOn == null || withdrawnOn.isBefore(enrolledOn) || grade != null)) {
            throw new IllegalArgumentException("Withdrawn enrollment must have a valid withdrawal date and no grade");
        }
        if ((status == EnrollmentStatus.ENROLLED
                || status == EnrollmentStatus.PENDING
                || status == EnrollmentStatus.REJECTED) && (grade != null || withdrawnOn != null)) {
            throw new IllegalArgumentException("Pending, active, or rejected enrollment cannot have a grade or withdrawal date");
        }
        this.status = status;
        this.grade = grade;
        this.withdrawnOn = withdrawnOn;
    }

    public CourseSection getCourseSection() {
        return courseSection;
    }

    public LocalDate getEnrolledOn() {
        return enrolledOn;
    }

    public EnrollmentStatus getStatus() {
        return status;
    }

    public Grade getGrade() {
        return grade;
    }

    public LocalDate getWithdrawnOn() {
        return withdrawnOn;
    }





    public void approve() throws InvalidEnrollmentException {
        if (status != EnrollmentStatus.PENDING) {
            throw new InvalidEnrollmentException("Only a pending enrollment can be approved, was " + status);
        }
        this.status = EnrollmentStatus.ENROLLED;
    }

    public void reject() throws InvalidEnrollmentException {
        if (status != EnrollmentStatus.PENDING) {
            throw new InvalidEnrollmentException("Only a pending enrollment can be rejected, was " + status);
        }
        this.status = EnrollmentStatus.REJECTED;
    }

    public void withdraw(LocalDate date) throws InvalidEnrollmentException {
        if (date == null) {
            throw new IllegalArgumentException("Withdrawal date cannot be null");
        }

        if (status != EnrollmentStatus.ENROLLED && status != EnrollmentStatus.PENDING) {
            throw new InvalidEnrollmentException("Only an active or pending enrollment can be withdrawn, was " + status);
        }
        this.status = EnrollmentStatus.WITHDRAWN;
        this.withdrawnOn = date;
    }


    public void complete(Grade grade) throws InvalidEnrollmentException {
        if (status != EnrollmentStatus.ENROLLED) {
            throw new InvalidEnrollmentException("Only an active enrollment can be completed, was " + status);
        }
        if (grade == null) {
            throw new IllegalArgumentException("Grade must not be null");
        }
        this.grade = grade;
        this.status = EnrollmentStatus.COMPLETED;
    }

    public boolean hasPassed() {
        return status == EnrollmentStatus.COMPLETED
                && grade != null
                && grade.isPassed();
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj instanceof Enrollment) {
            Enrollment other = (Enrollment) obj;
            return this.courseSection.equals(other.courseSection);
        }
        return false;
    }


}
