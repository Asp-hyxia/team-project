package data_access.gemini;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpTimeoutException;
import java.util.concurrent.ThreadLocalRandom;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import use_case.ask_page.AgentGateway;
import use_case.ask_page.AskPageException;
import use_case.ask_page.PageContent;
import use_case.question_answering.AnswerPrompt;
import use_case.question_answering.CourseQuestionException;
import use_case.question_answering.QuestionModelGateway;

/** Gemini generateContent adapter for selected-page Q&A. */
public final class GeminiAgentGateway implements AgentGateway, QuestionModelGateway {
    public static final String DEFAULT_MODEL = "gemini-3.1-flash-lite";
    private final String apiKey;
    private final URI endpoint;
    private final HttpClient client;
    private final boolean retryEnabled;
    private final ObjectMapper json = new ObjectMapper();

    public GeminiAgentGateway(String apiKey, String model) throws AskPageException {
        this(apiKey, model, URI.create("https://generativelanguage.googleapis.com/"),
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
                        .followRedirects(HttpClient.Redirect.NEVER).build(), true);
    }

    // Package-private endpoint injection is used by local HTTP fixture tests.
    GeminiAgentGateway(String apiKey, String model, URI base, HttpClient client) throws AskPageException {
        this(apiKey, model, base, client, false);
    }

    GeminiAgentGateway(String apiKey, String model, URI base, HttpClient client,
            boolean retryEnabled) throws AskPageException {
        this.retryEnabled = retryEnabled;
        if (apiKey == null || apiKey.isBlank() || model == null || model.isBlank()) {
            throw new AskPageException(AskPageException.Code.PROVIDER_NOT_CONFIGURED);
        }
        if (!model.matches("[A-Za-z0-9._-]+") || apiKey.contains("\r") || apiKey.contains("\n")) {
            throw new AskPageException(AskPageException.Code.INVALID_INPUT);
        }
        this.apiKey = apiKey;
        this.endpoint = base.resolve("v1beta/models/" + model + ":generateContent");
        this.client = client;
    }

    /** Reads local configuration without storing or logging credentials. */
    public static GeminiAgentGateway fromEnvironment() throws AskPageException {
        String model = System.getenv("GEMINI_MODEL");
        if (model == null || model.isBlank()) { model = DEFAULT_MODEL; }
        return new GeminiAgentGateway(System.getenv("GEMINI_API_KEY"), model);
    }

    @Override
    public String answer(String question, PageContent page) throws AskPageException {
        if (question == null || question.isBlank() || page == null) {
            throw new AskPageException(AskPageException.Code.INVALID_INPUT);
        }
        return generate(new AnswerPrompt(question, List.of(page.title + "\n" + page.text)));
    }

    @Override
    public String answer(AnswerPrompt prompt) throws CourseQuestionException {
        if (prompt == null) { throw new CourseQuestionException(CourseQuestionException.Code.INVALID_INPUT); }
        try {
            return generate(prompt);
        } catch (AskPageException failure) {
            CourseQuestionException.Code code = failure.getCode() == AskPageException.Code.INVALID_RESPONSE
                    ? CourseQuestionException.Code.INVALID_RESPONSE : CourseQuestionException.Code.MODEL_UNAVAILABLE;
            throw new CourseQuestionException(code);
        }
    }

