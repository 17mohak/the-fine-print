package com.thefineprint.platform.app;

import static org.assertj.core.api.Assertions.assertThat;

import com.thefineprint.platform.documents.DocumentStore;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.yaml.snakeyaml.Yaml;
import tools.jackson.databind.JsonNode;

/** The whole service over HTTP with real PDFs and real worker processes. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "fineprint.uploads.max-file-size=1MB",
    "fineprint.requests.uploads-per-ten-minutes=1000",
    "fineprint.requests.per-minute=100000"})
@ExtendWith(OutputCaptureExtension.class)
class DocumentJourneyTest {

    static final class MovableClock extends Clock {
        private Duration ahead = Duration.ZERO;

        void forward(Duration time) {
            ahead = ahead.plus(time);
        }

        @Override
        public Instant instant() {
            return Instant.now().plus(ahead);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }

    @TestConfiguration
    static class Time {
        @Bean
        @Primary
        MovableClock movableClock() {
            return new MovableClock();
        }
    }

    @Value("${local.server.port}")
    private int port;
    @Autowired
    private MovableClock clock;
    @Autowired
    private DocumentStore<ProcessedDocument> store;
    @Autowired
    private RequestMappingHandlerMapping requestMappingHandlerMapping;

    private Visitor visitor;

    @BeforeEach
    void arrive() {
        visitor = new Visitor(port);
    }

    private static void assertProblem(HttpResponse<String> response, int status, String code) {
        assertThat(response.statusCode()).as(response.body()).isEqualTo(status);
        assertThat(response.headers().firstValue("Content-Type")).hasValue("application/problem+json");
        JsonNode body = Visitor.json(response);
        assertThat(body.path("code").asString()).isEqualTo(code);
        assertThat(body.path("traceId").asString()).isEqualTo(response.headers().firstValue("X-Request-Id").get());
        assertThat(body.path("title").asString()).isNotBlank();
        assertThat(body.path("detail").asString()).isNotBlank();
    }

    private static JsonNode finding(JsonNode report, String title) {
        for (JsonNode f : report.path("findings")) {
            if (f.path("title").asString().equals(title)) {
                return f;
            }
        }
        throw new AssertionError("no finding titled " + title);
    }

    @Test
    void aPolicyIsReadExaminedSearchedAndRemoved(CapturedOutput output) throws Exception {
        String document = visitor.open("health-policy.pdf");

        JsonNode content = Visitor.json(visitor.get(document + "/content"));
        String text = content.toString();
        assertThat(content.path("title").asString()).isEqualTo("Aarogya Select Health Insurance");
        assertThat(content.path("pages")).hasSize(5);
        assertThat(text).contains("Expenses related to the treatment of a Pre-existing Disease");

        JsonNode report = Visitor.json(visitor.get(document + "/analysis"));
        assertThat(report.path("kind").path("name").asString()).isEqualTo("Health insurance policy");
        JsonNode copay = finding(report, "Your share of each claim");
        assertThat(copay.path("evidence").path("quote").asString()).contains("co-payment of 20%");
        assertThat(copay.path("evidence").path("pageFrom").asInt()).isEqualTo(4);
        assertThat(copay.path("evidence").path("regions")).isNotEmpty();
        for (JsonNode f : report.path("findings")) {
            assertThat(f.path("evidence").path("verified").asBoolean()).isTrue();
        }
        assertThat(report.path("notFound").toString()).contains("Annexure B");
        assertThat(report.path("missing").toString()).contains("Your own figures");

        JsonNode search = Visitor.json(visitor.post(document + "/search", "{\"query\":\"GRACE period\"}"));
        assertThat(search.path("hits")).hasSizeGreaterThan(1);
        assertThat(search.path("hits").get(0).path("match").asString()).isEqualToIgnoringCase("grace period");

        JsonNode quote = Visitor.json(visitor.post(document + "/check-quote",
                "{\"quote\":\"“subject to a co-payment of 20% of the admissible claim amount”\"}"));
        assertThat(quote.path("outcome").asString()).isEqualTo("FOUND_ONCE");
        assertThat(Visitor.json(visitor.post(document + "/check-quote", "{\"quote\":\"a co-payment of 10%\"}"))
                .path("outcome").asString()).isEqualTo("NOT_FOUND");

        HttpResponse<byte[]> image = visitor.bytes(document + "/pages/2/image");
        assertThat(image.headers().firstValue("Content-Type")).hasValue("image/png");
        assertThat(image.body()).startsWith(0x89, 'P', 'N', 'G');
        assertProblem(visitor.get(document + "/pages/6/image"), 404, "NOT_FOUND");

        assertThat(visitor.delete(document).statusCode()).isEqualTo(204);
        for (String part : List.of("", "/content", "/analysis", "/pages/2/image")) {
            assertProblem(visitor.get(document + part), 404, "NOT_FOUND");
        }
        assertThat(output.getAll()).as("the log must not repeat the document or the search")
                .doesNotContain("Aarogya", "co-payment", "GRACE", "health-policy.pdf", document.substring(18));
    }

    @ParameterizedTest
    @CsvSource({"encrypted.pdf,ENCRYPTED", "damaged.pdf,MALFORMED"})
    void aFileThatCannotBeReadIsExplained(String file, String code) throws Exception {
        String document = visitor.open(file);
        JsonNode failure = Visitor.json(visitor.get(document)).path("failure");
        assertThat(failure.path("code").asString()).isEqualTo(code);
        assertThat(failure.path("detail").asString()).isNotBlank();
        assertProblem(visitor.get(document + "/analysis"), 422, code);
    }

    @Test
    void refusesWhatIsNotAnAcceptablePdf() throws Exception {
        assertProblem(visitor.upload("policy.pdf", new byte[0]), 400, "EMPTY");
        assertProblem(visitor.upload("policy.pdf", "<script>alert(1)</script>".getBytes()), 415, "NOT_A_PDF");
        byte[] large = new byte[1024 * 1024 + 1];
        System.arraycopy("%PDF-1.7".getBytes(), 0, large, 0, 8);
        assertProblem(visitor.upload("policy.pdf", large), 413, "TOO_LARGE");
        assertThat(visitor.upload("x.pdf", new byte[0]).headers().firstValue("Set-Cookie")).isEmpty();
    }

    @Test
    void scannedPagesAreReportedNotGuessed() throws Exception {
        String scanned = visitor.open("mixed-scan.pdf");
        JsonNode report = Visitor.json(visitor.get(scanned + "/analysis"));
        assertThat(report.path("unreadPages").toString()).isEqualTo("[2]");
        String blank = visitor.open("blank.pdf");
        JsonNode empty = Visitor.json(visitor.get(blank + "/content"));
        assertThat(empty.path("characters").asInt()).isZero();
        assertThat(Visitor.json(visitor.get(blank + "/analysis")).path("findings")).isEmpty();
    }

    @Test
    void anotherKindOfDocumentIsReadButNotInterpreted() throws Exception {
        String document = visitor.open("rental-agreement.pdf");
        JsonNode report = Visitor.json(visitor.get(document + "/analysis"));
        assertThat(report.path("kind").isNull()).isTrue();
        assertThat(report.path("findings")).isEmpty();
        assertThat(report.path("values").toString()).contains("Rs. 28,500", "1 April 2026");
    }

    @Test
    void hindiTextKeepsItsWords() throws Exception {
        String document = visitor.open("health-policy-hindi.pdf");
        JsonNode hits = Visitor.json(visitor.post(document + "/search", "{\"query\":\"छत्तीस (36) महीने\"}"))
                .path("hits");
        assertThat(hits).hasSize(1);
        assertThat(hits.get(0).path("place").path("pageFrom").asInt()).isEqualTo(1);
    }

    @Test
    void nobodyElseCanReachADocument() throws Exception {
        String document = visitor.open("rental-agreement.pdf");
        Visitor stranger = new Visitor(port);
        Visitor neighbour = new Visitor(port);
        neighbour.open("blank.pdf");
        for (Visitor other : List.of(stranger, neighbour)) {
            for (String part : List.of("", "/content", "/analysis", "/pages/1/image")) {
                assertProblem(other.get(document + part), 404, "NOT_FOUND");
            }
            assertProblem(other.post(document + "/search", "{\"query\":\"rent\"}"), 404, "NOT_FOUND");
            assertProblem(other.post(document + "/check-quote", "{\"quote\":\"rent\"}"), 404, "NOT_FOUND");
            assertProblem(other.delete(document), 404, "NOT_FOUND");
        }
        assertThat(Visitor.json(stranger.get("/api/v1/workspace")).path("documents")).isEmpty();
        assertThat(visitor.get(document).statusCode()).isEqualTo(200);
    }

    @Test
    void endingTheSessionErasesEverything() throws Exception {
        String document = visitor.open("rental-agreement.pdf");
        HttpResponse<String> ended = visitor.delete("/api/v1/workspace");
        assertThat(ended.statusCode()).isEqualTo(204);
        assertThat(ended.headers().firstValue("Set-Cookie").orElseThrow()).contains("Max-Age=0");
        assertProblem(visitor.get(document), 404, "NOT_FOUND");
    }

    @Test
    void anUnusedWorkspaceExpires() throws Exception {
        String document = visitor.open("rental-agreement.pdf");
        clock.forward(Duration.ofMinutes(31));
        assertProblem(visitor.get(document), 404, "NOT_FOUND");
        store.removeExpired();
        assertThat(store.bytesHeld()).isZero();
    }

    @Test
    void theCookieIsOutOfReachOfScriptsAndOtherSites() throws Exception {
        HttpResponse<String> response = visitor.upload("a.pdf", Visitor.sample("blank.pdf"));
        assertThat(response.headers().firstValue("Set-Cookie").orElseThrow())
                .contains("HttpOnly", "SameSite=Strict", "Path=/");
        assertThat(visitor.get("/api/v1/workspace").headers().firstValue("Set-Cookie")).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://evil.example", "null", "http://127.0.0.1:1"})
    void requestsFromAnotherSiteAreRefused(String origin) throws Exception {
        assertProblem(visitor.send(visitor.request("/api/v1/workspace").header("Origin", origin).DELETE()), 403,
                "NOT_FROM_THIS_SITE");
    }

    @Test
    void aFormOnAnotherSiteCannotUpload() throws Exception {
        assertProblem(visitor.send(HttpRequest.newBuilder(
                        visitor.request("/api/v1/documents").build().uri())
                .header("Content-Type", "text/plain").POST(BodyPublishers.ofByteArray(Visitor.sample("blank.pdf")))),
                403, "NOT_FROM_THIS_SITE");
    }

    @Test
    void malformedRequestsAreRefusedWithoutDetails() throws Exception {
        String document = visitor.open("rental-agreement.pdf");
        assertProblem(visitor.post(document + "/search", "{\"query\":"), 400, "BAD_REQUEST");
        assertProblem(visitor.post(document + "/search", "{\"query\":\"  \"}"), 400, "BAD_REQUEST");
        assertProblem(visitor.post(document + "/search", "{\"query\":\"" + "a".repeat(20_000) + "\"}"), 400,
                "BAD_REQUEST");
        assertProblem(visitor.post(document + "/model-review", "{\"consent\":true}"), 404, "MODEL_UNAVAILABLE");
        assertProblem(visitor.get(document + "/pages/one/image"), 400, "BAD_REQUEST");
    }

    @Test
    void everyResponseCarriesTheSecurityHeaders() throws Exception {
        for (String path : List.of("/api/v1/workspace", "/actuator/health", "/api/v1/documents/none")) {
            var headers = visitor.get(path).headers();
            assertThat(headers.firstValue("Content-Security-Policy").orElseThrow())
                    .contains("default-src 'none'", "script-src 'self';", "frame-ancestors 'none'")
                    .doesNotContain("unsafe");
            assertThat(headers.firstValue("X-Content-Type-Options")).hasValue("nosniff");
            assertThat(headers.firstValue("Referrer-Policy")).hasValue("no-referrer");
            assertThat(headers.firstValue("Access-Control-Allow-Origin")).isEmpty();
        }
        assertThat(visitor.get("/api/v1/workspace").headers().firstValue("Cache-Control")).hasValue("no-store");
    }

    @Test
    void theApiDescriptionMatchesTheApi() throws Exception {
        Set<String> served = new HashSet<>();
        requestMappingHandlerMapping.getHandlerMethods().forEach((mapping, method) -> {
            if (method.getBeanType() == DocumentController.class) {
                mapping.getPathPatternsCondition().getPatternValues().forEach(path ->
                        mapping.getMethodsCondition().getMethods().forEach(verb ->
                                served.add(verb + " " + path.replaceFirst("^/api/v1", ""))));
            }
        });
        Set<String> described = new HashSet<>();
        Map<String, Object> spec = new Yaml().load(
                Files.readString(Path.of(System.getProperty("fineprint.openapi"))));
        List<String> verbs = new ArrayList<>(List.of("get", "post", "delete", "put", "patch"));
        ((Map<?, ?>) spec.get("paths")).forEach((path, operations) -> ((Map<?, ?>) operations).keySet().stream()
                .map(String::valueOf).filter(verbs::contains)
                .forEach(verb -> described.add(verb.toUpperCase(Locale.ROOT) + " " + path)));
        assertThat(described).isEqualTo(served);
    }
}
