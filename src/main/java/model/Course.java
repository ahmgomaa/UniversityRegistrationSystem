package model;

import java.io.Serializable;
import java.util.ArrayList;

public class Course implements Serializable, Comparable<Course> {

    private static final long serialVersionUID = 1L;

    private final String courseCode;
    private final String courseName;
    private final int creditHours;
    private final ArrayList<Course> prerequisites;
    private final Department department;

    public Course(String courseCode, String courseName, int creditHours,
                  ArrayList<Course> prerequisites, Department department) {
        if (courseCode == null || courseCode.trim().isEmpty()) {
            throw new IllegalArgumentException("Course code must not be empty");
        }
        if (courseName == null || courseName.trim().isEmpty()) {
            throw new IllegalArgumentException("Course name must not be empty");
        }
        if (creditHours <= 0) {
            throw new IllegalArgumentException("Credit hours must be positive");
        }
        if (department == null) {
            throw new IllegalArgumentException("Department must not be null");
        }
        String cleanCode = courseCode.trim().toUpperCase();
        String cleanName = courseName.trim();
        if (cleanCode.length() > 10) {
            throw new IllegalArgumentException("Course code must not exceed 10 characters");
        }
        if (cleanName.length() > 100) {
            throw new IllegalArgumentException("Course name must not exceed 100 characters");
        }
        this.courseCode = cleanCode;
        this.courseName = cleanName;
        this.creditHours = creditHours;
        this.prerequisites = new ArrayList<Course>();
        this.department = department;
        if (prerequisites != null) {
            for (Course c : prerequisites) {
                addPrerequisite(c);
            }
        }
    }

    public String getCourseCode() {
        return courseCode;
    }

    public String getCourseName() {
        return courseName;
    }

    public int getCreditHours() {
        return creditHours;
    }

    public ArrayList<Course> getPrerequisites() {
        return new ArrayList<Course>(prerequisites);
    }

    public void addPrerequisite(Course prerequisite) {
        if (prerequisite == null) {
            throw new IllegalArgumentException("Prerequisite must not be null");
        }
        if (this.courseCode.equals(prerequisite.courseCode)) {
            throw new IllegalArgumentException("Course cannot be its own prerequisite");
        }
        if (!prerequisites.contains(prerequisite)) {
            prerequisites.add(prerequisite);
        }
    }

    public Department getDepartment() {
        return department;
    }

    public int getCourseLevel() {
        int i = 0;
        int len = courseCode.length();
        while (i < len && !Character.isDigit(courseCode.charAt(i))) {
            i++;
        }
        if (i >= len) {
            return 1;
        }
        int start = i;
        while (i < len && Character.isDigit(courseCode.charAt(i))) {
            i++;
        }
        int digits = i - start;
        if (digits < 3) {
            return 1;
        }
        char firstDigit = courseCode.charAt(start);
        if (firstDigit >= '1' && firstDigit <= '9') {
            return firstDigit - '0';
        }
        return 1;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj instanceof Course) {
            Course other = (Course) obj;
            return this.courseCode.equals(other.courseCode);
        }
        return false;
    }

    @Override
    public int compareTo(Course other) {
        if (other == null) {
            return 1;
        }
        return this.courseCode.compareToIgnoreCase(other.courseCode);
    }

    @Override
    public int hashCode() {
        return courseCode == null ? 0 : courseCode.hashCode();
    }

    @Override
    public String toString() {
        return courseCode + " - " + courseName
                + " | " + creditHours + " credit hours"
                + " | Level " + getCourseLevel()
                + " | Dept: " + department.getCode();
    }
}
