package com.thefineprint.platform.modelgateway;

/** A model request that produced nothing usable. The reason never contains document or answer text. */
public final class ModelException extends Exception {

    private static final long serialVersionUID = 1L;

    /** Why it failed. */
    public enum Reason {
        /** The provider could not be reached or did not answer in time. */
        UNREACHABLE,
        /** The provider refused the request, for example because of its credentials or a usage limit. */
        REFUSED,
        /** The answer did not have the required form. */
        INVALID_ANSWER
    }

    private final Reason reason;

    public ModelException(Reason reason) {
        super(reason.name());
        this.reason = reason;
    }

    public ModelException(Reason reason, Throwable cause) {
        super(reason.name(), cause);
        this.reason = reason;
    }

    public Reason reason() {
        return reason;
    }
}
