package model;

import java.io.Serializable;
import java.util.ArrayList;

public class CourseSection implements Serializable, Comparable<CourseSection> {

    private static final long serialVersionUID = 1L;

    private final String sectionId;
    private final Course course;
    private final Instructor instructor;
    private final Semester semester;
    private final String sectionNo;
    private int capacity;
    private final ArrayList<MeetingTime> meetings;

    public CourseSection(String sectionId, Course course, Instructor instructor,
                         Semester semester, String sectionNo, int capacity,
                         ArrayList<MeetingTime> meetings) {
        if (sectionId == null || sectionId.trim().isEmpty()) {
            throw new IllegalArgumentException("Section id must not be empty");
        }
        if (course == null || instructor == null || semester == null) {
            throw new IllegalArgumentException("Course, instructor and semester are required");
        }
        if (sectionNo == null || sectionNo.trim().isEmpty()) {
            throw new IllegalArgumentException("Section number must not be empty");
        }
        if (capacity < 0) {
            throw new IllegalArgumentException("Capacity must not be negative");
        }
        String cleanId = sectionId.trim();
        String cleanNo = sectionNo.trim();
        if (cleanId.length() > 30) {
            throw new IllegalArgumentException("Section ID must not exceed 30 characters");
        }
        if (cleanNo.length() > 5) {
            throw new IllegalArgumentException("Section number must not exceed 5 characters");
        }
        this.sectionId = cleanId;
        this.course = course;
        this.instructor = instructor;
        this.semester = semester;
        this.sectionNo = cleanNo;
        this.capacity = capacity;

        this.meetings = new ArrayList<>();
        if (meetings != null) {
            for (MeetingTime m : meetings) {
                if (m == null) {
                    throw new IllegalArgumentException("Meeting time must not be null");
                }
                this.meetings.add(m);
            }
        }
    }

    public String getSectionId() {
        return sectionId;
    }

    public Course getCourse() {
        return course;
    }

    public Instructor getInstructor() {
        return instructor;
    }

    public Semester getSemester() {
        return semester;
    }

    public String getSectionNo() {
        return sectionNo;
    }

    public int getCapacity() {
        return capacity;
    }

    public void updateCapacity(int newCapacity) {
        if (newCapacity <= 0) {
            throw new IllegalArgumentException("Capacity must be positive");
        }
        this.capacity = newCapacity;
    }

    public ArrayList<MeetingTime> getMeetings() {
        return new ArrayList<>(meetings);
    }

    public void addMeeting(MeetingTime meeting) {
        if (meeting == null) {
            throw new IllegalArgumentException("Meeting time must not be null");
        }
        meetings.add(meeting);
    }

    public boolean conflictsWith(CourseSection otherSection) {
        if (otherSection == null) {
            throw new IllegalArgumentException("Section cannot be null");
        }

        if (!semester.equals(otherSection.semester)) {
            return false;
        }
        for (MeetingTime mine : meetings) {
            for (MeetingTime theirs : otherSection.meetings) {
                if (mine.conflictsWith(theirs)) {
                    return true;
                }
            }
        }
        return false;
    }

    public boolean hasSeat(int enrolledCount) {
        if (enrolledCount < 0) {
            throw new IllegalArgumentException("Enrolled count cannot be negative");
        }

        return enrolledCount < capacity;
    }




    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj instanceof CourseSection) {
            CourseSection other = (CourseSection) obj;
            return this.sectionId.equals(other.sectionId);
        }
        return false;
    }

    @Override
    public int compareTo(CourseSection other) {
        if (other == null) {
            return 1;
        }
        int courseCmp = this.course.compareTo(other.course);
        if (courseCmp != 0) {
            return courseCmp;
        }
        return this.sectionNo.compareToIgnoreCase(other.sectionNo);
    }

    @Override
    public int hashCode() {
        return sectionId == null ? 0 : sectionId.hashCode();
    }

    @Override
    public String toString() {
        String text = course.getCourseCode() + "-" + sectionNo;
        for (MeetingTime m : meetings) {
            text += " | " + m;
        }
        return text;
    }
}
