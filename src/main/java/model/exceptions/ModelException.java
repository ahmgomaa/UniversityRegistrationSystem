package model.exceptions;

public class ModelException extends Exception {

    private static final long serialVersionUID = 1L;

    public ModelException() {
        super();
    }

    public ModelException(String message) {
        super(message);
    }
}
