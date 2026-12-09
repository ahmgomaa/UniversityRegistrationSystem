package model;

import java.util.Comparator;

public class StudentNameComparator implements Comparator<Student> {

    @Override
    public int compare(Student s1, Student s2) {
        int nameCmp = s1.getName().compareToIgnoreCase(s2.getName());
        if (nameCmp != 0) {
            return nameCmp;
        }
        return s1.getUserId().compareToIgnoreCase(s2.getUserId());
    }
}
