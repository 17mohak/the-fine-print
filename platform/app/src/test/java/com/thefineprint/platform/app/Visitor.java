package com.thefineprint.platform.app;

import java.io.IOException;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublisher;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** One person's browser: its own cookies, talking to the running service over HTTP. */
final class Visitor {

    private final int port;
    private final HttpClient client = HttpClient.newBuilder()
            .cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL)).build();

    Visitor(int port) {
        this.port = port;
    }

    static byte[] sample(String name) throws IOException {
        return Files.readAllBytes(Path.of(System.getProperty("fineprint.samples"), name));
    }

    HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).header("X-Fine-Print", "1");
    }

    HttpResponse<String> send(HttpRequest.Builder request) throws IOException, InterruptedException {
        return client.send(request.build(), BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    HttpResponse<byte[]> bytes(String path) throws IOException, InterruptedException {
        return client.send(request(path).build(), BodyHandlers.ofByteArray());
    }

    HttpResponse<String> get(String path) throws IOException, InterruptedException {
        return send(request(path));
    }

    HttpResponse<String> delete(String path) throws IOException, InterruptedException {
        return send(request(path).DELETE());
    }

    HttpResponse<String> post(String path, String json) throws IOException, InterruptedException {
        return send(request(path).header("Content-Type", "application/json").POST(BodyPublishers.ofString(json)));
    }

    HttpResponse<String> upload(String name, byte[] content) throws IOException, InterruptedException {
        BodyPublisher body = BodyPublishers.ofByteArray(content);
        return send(request("/api/v1/documents").header("Content-Type", "application/pdf")
                .header("X-File-Name", name).POST(body));
    }

    static JsonNode json(HttpResponse<String> response) {
        return JsonMapper.shared().readTree(response.body());
    }

    /** Uploads a sample, waits until it is ready or has failed, and returns its address. */
    String open(String sample) throws IOException, InterruptedException {
        JsonNode accepted = json(upload(sample, sample(sample)));
        String address = "/api/v1/documents/" + accepted.path("id").asString();
        for (int i = 0; i < 400; i++) {
            String stage = json(get(address)).path("stage").asString("");
            if (stage.equals("READY") || stage.equals("FAILED")) {
                return address;
            }
            Thread.sleep(100);
        }
        throw new IllegalStateException("the document was not processed in time");
    }
}
