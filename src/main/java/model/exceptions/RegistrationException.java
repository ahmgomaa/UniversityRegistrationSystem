package model.exceptions;

import java.util.ArrayList;

public class RegistrationException extends Exception {

    private static final long serialVersionUID = 1L;

    private final ArrayList<String> errors;

    public RegistrationException() {
        super();
        this.errors = new ArrayList<String>();
    }

    public RegistrationException(String message) {
        super(message);
        this.errors = new ArrayList<String>();
        if (message != null && !message.trim().isEmpty()) {
            this.errors.add(message.trim());
        }
    }

    public RegistrationException(ArrayList<String> errors) {
        super(join(errors));
        this.errors = errors;
    }

    public ArrayList<String> getErrors() {
        return errors;
    }

    private static String join(ArrayList<String> errors) {
        StringBuffer text = new StringBuffer();
        for (int i = 0; i < errors.size(); i++) {
            if (i > 0) {
                text.append("; ");
            }
            text.append(errors.get(i));
        }
        return text.toString();
    }
}
