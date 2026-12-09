package model;

import java.io.Serializable;

public class Department implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String code;
    private final String name;

    public Department(String code, String name) {
        if (code == null || code.trim().isEmpty()) {
            throw new IllegalArgumentException("Department code must not be empty");
        }
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Department name must not be empty");
        }
        String cleanCode = code.trim().toUpperCase();
        String cleanName = name.trim();
        if (cleanCode.length() > 10) {
            throw new IllegalArgumentException("Department code must not exceed 10 characters");
        }
        if (cleanName.length() > 100) {
            throw new IllegalArgumentException("Department name must not exceed 100 characters");
        }
        this.code = cleanCode;
        this.name = cleanName;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj instanceof Department) {
            Department other = (Department) obj;
            return this.code.equals(other.code);
        }
        return false;
    }

    @Override
    public int hashCode() {
        return code == null ? 0 : code.hashCode();
    }

    @Override
    public String toString() {
        return code + " - " + name;
    }
}
