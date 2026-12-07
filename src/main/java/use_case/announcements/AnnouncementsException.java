package use_case.announcements;

/** Stable announcement-listing failures, independent of Canvas transport details. */
public final class AnnouncementsException extends Exception {
    public enum Code {
        INVALID_INPUT, PERMISSION_DENIED, ANNOUNCEMENTS_UNAVAILABLE, INVALID_RESPONSE,
        SERVICE_BUSY, UNEXPECTED_FAILURE
    }

    private final Code code;

    public AnnouncementsException(Code code) {
        super(code.name());
        this.code = code;
    }

    public Code getCode() {
        return code;
    }
}
