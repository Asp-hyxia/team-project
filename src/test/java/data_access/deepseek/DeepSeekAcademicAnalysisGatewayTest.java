package data_access.deepseek;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import entity.Announcement;
import use_case.academic_analysis.AcademicAnalysisException.Code;
import use_case.academic_analysis.AcademicAnalysisException;
import use_case.academic_analysis.AcademicDueDate;
import use_case.academic_analysis.AnnouncementAnalysis;
import use_case.academic_analysis.CalendarGeneration.Source;
import use_case.academic_analysis.CalendarGeneration.SourceKind;
import use_case.academic_analysis.CalendarGeneration;

class DeepSeekAcademicAnalysisGatewayTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    private static final LocalDate START = LocalDate.of(2026, 12, 3);
    private static final LocalDate END = LocalDate.of(2026, 12, 9);
    private static final OffsetDateTime CANVAS_DUE = OffsetDateTime.parse("2026-12-09T23:00:00-05:00");
    private static final Announcement ANNOUNCEMENT = new Announcement("42", 207, "CSC207",
            Instant.parse("2026-12-02T16:00:00Z"), "Worksheet update",
            "<p>Join a group.</p><p>The worksheet is due on December 4.</p>",
            URI.create("https://canvas.example.edu/courses/207/discussion_topics/42"));

    private final AtomicReference<JsonNode> sent = new AtomicReference<>();
    private final AtomicReference<String> authorization = new AtomicReference<>();
    private HttpServer server;

    @AfterEach
    void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void analyzesOneAnnouncementWithDeadlineEvidence() throws Exception {
        final AnnouncementAnalysis port = gateway(200, "stop",
                "{\"summary\":\"The worksheet is due December 4.\","
                        + "\"deadlineCandidates\":[{\"title\":\"Worksheet\",\"due\":\"2026-12-04\","
                        + "\"evidence\":\"The worksheet is due on December 4.\"}]}");

        final var result = port.analyze(ANNOUNCEMENT, TORONTO);

        assertEquals("The worksheet is due December 4.", result.summary);
        assertEquals(AcademicDueDate.on(LocalDate.of(2026, 12, 4)), result.deadlineCandidates.get(0).due);
        assertNull(result.deadlineCandidates.get(0).due.dateTime);

        final JsonNode body = sent.get();
        assertEquals("Bearer fixture-key", authorization.get());
        assertFalse(body.path("stream").asBoolean());
        assertEquals("json_object", body.path("response_format").path("type").asText());
        assertEquals("deepseek-flash", body.path("model").asText());
        assertTrue(body.path("max_tokens").asInt() > 0);
        final String systemPrompt = body.path("messages").get(0).path("content").asText();
        assertTrue(systemPrompt.contains("JSON"));
        assertTrue(systemPrompt.contains("Write every deadline candidate title in English."));
        assertTrue(systemPrompt.contains("Keep the evidence quote verbatim in the source language."));
        final JsonNode input = userData();
        assertEquals("Join a group. The worksheet is due on December 4.", input.path("text").asText());
        assertEquals("2026-12-02T16:00:00Z", input.path("postedAt").asText());
        assertEquals(TORONTO.getId(), input.path("zone").asText());
        assertFalse(body.toString().contains("canvas.example.edu"));
        assertFalse(body.toString().contains("fixture-key"));
    }

    @Test
    void generatesDatedAndAmbiguousEntriesWithScopedSourcesAndOriginalTimePrecision() throws Exception {
        final CalendarGeneration port = gateway(200, "stop", "{\"entries\":["
                + "{\"title\":\"Worksheet\",\"due\":\"2026-12-04\",\"sourceIds\":[\"announcement:42\"]},"
                + "{\"title\":\"Submit assignment\",\"due\":\"2026-12-10T04:00:00Z\",\"sourceIds\":[\"canvas:5\"]},"
                + "{\"title\":\"Review notes\",\"due\":\"2026-12-07\",\"sourceIds\":[\"local:3\"]},"
                + "{\"title\":\"Project feedback\",\"due\":null,\"sourceIds\":[\"syllabus:207\"]}]}");

        final var result = port.generate(request());

        assertEquals(4, result.size());
        assertEquals(207L, result.get(0).courseId);
        assertEquals(List.of("announcement:42"), result.get(0).sourceIds);
        assertNull(result.get(0).due.dateTime);
        assertEquals(CANVAS_DUE, result.get(1).due.dateTime);
        assertEquals(END, result.get(1).due.dateIn(TORONTO));
        assertNull(result.get(2).courseId);
        assertNull(result.get(3).due);
        assertEquals(List.of("syllabus:207"), result.get(3).sourceIds);
        final JsonNode input = userData();
        assertEquals(START.toString(), input.path("startDate").asText());
        assertEquals(END.toString(), input.path("endDate").asText());
        assertEquals(207, input.path("courseIds").get(0).asInt());
        assertEquals(4, input.path("sources").size());
        assertEquals("ANNOUNCEMENT", input.path("sources").get(0).path("kind").asText());
        assertEquals(CANVAS_DUE.toString(), input.path("sources").get(2).path("due").asText());
    }

    @Test
    void retainsOmittedExplicitDatesWithinTheRequestedWindow() throws Exception {
        final CalendarGeneration port = gateway(200, "stop", "{\"entries\":["
                + "{\"title\":\"Worksheet\",\"due\":\"2026-12-04\",\"sourceIds\":[\"announcement:42\"]},"
                + "{\"title\":\"Submit assignment\",\"due\":\"2026-12-10T04:00:00Z\",\"sourceIds\":[\"canvas:5\"]}]}");
        final var input = request();
        final var sources = new ArrayList<>(input.sources);
        sources.add(new Source("local:4", SourceKind.PERSONAL_TODO, null, "Next week", "",
                AcademicDueDate.on(END.plusDays(1)), null));

        final var result = port.generate(new CalendarGeneration.Request(input.courseIds, START, END, TORONTO, sources));

        assertEquals(3, result.size());
        assertEquals(List.of("local:3"), result.get(2).sourceIds);
        assertEquals("Review notes", result.get(2).title);
        assertEquals(AcademicDueDate.on(LocalDate.of(2026, 12, 7)), result.get(2).due);
    }

    @ParameterizedTest
    @ValueSource(strings = {" ", "not JSON", "{} {}", "{\"summary\":\"x\",\"summary\":\"y\"}",
            "{\"summary\":\"x\",\"deadlineCandidates\":{}}",
            "{\"summary\":\"x\",\"deadlineCandidates\":[{\"title\":\"x\",\"due\":\"2026-12-04T12:00\","
                    + "\"evidence\":\"x\"}]}"})
    void rejectsMalformedAnnouncementOutput(String json) throws Exception {
        final AnnouncementAnalysis port = gateway(200, "stop", json);
        assertEquals(Code.INVALID_RESPONSE,
                assertThrows(AcademicAnalysisException.class, () -> port.analyze(ANNOUNCEMENT, TORONTO)).getCode());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"title\":\"Exam\",\"due\":\"2026-12-04\",\"sourceIds\":[\"missing\"]}",
            "{\"title\":\"Exam\",\"due\":\"2026-12-04\",\"sourceIds\":[]}",
            "{\"title\":\"Exam\",\"due\":\"2026-12-04\",\"sourceIds\":[\"announcement:42\",\"announcement:42\"]}",
            "{\"title\":\"Exam\",\"due\":\"2026-12-10\",\"sourceIds\":[\"announcement:42\"]}",
            "{\"title\":\"Exam\",\"due\":\"2026-12-09\",\"sourceIds\":[\"canvas:5\"]}"})
    void skipsInvalidProposalsAndKeepsOtherEntries(String invalidEntry) throws Exception {
        final String validEntry = "{\"title\":\"Worksheet\",\"due\":\"2026-12-04\","
                + "\"sourceIds\":[\"announcement:42\"]}";
        final CalendarGeneration port = gateway(200, "stop", "{\"entries\":[" + invalidEntry + "," + validEntry + "]}");

        final var result = port.generate(request());

        assertEquals(List.of("Worksheet", "Assignment", "Review notes"),
                result.stream().map(entry -> entry.title).collect(Collectors.toList()));
        assertEquals(List.of("announcement:42"), result.get(0).sourceIds);
        assertEquals(AcademicDueDate.at(CANVAS_DUE), result.get(1).due);
    }

    @Test
    void fallsBackToKnownDatesWhenAllProposalsAreInvalid() throws Exception {
        final CalendarGeneration port = gateway(200, "stop", "{\"entries\":["
                + "{\"title\":\"Wrong date\",\"due\":\"2026-12-09\",\"sourceIds\":[\"canvas:5\"]}]}");

        final var result = port.generate(request());

        assertEquals(2, result.size());
        assertEquals(List.of("canvas:5"), result.get(0).sourceIds);
        assertEquals(AcademicDueDate.at(CANVAS_DUE), result.get(0).due);
        assertEquals(List.of("local:3"), result.get(1).sourceIds);
        assertEquals(AcademicDueDate.on(LocalDate.of(2026, 12, 7)), result.get(1).due);
    }

    @Test
    void returnsAnEmptyCalendarWhenOnlyOutOfRangeDatesAreProposed() throws Exception {
        final CalendarGeneration port = gateway(200, "stop", "{\"entries\":["
                + "{\"title\":\"Early\",\"due\":\"2026-12-02\",\"sourceIds\":[\"announcement:42\"]},"
                + "{\"title\":\"Late\",\"due\":\"2026-12-10T05:00:00Z\","
                + "\"sourceIds\":[\"announcement:42\"]}]}");
        final var input = new CalendarGeneration.Request(List.of(207L), START, END, TORONTO,
                List.of(request().sources.get(0)));

        assertTrue(port.generate(input).isEmpty());
    }

    @Test
    void rejectsTruncatedModelOutput() throws Exception {
        final CalendarGeneration port = gateway(200, "length", "{\"entries\":[]}");
        assertEquals(Code.INVALID_RESPONSE,
                assertThrows(AcademicAnalysisException.class, () -> port.generate(request())).getCode());
    }

    @Test
    void rejectsAnEntryThatCombinesSourcesFromDifferentCourses() throws Exception {
        final CalendarGeneration port = gateway(200, "stop", "{\"entries\":[{\"title\":\"Exam\",\"due\":\"2026-12-04\","
                + "\"sourceIds\":[\"syllabus:207\",\"syllabus:209\"]}]}");
        final var input = new CalendarGeneration.Request(List.of(207L, 209L), START, END, TORONTO, List.of(
                new Source("syllabus:207", SourceKind.SYLLABUS, 207L, "Course A", "Exam on December 4.", null, null),
                new Source("syllabus:209", SourceKind.SYLLABUS, 209L, "Course B", "Exam on December 4.", null, null)));
        assertEquals(Code.INVALID_RESPONSE,
                assertThrows(AcademicAnalysisException.class, () -> port.generate(input)).getCode());
    }

    @Test
    void exposesServiceErrorsAndSkipsCallsForAnEmptyCalendar() throws Exception {
        final var gateway = gateway(429, "stop", "{\"entries\":[]}");
        assertTrue(gateway.generate(new CalendarGeneration.Request(List.of(), START, END, TORONTO, List.of())).isEmpty());
        assertNull(sent.get());
        assertEquals(Code.MODEL_UNAVAILABLE,
                assertThrows(AcademicAnalysisException.class, () -> gateway.generate(request())).getCode());
    }

    private static CalendarGeneration.Request request() {
        return new CalendarGeneration.Request(List.of(207L), START, END, TORONTO, List.of(
                new Source("announcement:42", SourceKind.ANNOUNCEMENT, 207L, "Weekly brief",
                        "Worksheet due December 4.", null, ANNOUNCEMENT.getTime()),
                new Source("syllabus:207", SourceKind.SYLLABUS, 207L, "Syllabus",
                        "Project feedback will be released near the end of term.", null, null),
                new Source("canvas:5", SourceKind.CANVAS_TODO, 207L, "Assignment", "",
                        AcademicDueDate.at(CANVAS_DUE), null),
                new Source("local:3", SourceKind.PERSONAL_TODO, null, "Review notes", "",
                        AcademicDueDate.on(LocalDate.of(2026, 12, 7)), null)));
    }

    private DeepSeekAcademicAnalysisGateway gateway(int status, String finishReason, String content) throws Exception {
        final var response = JSON.createObjectNode();
        final var choice = response.putArray("choices").addObject();
        choice.put("finish_reason", finishReason);
        choice.putObject("message").put("content", content);
        final byte[] bytes = response.toString().getBytes(StandardCharsets.UTF_8);
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/chat/completions", exchange -> {
            try {
                sent.set(JSON.readTree(exchange.getRequestBody()));
                authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(status, bytes.length);
                exchange.getResponseBody().write(bytes);
            }
            finally {
                exchange.close();
            }
        });
        server.start();
        return new DeepSeekAcademicAnalysisGateway("fixture-key", null,
                URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/chat/completions"),
                HttpClient.newHttpClient());
    }

    private JsonNode userData() throws Exception {
        return JSON.readTree(sent.get().path("messages").get(1).path("content").asText());
    }
}
