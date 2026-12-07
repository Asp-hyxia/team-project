package infrastructure.mcp;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import entity.CourseResource;
import use_case.ask_page.AskPageException;
import use_case.ask_page.PageContent;
import use_case.ask_page.PageGateway;
import use_case.browse_course.CanvasContentGateway;
import use_case.find_resources.*;
import use_case.question_answering.CourseContentGateway;
import use_case.question_answering.CourseQuestionException;

/** Small stateless, loopback-only Streamable HTTP MCP server for UC2. */
public final class CanvasMcpServer implements AutoCloseable {
    public static final String VERSION = "2025-03-26";
    private final ResourceGateway resources;
    private final PageGateway pages;
    private final CanvasContentGateway content;
    private final String bearer;
    private final HttpServer server;
    private final ExecutorService workers = Executors.newFixedThreadPool(2);
    private final ObjectMapper json = new ObjectMapper();

    public CanvasMcpServer(ResourceGateway resources, String bearer) throws IOException {
        this(resources, resources instanceof PageGateway ? (PageGateway) resources : null, bearer);
    }

    public CanvasMcpServer(ResourceGateway resources, PageGateway pages, String bearer) throws IOException {
        this(resources, pages, null, bearer);
    }

    public CanvasMcpServer(ResourceGateway resources, PageGateway pages, CanvasContentGateway content,
                           String bearer) throws IOException {
        this.pages = pages;
        this.content = content;
        if (bearer == null || bearer.isBlank()) {
            throw new IllegalArgumentException("MCP credential required.");
        }
        this.resources = resources; this.bearer = bearer;
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/mcp", this::handle);
        server.setExecutor(workers);
        server.start();
    }

