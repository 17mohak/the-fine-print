package com.thefineprint.platform.modelgateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Runs against a stand-in server on this computer. No real provider has been called. */
class ChatCompletionsProviderTest {

    private HttpServer server;
    private final AtomicReference<String> received = new AtomicReference<>();
    private final AtomicReference<String> authorization = new AtomicReference<>();

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private ModelProvider provider(int status, String body) {
        server.createContext("/v1/chat/completions", exchange -> {
            received.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            byte[] answer = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Location", "http://localhost:1/elsewhere");
            exchange.sendResponseHeaders(status, answer.length);
            exchange.getResponseBody().write(answer);
            exchange.close();
        });
        return new ChatCompletionsProvider(new ChatCompletionsProvider.Settings("Stub",
                URI.create("http://localhost:" + server.getAddress().getPort() + "/v1/chat/completions"),
                "test-key", "test-model", Duration.ofSeconds(5), 100));
    }

    @Test
    void sendsTheRequestAndReturnsTheAnswer() throws ModelException {
        String answer = provider(200, "{\"choices\":[{\"message\":{\"content\":\"{}\"}}]}").complete("do", "बीमा");
        assertThat(answer).isEqualTo("{}");
        assertThat(received.get()).contains("\"model\":\"test-model\"", "\"role\":\"system\"", "बीमा");
        assertThat(authorization.get()).isEqualTo("Bearer test-key");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "401|{}|REFUSED", "429|{}|REFUSED", "302|{}|REFUSED", "503|{}|UNREACHABLE",
        "200|not json|INVALID_ANSWER", "200|{\"choices\":[]}|INVALID_ANSWER"})
    void namesTheReasonWithoutRepeatingTheAnswer(int status, String body, String reason) {
        ModelProvider provider = provider(status, body);
        assertThatThrownBy(() -> provider.complete("do", "text")).isInstanceOf(ModelException.class).hasMessage(reason);
    }

    @ParameterizedTest
    @ValueSource(strings = {"http://models.example/v1", "ftp://localhost/v1", "file:///etc/passwd"})
    void refusesAnAddressThatWouldSendDocumentsUnprotected(String address) {
        assertThatThrownBy(() -> new ChatCompletionsProvider.Settings("x", URI.create(address), "", "m",
                Duration.ofSeconds(1), 1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void neverPrintsTheCredential() {
        assertThat(new ChatCompletionsProvider.Settings("x", URI.create("https://m.example/v1"), "secret-value", "m",
                Duration.ofSeconds(1), 1).toString()).doesNotContain("secret-value");
    }
}
