package model;

import model.enums.AcademicStatus;

import java.io.Serializable;
import java.util.ArrayList;

public class Program implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int programId;
    private final String name;
    private final Department department;
    private final int totalCreditsRequired;
    private final double minimumCGPA;
    private final ArrayList<Course> requiredCourses;
    private final ArrayList<Course> electiveCourses;
    private final int electiveCredits;
    private final int maxCreditsPerSemester;
    private final int probationMaxCredits;
    private final double probationCGPA;
    private final int numberOfLevels;

    public Program(int programId, String name, Department department,
                   int totalCreditsRequired, double minimumCGPA,
                   ArrayList<Course> requiredCourses, ArrayList<Course> electiveCourses,
                   int electiveCredits, int maxCreditsPerSemester,
                   int probationMaxCredits, double probationCGPA, int numberOfLevels) {
        if (programId <= 0) {
            throw new IllegalArgumentException("Program ID must be positive");
        }
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Program name must not be empty");
        }
        if (department == null) {
            throw new IllegalArgumentException("Department must not be null");
        }

        if (totalCreditsRequired <= 0) {
            throw new IllegalArgumentException("Total credits required must be positive");
        }
        if (minimumCGPA < 0.0 || minimumCGPA > 4.0 || probationCGPA < 0.0 || probationCGPA > 4.0) {
            throw new IllegalArgumentException("CGPA thresholds must be between 0.0 and 4.0");
        }
        if (electiveCredits < 0 || electiveCredits > totalCreditsRequired) {
            throw new IllegalArgumentException("Elective credits must be between 0 and totalCreditsRequired");
        }
        if (probationMaxCredits <= 0 || probationMaxCredits > maxCreditsPerSemester) {
            throw new IllegalArgumentException("Invalid semester credit limits");
        }
        if (numberOfLevels <= 0) {
            throw new IllegalArgumentException("Number of levels must be positive");
        }

        this.programId = programId;
        this.name = name.trim();
        this.department = department;
        this.totalCreditsRequired = totalCreditsRequired;
        this.minimumCGPA = minimumCGPA;
        this.requiredCourses = new ArrayList<Course>();
        if (requiredCourses != null) {
            for (Course c : requiredCourses) {
                this.requiredCourses.add(c);
            }
        }
        this.electiveCourses = new ArrayList<Course>();
        if (electiveCourses != null) {
            for (Course c : electiveCourses) {
                this.electiveCourses.add(c);
            }
        }
        this.electiveCredits = electiveCredits;
        this.maxCreditsPerSemester = maxCreditsPerSemester;
        this.probationMaxCredits = probationMaxCredits;
        this.probationCGPA = probationCGPA;
        this.numberOfLevels = numberOfLevels;
    }

    public int getProgramId() {
        return programId;
    }

    public String getName() {
        return name;
    }

    public Department getDepartment() {
        return department;
    }

    public int getTotalCreditsRequired() {
        return totalCreditsRequired;
    }

    public double getMinimumCGPA() {
        return minimumCGPA;
    }

    public ArrayList<Course> getRequiredCourses() {
        return new ArrayList<>(requiredCourses);
    }

    public ArrayList<Course> getElectiveCourses() {
        return new ArrayList<>(electiveCourses);
    }

    public void addRequiredCourse(Course course) {
        if (course == null) {
            throw new IllegalArgumentException("Course must not be null");
        }
        requiredCourses.add(course);
    }

    public void addElectiveCourse(Course course) {
        if (course == null) {
            throw new IllegalArgumentException("Course must not be null");
        }
        electiveCourses.add(course);
    }

    public int getElectiveCredits() {
        return electiveCredits;
    }

    public int getMaxCreditsPerSemester() {
        return maxCreditsPerSemester;
    }

    public int getProbationMaxCredits() {
        return probationMaxCredits;
    }

    public double getProbationCGPA() {
        return probationCGPA;
    }

    public int getNumberOfLevels() {
        return numberOfLevels;
    }

    public boolean isElective(Course course) {
        return electiveCourses.contains(course);
    }

    public int getCreditsPerLevel() {
        if (numberOfLevels <= 1) {
            return totalCreditsRequired;
        }
        int creditsPerLevel = totalCreditsRequired / numberOfLevels;
        return creditsPerLevel < 1 ? 1 : creditsPerLevel;
    }

    public int levelFor(int earnedCredits) {
        if (earnedCredits < 0) {
            throw new IllegalArgumentException("Earned credits cannot be negative");
        }
        if (numberOfLevels <= 1) {
            return 1;
        }
        int level = 1 + earnedCredits / getCreditsPerLevel();
        if (level > numberOfLevels) {
            level = numberOfLevels;
        }
        return level;
    }

    public int creditsForNextLevel(int earnedCredits) {
        int current = levelFor(earnedCredits);
        if (current >= numberOfLevels) {
            return totalCreditsRequired;
        }
        return current * getCreditsPerLevel();
    }

    public int requiredLevelFor(Course course) {
        if (course == null) {
            return 1;
        }
        int lvl = course.getCourseLevel();
        if (lvl < 1) {
            return 1;
        }
        return lvl > numberOfLevels ? numberOfLevels : lvl;
    }

    public int maxCreditsFor(AcademicStatus status, int level) {
        if (status == AcademicStatus.PROBATION) {
            return probationMaxCredits;
        }
        if (level >= 4 && numberOfLevels >= 4) {
            return maxCreditsPerSemester + 6;
        }
        if (level >= 3 && numberOfLevels >= 3) {
            return maxCreditsPerSemester + 3;
        }
        return maxCreditsPerSemester;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj instanceof Program) {
            Program other = (Program) obj;
            return this.name.equals(other.name)
                    && this.department.equals(other.department);
        }
        return false;
    }

    @Override
    public int hashCode() {
        int result = 17;
        result = 31 * result + (name == null ? 0 : name.hashCode());
        result = 31 * result + (department == null ? 0 : department.hashCode());
        return result;
    }

    @Override
    public String toString() {
        return name;
    }
}
