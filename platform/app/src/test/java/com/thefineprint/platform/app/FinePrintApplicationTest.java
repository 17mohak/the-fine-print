package com.thefineprint.platform.app;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;

/** Operation: health, request limits, secure cookies, and the optional model review against a stand-in server. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "fineprint.secure-cookies=true",
    "fineprint.requests.uploads-per-ten-minutes=3"})
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class FinePrintApplicationTest {

    private static final AtomicReference<String> SENT = new AtomicReference<>("");
    private static HttpServer provider;

    @DynamicPropertySource
    static void model(DynamicPropertyRegistry registry) throws Exception {
        provider = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        provider.createContext("/", exchange -> {
            SENT.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] answer = """
                    {"choices":[{"message":{"content":"{\\"findings\\":[\
                    {\\"category\\":\\"DEADLINE\\",\\"title\\":\\"Pay on time\\",\\"explanation\\":\\"The fee has a date.\\",\
                    \\"quote\\":\\"on or before the 5th day of each month\\",\\"clause\\":\\"c3\\"},\
                    {\\"category\\":\\"DEADLINE\\",\\"title\\":\\"Invented\\",\\"explanation\\":\\"Not there.\\",\
                    \\"quote\\":\\"on or before the 9th day of each month\\",\\"clause\\":\\"c3\\"}]}"}}]}"""
                    .getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, answer.length);
            exchange.getResponseBody().write(answer);
            exchange.close();
        });
        provider.start();
        registry.add("fineprint.model.endpoint", () -> "http://localhost:" + provider.getAddress().getPort() + "/v1");
        registry.add("fineprint.model.name", () -> "stand-in");
        registry.add("fineprint.model.provider", () -> "Stand-in provider");
    }

    @AfterAll
    static void stopProvider() {
        provider.stop(0);
    }

    @Value("${local.server.port}")
    private int port;

    @Test
    void healthReportsUpWithoutDetails() throws Exception {
        Visitor visitor = new Visitor(port);
        for (String path : new String[] {"/actuator/health", "/actuator/health/readiness", "/actuator/health/liveness"}) {
            var response = visitor.get(path);
            assertThat(response.statusCode()).as(path).isEqualTo(200);
            assertThat(response.body()).contains("\"status\":\"UP\"").doesNotContain("details", "diskSpace");
        }
        assertThat(visitor.get("/actuator/env").statusCode()).isEqualTo(404);
        assertThat(visitor.get("/actuator").body()).doesNotContain("\"env\"", "\"beans\"", "\"configprops\"");
    }

    @Test
    void aModelIsAskedOnlyWithConsentAndItsQuotationsAreChecked() throws Exception {
        // The secure cookie is not returned over plain http, so this test sends it by hand.
        Visitor visitor = new Visitor(port);
        var uploaded = visitor.upload("rent.pdf", Visitor.sample("rental-agreement.pdf"));
        String setCookie = uploaded.headers().firstValue("Set-Cookie").orElseThrow();
        assertThat(setCookie).startsWith("__Host-fineprint=").contains("Secure", "HttpOnly");
        String cookie = setCookie.substring(0, setCookie.indexOf(';'));
        String document = "/api/v1/documents/" + Visitor.json(uploaded).path("id").asString();
        for (int i = 0; i < 300; i++) {
            if (Visitor.json(visitor.send(visitor.request(document).header("Cookie", cookie))).path("stage")
                    .asString().equals("READY")) {
                break;
            }
            Thread.sleep(100);
        }
        assertThat(ask(visitor, document, cookie, false).statusCode()).isEqualTo(400);
        assertThat(SENT.get()).isEmpty();

        JsonNode report = Visitor.json(ask(visitor, document, cookie, true));
        assertThat(SENT.get()).contains("licence fee");
        assertThat(report.path("findings")).hasSize(1);
        assertThat(report.path("findings").get(0).path("origin").asString()).isEqualTo("MODEL");
        assertThat(report.path("refused").asInt()).isEqualTo(1);
        assertThat(report.path("model").path("provider").asString()).isEqualTo("Stand-in provider");
    }

    private static HttpResponse<String> ask(Visitor visitor, String document, String cookie,
            boolean consent) throws Exception {
        return visitor.send(visitor.request(document + "/model-review").header("Cookie", cookie)
                .header("Content-Type", "application/json")
                .POST(BodyPublishers.ofString("{\"consent\":" + consent + "}")));
    }

    @Test
    @Order(Integer.MAX_VALUE) // uses up the allowance of this address
    void uploadsAreLimitedPerVisitor() throws Exception {
        Visitor visitor = new Visitor(port);
        int status = 0;
        for (int i = 0; i < 4; i++) {
            status = visitor.upload("x.pdf", new byte[0]).statusCode();
        }
        assertThat(status).isEqualTo(429);
    }

    @Test
    void ipv6VisitorsAreCountedByNetwork() {
        assertThat(RequestLimits.network("2001:db8:1:2:3:4:5:6")).isEqualTo(RequestLimits.network("2001:db8:1:2:9:9:9:9"));
        assertThat(RequestLimits.network("203.0.113.7")).isNotEqualTo(RequestLimits.network("203.0.113.8"));
    }
}
