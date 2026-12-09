package service;

import data.CourseRepository;
import data.SectionRepository;
import data.SemesterRepository;
import data.StudentRepository;
import model.AcademicStaff;
import model.Course;
import model.CourseSection;
import model.Department;
import model.Instructor;
import model.MeetingTime;
import model.RegistrationPeriod;
import model.Semester;
import model.enums.StaffRole;
import model.enums.Term;
import model.exceptions.UnauthorizedActionException;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

/**
 * Registrar-only administration service for courses, prerequisites, semesters, sections, and capacities.
 */
public class CatalogAdminService {

    private final CourseRepository courses;
    private final SemesterRepository semesters;
    private final SectionRepository sections;
    private final StudentRepository students;

    public CatalogAdminService(CourseRepository courses,
                               SemesterRepository semesters,
                               SectionRepository sections,
                               StudentRepository students) {
        this.courses = courses;
        this.semesters = semesters;
        this.sections = sections;
        this.students = students;
    }

    public Course createCourse(AcademicStaff registrar,
                               String courseCode,
                               String courseName,
                               int creditHours,
                               Department department,
                               ArrayList<Course> prerequisites) throws UnauthorizedActionException {
        requireRegistrar(registrar);
        String cleanCode = courseCode == null ? "" : courseCode.trim().toUpperCase();
        if (cleanCode.isEmpty()) {
            throw new IllegalArgumentException("Course code must not be empty");
        }
        if (courses.findById(cleanCode) != null) {
            throw new IllegalArgumentException("Course already exists: " + cleanCode);
        }
        if (prerequisites != null) {
            for (Course pre : prerequisites) {
                if (pre == null) {
                    throw new IllegalArgumentException("Prerequisite must not be null");
                }
                if (cleanCode.equals(pre.getCourseCode()) || reaches(pre, cleanCode, new HashSet<String>())) {
                    throw new IllegalArgumentException(
                            "Prerequisite cycle detected involving " + cleanCode + " and " + pre.getCourseCode());
                }
            }
        }
        Course course = new Course(cleanCode, courseName, creditHours, prerequisites, department);
        courses.add(course);
        return course;
    }

    public Semester createSemester(AcademicStaff registrar,
                                   String semesterId,
                                   Term term,
                                   int year,
                                   LocalDate startDate,
                                   LocalDate endDate,
                                   LocalDate withdrawalDeadline,
                                   LocalDate registrationStart,
                                   LocalDate registrationEnd) throws UnauthorizedActionException {
        requireRegistrar(registrar);
        String cleanId = semesterId == null ? "" : semesterId.trim().toUpperCase();
        if (semesters.findById(cleanId) != null) {
            throw new IllegalArgumentException("Semester ID already exists: " + cleanId);
        }
        for (Semester existing : semesters.findAll()) {
            if (existing.getTerm() == term && existing.getYear() == year) {
                throw new IllegalArgumentException("Semester already exists for " + term + " " + year);
            }
        }
        Semester semester = new Semester(cleanId, term, year, startDate, endDate, withdrawalDeadline,
                new RegistrationPeriod(registrationStart, registrationEnd));
        semesters.add(semester);
        return semester;
    }

    public CourseSection createSection(AcademicStaff registrar,
                                       String sectionId,
                                       Course course,
                                       Instructor instructor,
                                       Semester semester,
                                       String sectionNo,
                                       int capacity,
                                       ArrayList<MeetingTime> meetings) throws UnauthorizedActionException {
        requireRegistrar(registrar);
        if (capacity <= 0) {
            throw new IllegalArgumentException("Section capacity must be positive");
        }
        String cleanId = sectionId == null ? "" : sectionId.trim();
        if (sections.findById(cleanId) != null) {
            throw new IllegalArgumentException("Section ID already exists: " + cleanId);
        }
        String cleanNo = sectionNo == null ? "" : sectionNo.trim();
        if (course == null || instructor == null || semester == null) {
            throw new IllegalArgumentException("Course, instructor, and semester are required");
        }
        CourseSection candidate = new CourseSection(cleanId, course, instructor, semester, cleanNo, capacity, meetings);

        for (CourseSection existing : sections.findBySemester(semester)) {
            if (existing.getCourse().equals(course) && existing.getSectionNo().equalsIgnoreCase(cleanNo)) {
                throw new IllegalArgumentException("Section " + cleanNo + " already exists for "
                        + course.getCourseCode() + " in " + semester);
            }
            if (existing.getInstructor().equals(instructor) && existing.conflictsWith(candidate)) {
                throw new IllegalArgumentException("Instructor " + instructor.getName()
                        + " has a schedule conflict with " + existing.getSectionId());
            }
            for (MeetingTime em : existing.getMeetings()) {
                for (MeetingTime nm : candidate.getMeetings()) {
                    if (em.getRoom().equalsIgnoreCase(nm.getRoom()) && em.conflictsWith(nm)) {
                        throw new IllegalArgumentException("Room " + nm.getRoom()
                                + " is already booked by " + existing.getSectionId());
                    }
                }
            }
        }

        sections.add(candidate);
        return candidate;
    }

    public void updateSectionCapacity(AcademicStaff registrar,
                                      CourseSection section,
                                      int newCapacity) throws UnauthorizedActionException {
        requireRegistrar(registrar);
        if (section == null) {
            throw new IllegalArgumentException("Section must not be null");
        }
        if (newCapacity <= 0) {
            throw new IllegalArgumentException("Capacity must be positive");
        }
        int enrolled = students.countEnrolledLive(section);
        if (newCapacity < enrolled) {
            throw new IllegalArgumentException("Cannot reduce capacity below current enrolled count (" + enrolled + ")");
        }
        int previous = section.getCapacity();
        sections.updateCapacity(section, newCapacity);
    }

    private static boolean reaches(Course start, String targetCode, Set<String> visited) {
        if (!visited.add(start.getCourseCode())) {
            return false;
        }
        for (Course pre : start.getPrerequisites()) {
            if (targetCode.equals(pre.getCourseCode()) || reaches(pre, targetCode, visited)) {
                return true;
            }
        }
        return false;
    }

    private static void requireRegistrar(AcademicStaff actor) throws UnauthorizedActionException {
        if (actor == null || !actor.hasRole(StaffRole.REGISTRAR)) {
            throw new UnauthorizedActionException("Only a REGISTRAR can manage catalog or sections");
        }
    }
}
