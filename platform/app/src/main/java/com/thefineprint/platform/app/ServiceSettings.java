package com.thefineprint.platform.app;

import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

/**
 * Everything an operator can set. Defaults and explanations are in {@code application.yaml}.
 *
 * @param secureCookies true whenever the service is reached over https
 * @param cookieName empty for the default; some hosts pass on only a cookie with a certain name
 * @param publicAddress for example https://policy.example, when a host in front changes the Host header; else empty
 * @param hostedBy who runs the computers this service is on, told to visitors; empty says nothing
 */
@ConfigurationProperties("fineprint")
public record ServiceSettings(boolean secureCookies, String cookieName, String publicAddress, String hostedBy,
        Uploads uploads, Workspaces workspaces, Worker worker, Ocr ocr, Requests requests, Model model) {

    public record Uploads(DataSize maxFileSize, int maxPages, int maxCharacters, int concurrent, Duration timeLimit) {
    }

    public record Workspaces(int maxDocuments, DataSize maxTotalSize, Duration idleTime, Duration maximumTime) {
    }

    /** @param libraries folder with the document worker's JAR files */
    public record Worker(String libraries, int heapMegabytes, int concurrency, int queue, Duration extractTimeout,
            Duration renderTimeout, int pageImageDpi) {
    }

    /** @param executable path of the Tesseract program; empty switches recognition of scans off */
    public record Ocr(String executable, String languages, int maxPages, Duration timeLimit) {
    }

    /**
     * Per visitor address.
     *
     * @param addressHeader header in which the host in front puts the visitor's address; empty uses the connection
     */
    public record Requests(int perMinute, int uploadsPerTenMinutes, String addressHeader) {
    }

    /** @param endpoint empty switches the optional model review off */
    public record Model(String endpoint, String apiKey, String name, String provider, Duration timeout,
            int maxDocumentCharacters, int maxOutputTokens) {

        public boolean configured() {
            return !endpoint.isBlank();
        }

        URI address() {
            return URI.create(endpoint);
        }

        /** Keeps the credential out of logs. */
        @Override
        public String toString() {
            return "Model[configured=" + configured() + "]";
        }
    }
}
