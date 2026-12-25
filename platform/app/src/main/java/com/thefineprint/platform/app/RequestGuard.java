package com.thefineprint.platform.app;

import com.thefineprint.platform.app.ApiException.Problem;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerMapping;
import tools.jackson.databind.ObjectMapper;

/**
 * Runs before everything else: gives each request a number, sets the security headers, and turns away requests that
 * come from another site, are too frequent, or carry an unexpected body.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class RequestGuard extends OncePerRequestFilter {

    static final String REQUEST_ID = "requestId";
    /** Another site cannot add this header without this service's consent, which it never gives (no CORS). */
    static final String OWN_REQUEST = "X-Fine-Print";

    private static final Logger LOG = LoggerFactory.getLogger(RequestGuard.class);
    private static final Set<String> READING = Set.of("GET", "HEAD", "OPTIONS");
    private static final int MAX_JSON_BODY = 16 * 1024;
    private static final String CONTENT_POLICY = "default-src 'none'; script-src 'self'; style-src 'self'; "
            + "img-src 'self' blob: data:; font-src 'self'; connect-src 'self'; manifest-src 'self'; "
            + "form-action 'none'; base-uri 'none'; frame-ancestors 'none'";

    private final RequestLimits requests;
    private final RequestLimits uploads;
    private final boolean secure;
    private final String publicAddress;
    private final String addressHeader;
    private final ObjectMapper json;

    RequestGuard(ServiceSettings settings, Clock clock, ObjectMapper json) {
        this.requests = new RequestLimits(clock, Duration.ofMinutes(1), settings.requests().perMinute());
        this.uploads = new RequestLimits(clock, Duration.ofMinutes(10), settings.requests().uploadsPerTenMinutes());
        this.secure = settings.secureCookies();
        this.publicAddress = settings.publicAddress();
        this.addressHeader = settings.requests().addressHeader();
        this.json = json;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long started = System.nanoTime();
        String id = HexFormat.of().toHexDigits(ThreadLocalRandom.current().nextLong());
        MDC.put(REQUEST_ID, id);
        try {
            boolean api = request.getRequestURI().startsWith("/api/");
            headers(response, id, api);
            Problem refused = api ? refuse(request) : null;
            if (refused == null) {
                chain.doFilter(request, response);
            } else {
                response.setStatus(refused.status().value());
                response.setContentType("application/problem+json");
                response.getOutputStream().write(json.writeValueAsBytes(ApiErrors.describe(refused)));
            }
            if (api) {
                // The route, not the address: document numbers and words searched for stay out of the log.
                Object route = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
                LOG.info("request method={} route={} status={} milliseconds={}", request.getMethod(),
                        route == null ? "none" : route, response.getStatus(),
                        (System.nanoTime() - started) / 1_000_000);
            }
        } finally {
            MDC.clear();
        }
    }

    private void headers(HttpServletResponse response, String id, boolean api) {
        response.setHeader("X-Request-Id", id);
        response.setHeader("Content-Security-Policy", CONTENT_POLICY);
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("X-Frame-Options", "DENY");
        response.setHeader("Referrer-Policy", "no-referrer");
        response.setHeader("Permissions-Policy", "camera=(), microphone=(), geolocation=(), payment=(), usb=()");
        response.setHeader("Cross-Origin-Opener-Policy", "same-origin");
        response.setHeader("Cross-Origin-Resource-Policy", "same-origin");
        if (secure) {
            response.setHeader("Strict-Transport-Security", "max-age=31536000");
        }
        if (api) {
            response.setHeader("Cache-Control", "no-store");
        }
    }

    private Problem refuse(HttpServletRequest request) {
        String address = address(request);
        if (!requests.permit(address)) {
            return Problem.TOO_MANY_REQUESTS;
        }
        if (READING.contains(request.getMethod())) {
            return null;
        }
        if (request.getHeader(OWN_REQUEST) == null || !sameSite(request)) {
            return Problem.NOT_FROM_THIS_SITE;
        }
        boolean upload = request.getMethod().equals("POST") && request.getRequestURI().equals("/api/v1/documents");
        if (upload) {
            return uploads.permit(address) ? null : Problem.TOO_MANY_REQUESTS;
        }
        boolean unknownLength = request.getContentLengthLong() < 0 && request.getHeader("Transfer-Encoding") != null;
        return unknownLength || request.getContentLengthLong() > MAX_JSON_BODY ? Problem.BAD_REQUEST : null;
    }

    private String address(HttpServletRequest request) {
        String told = addressHeader.isBlank() ? null : request.getHeader(addressHeader);
        return told == null || told.isBlank() ? request.getRemoteAddr() : told.strip();
    }

    private boolean sameSite(HttpServletRequest request) {
        String fetchSite = request.getHeader("Sec-Fetch-Site");
        if (fetchSite != null && !fetchSite.equals("same-origin")) {
            return false;
        }
        String origin = request.getHeader("Origin");
        if (origin == null) {
            return true; // not sent by a browser page; the own-request header above was
        }
        if (!publicAddress.isBlank()) {
            return origin.equalsIgnoreCase(publicAddress);
        }
        try {
            return URI.create(origin).getRawAuthority() != null
                    && URI.create(origin).getRawAuthority().equalsIgnoreCase(request.getHeader("Host"));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
