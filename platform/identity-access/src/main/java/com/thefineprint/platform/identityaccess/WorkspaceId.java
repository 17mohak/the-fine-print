package com.thefineprint.platform.identityaccess;

/**
 * Identifies one visitor's workspace. Every operation on a document takes it explicitly, so a document can never be
 * reached without saying on whose behalf (SECURITY_AND_PRIVACY 6.1).
 *
 * @param value hash of the workspace token
 */
public record WorkspaceId(String value) {

    /** Keeps the identifier out of logs that print objects. */
    @Override
    public String toString() {
        return "WorkspaceId[hidden]";
    }
}
