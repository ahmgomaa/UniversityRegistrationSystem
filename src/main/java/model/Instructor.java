package model;

public class Instructor extends User {

    private static final long serialVersionUID = 1L;

    private final Department department;

    public Instructor(String userId, String name, String phoneNumber, String password,
                      Department department) {
        super(userId, name, phoneNumber, password);
        validate(department);
        this.department = department;
    }

    public Instructor(String userId, String name, String phoneNumber, User.HashedPassword passwordHash,
                      Department department) {
        super(userId, name, phoneNumber, passwordHash);
        validate(department);
        this.department = department;
    }

    private void validate(Department department) {
        if (!getUserId().matches("IN-\\d{3}")) {
            throw new IllegalArgumentException("Instructor ID must look like IN-101 (IN- followed by exactly 3 digits)");
        }
        if (department == null) {
            throw new IllegalArgumentException("Department must not be null");
        }
    }

    public Department getDepartment() {
        return department;
    }

    @Override
    public String toString() {
        return "Name = " + getName() + ", Department = " + department.getCode();
    }
}
