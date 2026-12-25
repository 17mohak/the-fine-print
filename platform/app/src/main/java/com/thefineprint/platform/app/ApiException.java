package com.thefineprint.platform.app;

import org.springframework.http.HttpStatus;

/** A problem the person using the service should understand. Never carries document content. */
final class ApiException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final Problem problem;

    ApiException(Problem problem) {
        super(problem.name(), null, false, false);
        this.problem = problem;
    }

    Problem problem() {
        return problem;
    }

    /** Every problem, with the words shown to the reader: what happened, and what to do now. */
    enum Problem {
        EMPTY(HttpStatus.BAD_REQUEST, "This file is empty", "Choose the file again, or download a fresh copy."),
        TOO_LARGE(HttpStatus.CONTENT_TOO_LARGE, "This file is too large",
                "Try a smaller copy, or only the pages you need."),
        NOT_A_PDF(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "This is not a PDF",
                "The file's content is not a PDF, whatever its name says. Save or print the document as a PDF first."),
        WORKSPACE_FULL(HttpStatus.CONFLICT, "You already have the most documents we can hold for you",
                "Remove one, then add this one."),
        SERVICE_FULL(HttpStatus.SERVICE_UNAVAILABLE, "The service is busy",
                "Nothing was kept. Please try again in a few minutes."),
        UPLOAD_TOO_SLOW(HttpStatus.REQUEST_TIMEOUT, "The upload took too long",
                "Nothing was kept. Please try again on a better connection."),
        ENCRYPTED(HttpStatus.UNPROCESSABLE_CONTENT, "This PDF needs a password",
                "Open it with the password, save a copy without one, and add that copy. We never ask for passwords."),
        EXTRACTION_NOT_PERMITTED(HttpStatus.UNPROCESSABLE_CONTENT, "This PDF does not allow its text to be copied",
                "Its author has switched that off, and we respect it. Ask the sender for an ordinary copy."),
        MALFORMED(HttpStatus.UNPROCESSABLE_CONTENT, "This PDF is damaged",
                "It starts like a PDF but cannot be opened. Download it again, or ask for another copy."),
        NO_PAGES(HttpStatus.UNPROCESSABLE_CONTENT, "This PDF has no pages", "Ask the sender for another copy."),
        TOO_MANY_PAGES(HttpStatus.UNPROCESSABLE_CONTENT, "This PDF has too many pages",
                "Split it and add the part you need."),
        TOO_MUCH_TEXT(HttpStatus.UNPROCESSABLE_CONTENT, "This PDF has too much text",
                "Split it and add the part you need."),
        RESOURCE_LIMIT(HttpStatus.UNPROCESSABLE_CONTENT, "This PDF is too demanding to read",
                "It used more time or memory than we allow. Try a simpler copy, or fewer pages."),
        BUSY(HttpStatus.SERVICE_UNAVAILABLE, "The service is busy", "Please try again in a minute."),
        CANCELLED(HttpStatus.CONFLICT, "Reading was stopped", "Add the file again if you still want it read."),
        INTERNAL(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong on our side",
                "It is not your file's fault as far as we know. Please try again."),
        NOT_FOUND(HttpStatus.NOT_FOUND, "This document is not here",
                "It was removed, it expired, or it was opened in another browser. Add the file again to continue."),
        NOT_READY(HttpStatus.CONFLICT, "This document is still being read", "Please wait a moment."),
        BAD_REQUEST(HttpStatus.BAD_REQUEST, "The request was not understood", "Reload the page and try again."),
        NOT_FROM_THIS_SITE(HttpStatus.FORBIDDEN, "The request did not come from this site",
                "Reload the page and try again."),
        TOO_MANY_REQUESTS(HttpStatus.TOO_MANY_REQUESTS, "Too many requests", "Please wait a little, then try again."),
        MODEL_UNAVAILABLE(HttpStatus.NOT_FOUND, "Model review is not available here",
                "This service has no language model connected. Everything else works without one."),
        CONSENT_NEEDED(HttpStatus.BAD_REQUEST, "Your permission is needed",
                "Nothing is sent to a language model unless you agree for this document."),
        MODEL_FAILED(HttpStatus.BAD_GATEWAY, "The language model did not give a usable answer",
                "Your document and the findings you already have are unchanged.");

        private final HttpStatus status;
        private final String title;
        private final String detail;

        Problem(HttpStatus status, String title, String detail) {
            this.status = status;
            this.title = title;
            this.detail = detail;
        }

        HttpStatus status() {
            return status;
        }

        String title() {
            return title;
        }

        String detail() {
            return detail;
        }

        /** Unknown codes never reach the reader raw. */
        static Problem of(String code) {
            for (Problem problem : values()) {
                if (problem.name().equals(code)) {
                    return problem;
                }
            }
            return INTERNAL;
        }
    }
}
