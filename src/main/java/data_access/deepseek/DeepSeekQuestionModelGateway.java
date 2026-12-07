package data_access.deepseek;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import use_case.question_answering.AnswerPrompt;
import use_case.question_answering.CourseQuestionException.Code;
import use_case.question_answering.CourseQuestionException;
import use_case.question_answering.QuestionModelGateway;

/** Sends a UC2 text question and its references to DeepSeek Chat Completions. */
public final class DeepSeekQuestionModelGateway implements QuestionModelGateway {
    private final DeepSeekChatConnection connection;
    private final HttpClient client;
    private final Duration streamTimeout;
    private final ObjectMapper json = new ObjectMapper();

    public static DeepSeekQuestionModelGateway fromEnvironment() throws CourseQuestionException {
        return fromCredentials(System.getenv("DEEPSEEK_API_KEY"), System.getenv("DEEPSEEK_MODEL"));
    }

    public static DeepSeekQuestionModelGateway fromCredentials(String apiKey, String model)
            throws CourseQuestionException {
        return new DeepSeekQuestionModelGateway(apiKey, model,
                DeepSeekChatConnection.ENDPOINT, DeepSeekChatConnection.newHttpClient(),
                Duration.ofSeconds(90));
    }

    DeepSeekQuestionModelGateway(String apiKey, String model, URI endpoint, HttpClient client, Duration streamTimeout)
            throws CourseQuestionException {
        if (!DeepSeekChatConnection.validKey(apiKey)) {
            throw new CourseQuestionException(Code.MODEL_UNAVAILABLE);
        }
        connection = new DeepSeekChatConnection(apiKey, model, endpoint);
        this.client = client;
        this.streamTimeout = streamTimeout;
    }

    @Override
    public String answer(AnswerPrompt prompt) throws CourseQuestionException {
        return answer(prompt, delta -> { });
    }

    @Override
    public String answer(AnswerPrompt prompt, Consumer<String> onAnswerDelta) throws CourseQuestionException {
        if (prompt == null) {
            throw new CourseQuestionException(Code.INVALID_INPUT);
        }
        final ObjectNode body = connection.body(json, true);
        final ArrayNode messages = body.putArray("messages");
        messages.addObject().put("role", "system").put("content", prompt.getSystemInstruction());
        for (AnswerPrompt.Turn turn : prompt.getHistory()) {
            messages.addObject().put("role", "user").put("content", turn.question);
            messages.addObject().put("role", "assistant").put("content", turn.answer);
        }
        messages.addObject().put("role", "user").put("content", String.join("\n\n", prompt.getUserParts()));

        try {
            final HttpResponse<InputStream> response = client.send(connection.request(body), HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream stream = response.body()) {
                if (response.statusCode() != 200) {
                    throw new CourseQuestionException(Code.MODEL_UNAVAILABLE);
                }
                return readStream(stream, onAnswerDelta);
            }
        }
        catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new CourseQuestionException(Code.MODEL_UNAVAILABLE);
        }
        catch (IOException exception) {
            throw new CourseQuestionException(Code.MODEL_UNAVAILABLE);
        }
    }

    private String readStream(InputStream stream, Consumer<String> onAnswerDelta)
            throws IOException, CourseQuestionException {
        // The HTTP request timeout ends once the response body stream is available.
        final CompletableFuture<Void> finished = new CompletableFuture<>();
        finished.orTimeout(streamTimeout.toMillis(), TimeUnit.MILLISECONDS).whenCompleteAsync((unused, failure) -> {
            if (failure != null) {
                try {
                    stream.close();
                }
                catch (IOException ignored) {
                    // The worker still reports the stream timeout.
                }
            }
        });
        try {
            final BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
            final StringBuilder answer = new StringBuilder();
            boolean stopped = false;
            String event;
            while ((event = readEvent(reader)) != null && !"[DONE]".equals(event)) {
                final JsonNode choice = readChoice(event);
                final String finishReason = choice.path("finish_reason").asText("");
                if (!finishReason.isEmpty()) {
                    if (!"stop".equals(finishReason)) {
                        throw new CourseQuestionException(Code.INVALID_RESPONSE);
                    }
                    stopped = true;
                }
                final JsonNode content = choice.path("delta").path("content");
                if (content.isTextual() && !content.asText().isEmpty()) {
                    final String delta = content.asText();
                    answer.append(delta);
                    onAnswerDelta.accept(delta);
                }
            }
            final String text = answer.toString();
            if (!finished.complete(null)) {
                throw new CourseQuestionException(Code.MODEL_UNAVAILABLE);
            }
            if (event != null && stopped && !text.isBlank()) {
                return text;
            }
            throw new CourseQuestionException(Code.INVALID_RESPONSE);
        }
        finally {
            finished.complete(null);
        }
    }

    private static String readEvent(BufferedReader reader) throws IOException {
        final StringBuilder data = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) {
            if (line.startsWith("data:")) {
                if (data.length() > 0) {
                    data.append('\n');
                }
                data.append(line.substring("data:".length()).stripLeading());
            }
            else if (line.isEmpty() && data.length() > 0) {
                return data.toString();
            }
        }
        return null;
    }

    private JsonNode readChoice(String event) throws CourseQuestionException {
        try {
            final JsonNode chunk = json.readTree(event);
            if (chunk != null && chunk.path("choices").isArray()) {
                return chunk.path("choices").path(0);
            }
        }
        catch (JsonProcessingException exception) {
            throw new CourseQuestionException(Code.INVALID_RESPONSE);
        }
        throw new CourseQuestionException(Code.INVALID_RESPONSE);
    }
}
