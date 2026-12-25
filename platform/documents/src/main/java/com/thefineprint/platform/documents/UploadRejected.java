package com.thefineprint.platform.documents;

/** An upload that was refused before any processing. */
public final class UploadRejected extends Exception {

    private static final long serialVersionUID = 1L;

    /** Why it was refused. */
    public enum Reason {
        EMPTY,
        TOO_LARGE,
        NOT_A_PDF,
        /** This workspace already holds as many documents as it may. */
        WORKSPACE_FULL,
        /** The service holds as much as it can right now. */
        SERVICE_FULL
    }

    private final Reason reason;

    public UploadRejected(Reason reason) {
        super(reason.name());
        this.reason = reason;
    }

    public Reason reason() {
        return reason;
    }
}
