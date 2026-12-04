package model;
public abstract class User {

    private final String userId; //done
    private String name;
    private String email;
    private String passwordHash;
    private String phoneNumber;

    //new user
    public User(String userId, String name, String phoneNumber, String password) {
        this.userId = validateUserId(userId);
        setName(name);
        setPhoneNumber(phoneNumber);
        setEmail(this.userId + "@asu.com");
        this.passwordHash = hash(password);
    }

    //login
    protected User(String userId, String name, String phoneNumber, HashedPassword passwordHash) {
        this.userId = validateUserId(userId);
        setName(name);
        setEmail(this.userId + "@asu.com");
        setPhoneNumber(phoneNumber);
        if (passwordHash == null) throw new IllegalArgumentException("Password hash must not be null");
        this.passwordHash = passwordHash.getValue();
    }

    private static String validateUserId(String userId) {
        if (userId == null || userId.trim().isEmpty()) {
            throw new IllegalArgumentException("User ID must not be empty");
        }
        return userId.trim();
    }

    public static final class HashedPassword {

        private final String value; //شايل الباس المتشفر

        private HashedPassword(String value) {
            if (value == null || value.trim().isEmpty()) {
                throw new IllegalArgumentException("Password hash must not be empty");
            }
            this.value = value.trim();
        }

        public static HashedPassword of(String storedHash) {
            return new HashedPassword(storedHash);
        }

        public String getValue() {
            return value;
        }
    }

    //format only
    private static void checkPassword(String password) {
        if (password == null || password.length() != 4) {
            throw new IllegalArgumentException("Password must be exactly 4 digits");
        }
        for (int i = 0; i < password.length(); i++) {
            if (!Character.isDigit(password.charAt(i))) {
                throw new IllegalArgumentException("Password must be exactly 4 digits");
            }
        }
    }

    //hash pass
    public static String hash(String password) {
        checkPassword(password);
        return "" + (Integer.parseInt(password) * 7 + 3);
    }

    public String getUserId() {
        return userId;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }


    public void setName(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Name must not be empty");
        }
        this.name = name.trim();
    }


    public void setEmail(String email) {
        if (email == null || email.trim().isEmpty()) {
            throw new IllegalArgumentException("Email must not be empty");
        }
        String cleanEmail = email.trim();
        int atIndex = cleanEmail.indexOf('@');
        int dotIndex = cleanEmail.lastIndexOf('.');

        if (atIndex <= 0 || atIndex != cleanEmail.lastIndexOf('@')
                || dotIndex <= atIndex + 1 || dotIndex == cleanEmail.length() - 1
                || cleanEmail.contains(" ") || cleanEmail.contains("..")) {
            throw new IllegalArgumentException("Invalid email format");
        }
        this.email = cleanEmail;
    }


    public void setPhoneNumber(String phoneNumber) {
        if (phoneNumber == null || phoneNumber.trim().isEmpty()) {
            throw new IllegalArgumentException("Phone number must not be empty");
        }
        String cleanPhone = phoneNumber.trim();
        if (cleanPhone.length() < 7 || cleanPhone.length() > 15) {
            throw new IllegalArgumentException("Phone number must be between 7 and 15 digits");
        }
        for (int i = 0; i < cleanPhone.length(); i++) {
            if (!Character.isDigit(cleanPhone.charAt(i))) {
                throw new IllegalArgumentException("Phone number must contain digits only");
            }
        }
        this.phoneNumber = cleanPhone;
    }

    //Authentication
    public boolean verifyPassword(String password) {
        if (password == null|| !isValidPasswordFormat(password)) {
            return false;
        }
        return passwordHash.equals(hash(password));
    }
    private static boolean isValidPasswordFormat(String password) {
        if (password.length() != 4) {
            return false;
        }
        for (int i = 0; i < password.length(); i++) {
            if (!Character.isDigit(password.charAt(i))) {
                return false;
            }
        }
        return true;
    }



    public void changePassword(String oldPassword, String newPassword) {
        if (!verifyPassword(oldPassword)) {
            throw new IllegalArgumentException("Current password is incorrect");
        }
        this.passwordHash = hash(newPassword);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj instanceof User) {
            User other = (User) obj;
            return this.userId.equals(other.userId);
        }
        return false;
    }

    @Override
    public String toString() {
        return "[id = " + userId + " , name = " + name + "]";
    }
}















