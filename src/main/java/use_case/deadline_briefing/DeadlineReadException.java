package use_case.deadline_briefing;

public final class DeadlineReadException extends Exception {
    public enum Code { INVALID_INPUT, PERMISSION_DENIED, ASSIGNMENTS_UNAVAILABLE, INVALID_RESPONSE }

    private final Code code;

    public DeadlineReadException(Code code) {
        super(code.name());
        this.code = code;
    }

    public Code getCode() {
        return code;
    }
}
