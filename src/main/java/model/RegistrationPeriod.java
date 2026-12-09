package model;

import java.io.Serializable;
import java.time.LocalDate;

public class RegistrationPeriod implements Serializable {

    private static final long serialVersionUID = 1L;

    private final LocalDate startDate;
    private final LocalDate endDate;

    public RegistrationPeriod(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException("Registration dates must not be null");
        }
        if (startDate.isAfter(endDate)) {
            throw new IllegalArgumentException("Registration start must not be after end");
        }
        this.startDate = startDate;
        this.endDate = endDate;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public boolean isOpen(LocalDate today) {
        if (today == null) {
            throw new IllegalArgumentException("Date must not be null");
        }
        return !today.isBefore(startDate) && !today.isAfter(endDate);
    }
    @Override
    public String toString() {
        return "Registration: " + startDate + " to " + endDate;
    }
}
