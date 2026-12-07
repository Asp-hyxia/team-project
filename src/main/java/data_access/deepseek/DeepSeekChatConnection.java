package data_access.deepseek;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.time.Duration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

/** Shared DeepSeek Chat Completions request settings for text and structured output. */
final class DeepSeekChatConnection {
    static final URI ENDPOINT = URI.create("https://api.deepseek.com/chat/completions");
    static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(45);
    private static final String DEFAULT_MODEL = "deepseek-flash";

    private final String apiKey;
    private final String model;
    private final URI endpoint;

    DeepSeekChatConnection(String apiKey, String model, URI endpoint) {
        this.apiKey = apiKey.strip();
        this.model = model == null || model.isBlank() ? DEFAULT_MODEL : model.strip();
        this.endpoint = endpoint;
    }

    static boolean validKey(String apiKey) {
        return apiKey != null && apiKey.strip().matches("[!-~]+");
    }

    static HttpClient newHttpClient() {
        return HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    }

    ObjectNode body(ObjectMapper json, boolean stream) {
        final ObjectNode body = json.createObjectNode();
        body.put("model", model);
        body.put("stream", stream);
        body.putObject("thinking").put("type", "disabled");
        return body;
    }

    HttpRequest request(ObjectNode body) {
        final String accept = body.path("stream").asBoolean() ? "text/event-stream" : "application/json";
        return HttpRequest.newBuilder(endpoint)
                .timeout(REQUEST_TIMEOUT)
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .header("Accept", accept)
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                .build();
    }
}