    public URI getEndpoint() { return URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/mcp"); }

    private void handle(HttpExchange exchange) throws IOException {
        try {
            final String auth = exchange.getRequestHeaders().getFirst("Authorization");
            if (auth == null || !MessageDigest.isEqual(auth.getBytes(StandardCharsets.UTF_8),
                    ("Bearer " + bearer).getBytes(StandardCharsets.UTF_8))) { send(exchange, 401, Map.of()); return; }
            if (exchange.getRequestHeaders().containsKey("Origin")) { send(exchange, 403, Map.of()); return; }
            if (!"/mcp".equals(exchange.getRequestURI().getPath())) { send(exchange, 404, Map.of()); return; }
            if (!"POST".equals(exchange.getRequestMethod())) { send(exchange, 405, Map.of()); return; }
            final byte[] bytes = exchange.getRequestBody().readNBytes(65_537);
            if (bytes.length > 65_536) { send(exchange, 413, Map.of()); return; }
            final JsonNode request;
            try {
                request = json.readTree(bytes);
            }
            catch (IOException exception) { send(exchange, 200, error(null, -32700, "Invalid JSON.")); return; }
            if (request == null || !request.isObject() || !"2.0".equals(request.path("jsonrpc").asText())
                    || !request.path("method").isTextual()) {
                send(exchange, 200, error(null, -32600, "Invalid request.")); return;
            }
            final Object id = request.has("id") ? json.convertValue(request.get("id"), Object.class) : null;
            final String method = request.path("method").asText();
            if (!request.has("id")) {
                if ("notifications/initialized".equals(method)) {
                    exchange.sendResponseHeaders(202, -1);
                }
                else {
                    exchange.sendResponseHeaders(400, -1);
                }
                return;
            }
            Object result;
            switch (method) {
                case "initialize":
                    result = Map.of("protocolVersion", VERSION, "capabilities", Map.of("tools", Map.of()),
                            "serverInfo", Map.of("name", "academic-assistant-canvas", "version", "1.0")); break;
                case "ping": result = Map.of(); break;
                case "tools/list": result = Map.of("tools", availableTools()); break;
                case "tools/call":
                    try {
                        result = toolResult(call(request.path("params")));
                    }
                    catch (DiscoveryException exception) {
                        result = Map.of("isError", true, "content", List.of(Map.of("type", "text",
                                "text", exception.getCode().name())));
                    }
                    break;
                default: send(exchange, 200, error(id, -32601, "Method unavailable.")); return;
            }
            final Map<String, Object> envelope = new java.util.HashMap<>();
            envelope.put("jsonrpc", "2.0"); envelope.put("id", id); envelope.put("result", result);
            send(exchange, 200, envelope);
        }
        catch (RuntimeException exception) {
            send(exchange, 500, Map.of("error", "MCP request failed."));
        }
        finally {
            exchange.close();
        }
    }

    private Map<String, Object> call(JsonNode params) throws DiscoveryException {
        final String name = params.path("name").asText();
        final JsonNode args = params.path("arguments");
        if (!args.isObject()) {
            throw new DiscoveryException(DiscoveryException.Code.INVALID_INPUT);
        }
        if (content != null && ("list_content".equals(name) || "read_content".equals(name))) {
            return callContent(name, args);
        }
        if ("list_courses".equals(name) && args.size() == 0) {
            final List<Map<String, Object>> items = new ArrayList<>();
            for (entity.Course course : resources.listCourses()) {
                items.add(Map.of("id", course.getId(), "name", course.getName(), "code", course.getCode()));
            }
            return Map.of("items", items);
        }
        if ("list_resources".equals(name) && args.size() == 1 && args.path("course_id").isIntegralNumber()
                && args.path("course_id").canConvertToLong() && args.path("course_id").asLong() > 0) {
            final long courseId = args.path("course_id").asLong();
            if (resources.listCourses().stream().noneMatch(c -> c.getId() == courseId)) {
                throw new DiscoveryException(DiscoveryException.Code.PERMISSION_DENIED);
            }
            final ResourceListing listing = resources.listResources(courseId);
            final List<Map<String, Object>> items = new ArrayList<>();
            for (CourseResource resource : listing.getResources()) {
                items.add(Map.of("id", resource.getId(), "course_id", resource.getCourseId(), "title", resource.getTitle(),
                        "type", resource.getType().name(), "source_url", resource.getSourceUrl().toString()));
            }
            return Map.of("items", items, "warnings", listing.getWarnings());
        }
        if ("read_page".equals(name) && pages != null && args.size() == 2
                && args.path("course_id").isIntegralNumber() && args.path("course_id").canConvertToLong()
                && args.path("course_id").asLong() > 0 && args.path("page_slug").isTextual()) {
            if (resources.listCourses().stream().noneMatch(course -> course.getId() == args.path("course_id").asLong())) {
                throw new DiscoveryException(DiscoveryException.Code.PERMISSION_DENIED);
            }
            try {
                final PageContent page = pages.readPage(args.path("course_id").asLong(), args.path("page_slug").asText());
                return Map.of("course_id", page.courseId, "page_slug", page.slug, "title", page.title,
                        "text", page.text, "source_url", page.source.toString());
            }
            catch (AskPageException exception) {
                final DiscoveryException.Code code;
                switch (exception.getCode()) {
                    case PERMISSION_DENIED: code = DiscoveryException.Code.PERMISSION_DENIED; break;
                    case INVALID_INPUT: code = DiscoveryException.Code.INVALID_INPUT; break;
                    case INVALID_RESPONSE: code = DiscoveryException.Code.INVALID_RESPONSE; break;
                    default: code = DiscoveryException.Code.UNAVAILABLE;
                }
                throw new DiscoveryException(code);
            }
        }
        throw new DiscoveryException(DiscoveryException.Code.INVALID_INPUT);
    }

    private Map<String, Object> callContent(String name, JsonNode arguments) throws DiscoveryException {
        final boolean read = "read_content".equals(name);
        final JsonNode course = arguments.path("course_id");
        final JsonNode id = arguments.path("content_id");
        final JsonNode parent = arguments.path("parent_id");
        final JsonNode cursor = arguments.path("cursor");
        final int expected = read ? 2 : 1 + (parent.isMissingNode() ? 0 : 1) + (cursor.isMissingNode() ? 0 : 1);
        if (arguments.size() != expected || !course.isIntegralNumber() || !course.canConvertToLong()
                || course.asLong() <= 0 || (read && !id.isTextual())) {
            throw new DiscoveryException(DiscoveryException.Code.INVALID_INPUT);
        }
        try {
            if (read) {
                if (id.asText().startsWith("file/")) {
                    final var pdf = content.readPdf(course.asLong(), id.asText());
                    return Map.of("resource", contentResource(pdf.resource), "text", pdf.text,
                            "media_type", "application/pdf", "data", java.util.Base64.getEncoder().encodeToString(pdf.bytes()));
                }
                final CourseContentGateway.Page page = content.readContent(course.asLong(), id.asText());
                return Map.of("resource", contentResource(page.resource), "text", page.text);
            }
            if ((!parent.isMissingNode() && !parent.isTextual())
                    || (!cursor.isMissingNode() && (!cursor.isTextual() || !cursor.asText().matches("[0-9]{1,8}")))) {
                throw new DiscoveryException(DiscoveryException.Code.INVALID_INPUT);
            }
            final int offset = cursor.isMissingNode() ? 0 : Integer.parseInt(cursor.asText());
            final ResourceListing listing = content.listContent(course.asLong(), parent.asText(null));
            final List<CourseResource> resources = listing.getResources();
            if (offset > resources.size()) {
                throw new DiscoveryException(DiscoveryException.Code.INVALID_INPUT);
            }
            final List<Map<String, Object>> items = new ArrayList<>();
            final int end = Math.min(offset + 100, resources.size());
            for (CourseResource resource : resources.subList(offset, end)) {
                items.add(contentResource(resource));
            }
            if (end < resources.size()) {
                return Map.of("items", items, "warnings", listing.getWarnings(), "next_cursor", Integer.toString(end));
            }
            return Map.of("items", items, "warnings", listing.getWarnings());
        }
        catch (CourseQuestionException failure) {
            switch (failure.getCode()) {
                case INVALID_INPUT: throw new DiscoveryException(DiscoveryException.Code.INVALID_INPUT);
                case PERMISSION_DENIED: throw new DiscoveryException(DiscoveryException.Code.PERMISSION_DENIED);
                case INVALID_RESPONSE: throw new DiscoveryException(DiscoveryException.Code.INVALID_RESPONSE);
                default: throw new DiscoveryException(DiscoveryException.Code.UNAVAILABLE);
            }
        }
    }

    private static Map<String, Object> contentResource(CourseResource resource) {
        return Map.of("id", resource.getId(), "course_id", resource.getCourseId(), "title", resource.getTitle(),
                "type", resource.getType().name(), "source_url", resource.getSourceUrl().toString(),
                "locations", resource.getLocations(), "media_type", resource.getMediaType());
    }

    private List<Map<String, Object>> availableTools() {
        final List<Map<String, Object>> definitions = new ArrayList<>(toolDefinitions());
        if (content != null) {
            final Map<String, Object> courseId = Map.of("type", "integer", "minimum", 1);
            definitions.add(Map.of("name", "list_content", "description", "List authorized course content metadata.",
                    "inputSchema", Map.of("type", "object", "properties", Map.of("course_id", courseId,
                            "parent_id", Map.of("type", "string"), "cursor", Map.of("type", "string")),
                            "required", List.of("course_id"), "additionalProperties", false)));
            definitions.add(Map.of("name", "read_content", "description", "Read one authorized Canvas Page or PDF.",
                    "inputSchema", Map.of("type", "object", "properties", Map.of(
                            "course_id", courseId, "content_id", Map.of("type", "string")),
                            "required", List.of("course_id", "content_id"), "additionalProperties", false)));
        }
        if (pages != null) {
            definitions.add(Map.of("name", "read_page", "description", "Read an authorized Canvas Page body.",
                    "inputSchema", Map.of("type", "object", "properties", Map.of(
                            "course_id", Map.of("type", "integer", "minimum", 1),
                            "page_slug", Map.of("type", "string")),
                            "required", List.of("course_id", "page_slug"), "additionalProperties", false)));
        }
        return definitions;
    }

    private Map<String, Object> toolResult(Map<String, Object> data) throws IOException {
        // Text JSON supports protocol 2025-03-26 clients; structuredContent also supports newer hosts.
        return Map.of("isError", false, "structuredContent", data,
                "content", List.of(Map.of("type", "text", "text", json.writeValueAsString(data))));
    }

    public static List<Map<String, Object>> toolDefinitions() {
        return List.of(
                Map.of("name", "list_courses", "description", "List current active favorite/default Canvas courses.",
                        "inputSchema", Map.of("type", "object", "properties", Map.of(), "additionalProperties", false)),
                Map.of("name", "list_resources", "description", "List visible Page/file metadata in a selected course; warnings indicate partial coverage.",
                        "inputSchema", Map.of("type", "object", "properties", Map.of("course_id", Map.of("type", "integer", "minimum", 1)),
                                "required", List.of("course_id"), "additionalProperties", false)));
    }

    private static Map<String, Object> error(Object id, int code, String message) {
        final Map<String, Object> result = new java.util.HashMap<>();
        result.put("jsonrpc", "2.0"); result.put("id", id);
        result.put("error", Map.of("code", code, "message", message)); return result;
    }

    private void send(HttpExchange exchange, int status, Object data) throws IOException {
        final byte[] bytes = json.writeValueAsBytes(data);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }

    @Override public void close() { server.stop(0); workers.shutdownNow(); }
}
