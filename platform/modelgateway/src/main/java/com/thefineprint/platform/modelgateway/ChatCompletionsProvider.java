package com.thefineprint.platform.modelgateway;

import com.thefineprint.platform.modelgateway.ModelException.Reason;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Set;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Speaks the widely implemented "chat completions" JSON format, which hosted services and local model servers offer.
 * The address comes from the operator's configuration, never from a request or a document.
 */
public final class ChatCompletionsProvider implements ModelProvider {

    private static final int MAX_ANSWER_BYTES = 512 * 1024;
    private static final Set<String> LOOPBACK = Set.of("localhost", "127.0.0.1", "[::1]");

    /**
     * @param endpoint full address of the completions operation
     * @param apiKey bearer credential; may be empty for a local server
     */
    public record Settings(String displayName, URI endpoint, String apiKey, String model, Duration timeout,
            int maxOutputTokens) {

        public Settings {
            boolean secure = "https".equals(endpoint.getScheme());
            boolean local = "http".equals(endpoint.getScheme()) && LOOPBACK.contains(endpoint.getHost());
            if (!secure && !local) {
                throw new IllegalArgumentException("the model endpoint must use https, or http on this computer");
            }
            if (model.isBlank() || displayName.isBlank()) {
                throw new IllegalArgumentException("a model and a provider name are required");
            }
        }

        /** Keeps the credential out of logs. */
        @Override
        public String toString() {
            return "Settings[" + displayName + ", " + model + "]";
        }
    }

    private final Settings settings;
    private final HttpClient client;
    private final ObjectMapper json = JsonMapper.shared();

    public ChatCompletionsProvider(Settings settings) {
        this.settings = settings;
        this.client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER)
                .connectTimeout(Duration.ofSeconds(10)).build();
    }

    @Override
    public String displayName() {
        return settings.displayName();
    }

    @Override
    public String complete(String instructions, String material) throws ModelException {
        ObjectNode body = json.createObjectNode();
        body.put("model", settings.model());
        body.put("temperature", 0);
        body.put("max_tokens", settings.maxOutputTokens());
        body.putObject("response_format").put("type", "json_object");
        var messages = body.putArray("messages");
        messages.addObject().put("role", "system").put("content", instructions);
        messages.addObject().put("role", "user").put("content", material);
        HttpRequest.Builder request = HttpRequest.newBuilder(settings.endpoint()).timeout(settings.timeout())
                .header("Content-Type", "application/json").header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()));
        if (!settings.apiKey().isBlank()) {
            request.header("Authorization", "Bearer " + settings.apiKey());
        }
        try {
            HttpResponse<InputStream> response =
                    client.send(request.build(), HttpResponse.BodyHandlers.ofInputStream());
            byte[] answer;
            try (InputStream in = response.body()) {
                answer = in.readNBytes(MAX_ANSWER_BYTES + 1);
            }
            if (response.statusCode() != 200) {
                throw new ModelException(response.statusCode() >= 500 ? Reason.UNREACHABLE : Reason.REFUSED);
            }
            if (answer.length > MAX_ANSWER_BYTES) {
                throw new ModelException(Reason.INVALID_ANSWER);
            }
            String content = json.readTree(new String(answer, StandardCharsets.UTF_8))
                    .path("choices").path(0).path("message").path("content").asString("");
            if (content.isBlank()) {
                throw new ModelException(Reason.INVALID_ANSWER);
            }
            return content;
        } catch (JacksonException e) {
            throw new ModelException(Reason.INVALID_ANSWER, e);
        } catch (IOException e) {
            throw new ModelException(Reason.UNREACHABLE, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ModelException(Reason.UNREACHABLE, e);
        }
    }
}
