package com.thefineprint.docworker;

/** A document that cannot be processed, with a code the platform understands. Carries no document content. */
final class WorkerFailure extends Exception {

    private static final long serialVersionUID = 1L;

    /** Reasons reported to the platform. */
    enum Code {
        ENCRYPTED,
        EXTRACTION_NOT_PERMITTED,
        MALFORMED,
        NO_PAGES,
        TOO_MANY_PAGES,
        TOO_MUCH_TEXT,
        BAD_REQUEST
    }

    private final Code code;

    WorkerFailure(Code code) {
        super(code.name());
        this.code = code;
    }

    Code code() {
        return code;
    }
}
