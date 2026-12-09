package model.exceptions;

public class UnauthorizedActionException extends ModelException {

    private static final long serialVersionUID = 1L;

    public UnauthorizedActionException() {
        super();
    }

    public UnauthorizedActionException(String message) {
        super(message);
    }
}
