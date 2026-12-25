package com.thefineprint.platform.workerbroker;

/** A job that did not produce a usable result. The reason never contains document content. */
public final class WorkerException extends Exception {

    private static final long serialVersionUID = 1L;

    /** Why the job failed. */
    public enum Reason {
        /** A password is needed to open the file. */
        ENCRYPTED,
        /** The file's owner has switched off text extraction. */
        EXTRACTION_NOT_PERMITTED,
        /** The file is damaged or is not really a PDF. */
        MALFORMED,
        NO_PAGES,
        TOO_MANY_PAGES,
        TOO_MUCH_TEXT,
        /** The worker used more time or memory than it is allowed. */
        RESOURCE_LIMIT,
        /** All workers are busy. */
        BUSY,
        CANCELLED,
        /** The worker could not be started, or returned something invalid. */
        INTERNAL
    }

    private final Reason reason;

    public WorkerException(Reason reason) {
        super(reason.name());
        this.reason = reason;
    }

    public WorkerException(Reason reason, Throwable cause) {
        super(reason.name(), cause);
        this.reason = reason;
    }

    public Reason reason() {
        return reason;
    }
}