    private String generate(AnswerPrompt prompt) throws AskPageException {
        List<Map<String, String>> parts = prompt.getUserParts().stream()
                .map(text -> Map.of("text", text))
                .collect(Collectors.toList());
        List<Map<String, Object>> history = new ArrayList<>();
        for (AnswerPrompt.Turn turn : prompt.getHistory()) {
            history.add(Map.of("role", "user", "parts", List.of(Map.of("text", turn.question))));
            history.add(Map.of("role", "model", "parts", List.of(Map.of("text", turn.answer))));
        }
        history.add(Map.of("role", "user", "parts", parts));
        Map<String, Object> requestBody = Map.of(
                "systemInstruction", Map.of("parts", List.of(Map.of("text", prompt.getSystemInstruction()))),
                "contents", history,
                "generationConfig", Map.of("maxOutputTokens", 2048));
        HttpRequest request;
        try {
            request = HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(60))
                    .header("Content-Type", "application/json")
                    .header("x-goog-api-key", apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(requestBody))).build();
        }
        catch (IOException exception) { throw invalidResponse(); }
        return requestAnswer(request);
    }

    private String requestAnswer(HttpRequest request) throws AskPageException {
        int attempts = retryEnabled ? 3 : 1;
        for (int attempt = 0; attempt < attempts; attempt++) {
            try {
                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
                int status = response.statusCode();
                if (status == 200) { return parseAnswer(response.body()); }
                boolean transientFailure = status == 408 || status == 429 || status >= 500;
                if (!transientFailure || attempt == attempts - 1) { throw httpFailure(status, response.body()); }
                // Exponential backoff with jitter; a response Retry-After can request a longer pause.
                long delay = (1000L << attempt) + ThreadLocalRandom.current().nextLong(250);
                String retryAfter = response.headers().firstValue("Retry-After").orElse("");
                if (retryAfter.matches("[0-9]{1,6}")) {
                    long requestedDelay = Long.parseLong(retryAfter) * 1000L;
                    if (requestedDelay > 10000) { throw httpFailure(status, response.body()); }
                    delay = Math.max(delay, requestedDelay);
                }
                Thread.sleep(delay);
            }
            catch (HttpTimeoutException exception) {
                throw new AskPageException(AskPageException.Code.PROVIDER_TIMEOUT);
            }
            catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new AskPageException(AskPageException.Code.PROVIDER_UNAVAILABLE);
            }
            catch (IOException exception) {
                throw new AskPageException(AskPageException.Code.PROVIDER_UNAVAILABLE);
            }
        }
        throw new AskPageException(AskPageException.Code.PROVIDER_UNAVAILABLE);
    }

    private AskPageException httpFailure(int status, String body) {
        if (status == 400) {
            try {
                JsonNode error = json.readTree(body);
                if (error != null) {
                    for (JsonNode detail : error.path("error").path("details")) {
                        if (detail.path("reason").asText().startsWith("API_KEY_")) {
                            return new AskPageException(AskPageException.Code.PROVIDER_AUTH_FAILED);
                        }
                    }
                }
            }
            catch (IOException ignored) { /* Fall through to status-based classification. */ }
        }
        AskPageException.Code code;
        switch (status) {
            case 401: case 403: code = AskPageException.Code.PROVIDER_AUTH_FAILED; break;
            case 404: code = AskPageException.Code.PROVIDER_MODEL_UNAVAILABLE; break;
            case 429: code = AskPageException.Code.PROVIDER_RATE_LIMITED; break;
            case 408: case 504: code = AskPageException.Code.PROVIDER_TIMEOUT; break;
            case 500: case 502: case 503: code = AskPageException.Code.PROVIDER_BUSY; break;
            default: code = AskPageException.Code.PROVIDER_REQUEST_REJECTED;
        }
        return new AskPageException(code);
    }

    private String parseAnswer(String body) throws AskPageException {
        try {
            JsonNode root = json.readTree(body);
            if (root == null) { throw invalidResponse(); }
            JsonNode candidate = root.path("candidates").path(0);
            if (!"STOP".equals(candidate.path("finishReason").asText())) { throw invalidResponse(); }
            StringBuilder answer = new StringBuilder();
            for (JsonNode part : candidate.path("content").path("parts")) {
                if (part.path("text").isTextual() && !part.path("thought").asBoolean(false)) {
                    answer.append(part.path("text").asText());
                }
            }
            if (answer.toString().isBlank()) { throw invalidResponse(); }
            return answer.toString().strip();
        }
        catch (IOException exception) { throw invalidResponse(); }
    }

    private static AskPageException invalidResponse() {
        return new AskPageException(AskPageException.Code.INVALID_RESPONSE);
    }
}
