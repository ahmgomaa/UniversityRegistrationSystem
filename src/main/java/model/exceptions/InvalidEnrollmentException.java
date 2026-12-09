package model.exceptions;

public class InvalidEnrollmentException extends ModelException {

    private static final long serialVersionUID = 1L;

    public InvalidEnrollmentException() {
        super();
    }

    public InvalidEnrollmentException(String message) {
        super(message);
    }
}
