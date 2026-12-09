package model;

import model.enums.StaffRole;

import java.util.ArrayList;

public class AcademicStaff extends User {

    private static final long serialVersionUID = 1L;

    private final Department department;
    private final ArrayList<StaffRole> roles;

    public AcademicStaff(String userId, String name, String phoneNumber, String password,
                         Department department, ArrayList<StaffRole> roles) {
        super(userId, name, phoneNumber, password);
        validate(department);
        this.department = department;
        this.roles = copyRoles(roles);
    }

    public AcademicStaff(String userId, String name, String phoneNumber, User.HashedPassword passwordHash,
                         Department department, ArrayList<StaffRole> roles) {
        super(userId, name, phoneNumber, passwordHash);
        validate(department);
        this.department = department;
        this.roles = copyRoles(roles);
    }

    private void validate(Department department) {
        if (!getUserId().matches("AS-\\d{3}")) {
            throw new IllegalArgumentException("Staff ID must look like AS-101 (AS- followed by 3 digits)");
        }
        if (department == null) {
            throw new IllegalArgumentException("Department must not be null");
        }
    }

    private static ArrayList<StaffRole> copyRoles(ArrayList<StaffRole> roles) {
        ArrayList<StaffRole> copy = new ArrayList<>();
        if (roles != null) {
            for (StaffRole role : roles) {
                if (role != null && !copy.contains(role)) {
                    copy.add(role);
                }
            }
        }
        return copy;
    }

    public Department getDepartment() {
        return department;
    }

    public ArrayList<StaffRole> getRoles() {
        return new ArrayList<>(roles);
    }

    public boolean hasRole(StaffRole role) {
        return roles.contains(role);
    }

    @Override
    public String toString() {
        return getName() + " [Staff, roles = " + roles + "]";
    }
}
