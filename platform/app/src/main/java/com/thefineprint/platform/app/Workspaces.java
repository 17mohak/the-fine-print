package com.thefineprint.platform.app;

import com.thefineprint.platform.identityaccess.WorkspaceId;
import com.thefineprint.platform.identityaccess.WorkspaceTokens;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/** The cookie that is the only key to a visitor's documents. It is set with the first upload, not on arrival. */
@Component
class Workspaces {

    private final WorkspaceTokens tokens;
    private final boolean secure;
    private final String name;
    private final Duration lifetime;

    Workspaces(WorkspaceTokens tokens, ServiceSettings settings) {
        this.tokens = tokens;
        this.secure = settings.secureCookies();
        this.name = settings.cookieName().isBlank() ? defaultName(secure) : settings.cookieName();
        this.lifetime = settings.workspaces().maximumTime();
    }

    /** With https, the __Host- prefix makes browsers refuse a cookie set by a sibling domain or over http. */
    private static String defaultName(boolean secure) {
        return secure ? "__Host-fineprint" : "fineprint";
    }

    Optional<WorkspaceId> current(HttpServletRequest request) {
        if (request.getCookies() != null) {
            for (Cookie cookie : request.getCookies()) {
                if (cookie.getName().equals(name)) {
                    return tokens.identify(cookie.getValue());
                }
            }
        }
        return Optional.empty();
    }

    /** A workspace that the visitor does not have yet. */
    record Fresh(String token, WorkspaceId id) {
    }

    Fresh create() {
        String token = tokens.issue();
        return new Fresh(token, tokens.identify(token).orElseThrow());
    }

    void give(Fresh workspace, HttpServletResponse response) {
        set(response, workspace.token(), lifetime);
    }

    void close(HttpServletResponse response) {
        set(response, "", Duration.ZERO);
    }

    private void set(HttpServletResponse response, String value, Duration age) {
        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(name, value).httpOnly(true).secure(secure)
                .sameSite("Strict").path("/").maxAge(age).build().toString());
    }
}
