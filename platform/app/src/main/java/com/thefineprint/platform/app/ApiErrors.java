package com.thefineprint.platform.app;

import com.thefineprint.platform.app.ApiException.Problem;
import java.net.URI;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Turns every failure of the API into an RFC 9457 problem document with a request number and no document content. */
@RestControllerAdvice(basePackageClasses = ApiErrors.class)
class ApiErrors {

    private static final Logger LOG = LoggerFactory.getLogger(ApiErrors.class);

    static ProblemDetail describe(Problem problem) {
        ProblemDetail body = ProblemDetail.forStatusAndDetail(problem.status(), problem.detail());
        body.setType(URI.create("urn:fineprint:" + problem.name().toLowerCase(Locale.ROOT).replace('_', '-')));
        body.setTitle(problem.title());
        body.setProperty("code", problem.name());
        body.setProperty("traceId", MDC.get(RequestGuard.REQUEST_ID));
        return body;
    }

    private static ResponseEntity<ProblemDetail> respond(Problem problem) {
        return ResponseEntity.status(problem.status()).contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(describe(problem));
    }

    @ExceptionHandler
    ResponseEntity<ProblemDetail> known(ApiException e) {
        return respond(e.problem());
    }

    @ExceptionHandler
    ResponseEntity<ProblemDetail> unexpected(Exception e) {
        if (e instanceof ErrorResponse response && response.getStatusCode().is4xxClientError()
                || e instanceof HttpMessageNotReadableException || e instanceof TypeMismatchException) {
            return respond(Problem.BAD_REQUEST);
        }
        // Only the type and place: a message may quote the document.
        LOG.error("request failed type={} at={}", e.getClass().getName(),
                e.getStackTrace().length == 0 ? "unknown" : e.getStackTrace()[0]);
        return respond(Problem.INTERNAL);
    }
}
