package use_case.academic_analysis;

/** Failure from a shared academic AI operation. */
public final class AcademicAnalysisException extends Exception {
    public enum Code { INVALID_INPUT, MODEL_UNAVAILABLE, INVALID_RESPONSE }

    private final Code code;

    public AcademicAnalysisException(Code code) {
        super(code.name());
        this.code = code;
    }

    public Code getCode() {
        return code;
    }
}
