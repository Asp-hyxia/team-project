package use_case.academic_analysis;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Objects;

/** Keeps an all-day due date distinct from an exact deadline. */
public final class AcademicDueDate {
    public final LocalDate date;
    public final OffsetDateTime dateTime;

    private AcademicDueDate(LocalDate date, OffsetDateTime dateTime) {
        this.date = date;
        this.dateTime = dateTime;
    }

    public static AcademicDueDate on(LocalDate date) {
        return new AcademicDueDate(Objects.requireNonNull(date), null);
    }

    public static AcademicDueDate at(OffsetDateTime dateTime) {
        return new AcademicDueDate(dateTime.toLocalDate(), dateTime);
    }

    public LocalDate dateIn(ZoneId zone) {
        return dateTime == null ? date : dateTime.atZoneSameInstant(zone).toLocalDate();
    }

    @Override
    public String toString() {
        return dateTime == null ? date.toString() : dateTime.toString();
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof AcademicDueDate)) {
            return false;
        }
        final AcademicDueDate due = (AcademicDueDate) other;
        if (dateTime == null || due.dateTime == null) {
            return dateTime == null && due.dateTime == null && date.equals(due.date);
        }
        return dateTime.isEqual(due.dateTime);
    }

    @Override
    public int hashCode() {
        return dateTime == null ? date.hashCode() : dateTime.toInstant().hashCode();
    }
}
