package com.thefineprint.platform.app;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Behind a host that serves the pages itself, changes the Host header and tells the visitor's address. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "fineprint.secure-cookies=true",
    "fineprint.cookie-name=__session",
    "fineprint.public-address=https://policy.example",
    "fineprint.hosted-by=Some Host in Mumbai",
    "fineprint.requests.uploads-per-ten-minutes=2",
    "fineprint.requests.address-header=Visitor-Address"})
class HostedServiceTest {

    @Value("${local.server.port}")
    private int port;

    @Test
    void theCookieHasTheNameTheHostPassesOn() throws Exception {
        var answer = upload("203.0.113.1", "https://policy.example", Visitor.sample("blank.pdf"));
        assertThat(answer.statusCode()).isEqualTo(202);
        assertThat(answer.headers().firstValue("Set-Cookie").orElseThrow())
                .startsWith("__session=").contains("Secure", "HttpOnly", "SameSite=Strict");
    }

    @Test
    void onlyThePublicAddressCountsAsThisSite() throws Exception {
        for (String other : new String[] {"https://evil.example", "http://127.0.0.1:" + port, "null",
            "https://policy.example.evil.example"}) {
            assertThat(upload("203.0.113.2", other, new byte[0]).statusCode()).as(other).isEqualTo(403);
        }
    }

    @Test
    void visitorsBehindTheHostAreCountedApart() throws Exception {
        for (int i = 0; i < 2; i++) {
            assertThat(upload("203.0.113.3", "https://policy.example", new byte[0]).statusCode()).isNotEqualTo(429);
        }
        assertThat(upload("203.0.113.3", "https://policy.example", new byte[0]).statusCode()).isEqualTo(429);
        assertThat(upload("203.0.113.4", "https://policy.example", new byte[0]).statusCode()).isNotEqualTo(429);
    }

    @Test
    void visitorsAreToldWhoseComputersTheseAre() throws Exception {
        JsonNode workspace = Visitor.json(new Visitor(port).get("/api/v1/workspace"));
        assertThat(workspace.path("hostedBy").asString()).isEqualTo("Some Host in Mumbai");
    }

    @Test
    void pagesServedByTheHostCarryTheSameSecurityHeaders() throws Exception {
        JsonNode published = JsonMapper.shared()
                .readTree(Files.readString(Path.of(System.getProperty("fineprint.hosting-headers"))));
        var own = new Visitor(port).get("/").headers();
        assertThat(published.size()).isGreaterThan(6);
        for (var header : published.properties()) {
            assertThat(own.firstValue(header.getKey())).as(header.getKey()).hasValue(header.getValue().asString());
        }
    }

    private HttpResponse<String> upload(String address, String origin, byte[] file) throws Exception {
        Visitor visitor = new Visitor(port);
        return visitor.send(visitor.request("/api/v1/documents").header("Visitor-Address", address)
                .header("Origin", origin).header("Content-Type", "application/pdf")
                .header("X-File-Name", UUID.randomUUID() + ".pdf")
                .POST(java.net.http.HttpRequest.BodyPublishers.ofByteArray(file)));
    }
}
