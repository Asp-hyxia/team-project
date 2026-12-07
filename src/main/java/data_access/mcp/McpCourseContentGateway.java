package data_access.mcp;

import java.net.URI;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import entity.CourseResource;
import use_case.browse_course.CanvasContentGateway;
import use_case.find_resources.DiscoveryException;
import use_case.find_resources.ResourceListing;
import use_case.mcp.McpToolGateway;
import use_case.question_answering.CourseQuestionException;

/** Maps the UC3 MCP tool results into the UC2 content interface. */
public final class McpCourseContentGateway implements CanvasContentGateway {
    private final McpToolGateway tools;
    private final ObjectMapper json = new ObjectMapper();

    public McpCourseContentGateway(McpToolGateway tools) {
        this.tools = tools;
    }

    @Override
    public ResourceListing listContent(long courseId) throws CourseQuestionException {
        return listContent(courseId, null);
    }

    @Override
    public ResourceListing listContent(long courseId, String parentId) throws CourseQuestionException {
        final List<CourseResource> resources = new ArrayList<>();
        final Set<String> warnings = new LinkedHashSet<>();
        final Set<String> seen = new LinkedHashSet<>();
        String cursor = null;
        try {
            do {
                final Map<String, Object> args = new HashMap<>(Map.of("course_id", courseId));
                if (parentId != null) {
                    args.put("parent_id", parentId);
                }
                if (cursor != null) {
                    args.put("cursor", cursor);
                }
                final JsonNode result = json.valueToTree(tools.callTool("list_content", args));
                if (!result.path("items").isArray()) {
                    throw invalid();
                }
                for (JsonNode item : result.path("items")) {
                    resources.add(resource(item, courseId));
                }
                warnings.addAll(strings(result.path("warnings")));
                if (result.has("next_cursor") && !result.path("next_cursor").isTextual()) {
                    throw invalid();
                }
                cursor = result.path("next_cursor").asText(null);
                if (cursor != null && (!seen.add(cursor) || seen.size() > 100)) {
                    throw invalid();
                }
            } while (cursor != null);
            return new ResourceListing(resources, new ArrayList<>(warnings));
        }
        catch (DiscoveryException exception) {
            throw translate(exception);
        }
        catch (IllegalArgumentException exception) {
            throw invalid();
        }
    }

    @Override
    public Page readContent(long courseId, String contentId) throws CourseQuestionException {
        try {
            final JsonNode page = json.valueToTree(tools.callTool("read_content",
                    Map.of("course_id", courseId, "content_id", contentId)));
            final CourseResource resource = resource(page.path("resource"), courseId);
            if (!contentId.equals(resource.getId())) {
                throw invalid();
            }
            if (resource.getType() != CourseResource.Type.PAGE) {
                throw invalid();
            }
            return new Page(resource, text(page, "text"));
        }
        catch (DiscoveryException exception) {
            throw translate(exception);
        }
        catch (IllegalArgumentException exception) {
            throw invalid();
        }
    }

    @Override
    public Pdf readPdf(long courseId, String contentId) throws CourseQuestionException {
        try {
            final JsonNode page = json.valueToTree(tools.callTool("read_content",
                    Map.of("course_id", courseId, "content_id", contentId)));
            final CourseResource resource = resource(page.path("resource"), courseId);
            if (!contentId.equals(resource.getId()) || resource.getType() != CourseResource.Type.FILE
                    || !"application/pdf".equals(text(page, "media_type"))) {
                        throw invalid();
                    }
            final String encoded = text(page, "data");
            if (encoded.length() > 5_592_408) {
                throw invalid();
            }
            return new Pdf(resource, text(page, "text"), Base64.getDecoder().decode(encoded));
        }
        catch (DiscoveryException exception) {
            throw translate(exception);
        }
        catch (IllegalArgumentException exception) {
            throw invalid();
        }
    }

    private static CourseResource resource(JsonNode node, long courseId) throws CourseQuestionException {
        final JsonNode id = node.path("course_id");
        if (!id.isIntegralNumber() || !id.canConvertToLong() || id.asLong() != courseId) {
            throw invalid();
        }
        return new CourseResource(text(node, "id"), courseId, text(node, "title"),
                CourseResource.Type.valueOf(text(node, "type")), URI.create(text(node, "source_url")),
                strings(node.path("locations")), node.path("media_type").asText(""));
    }

    private static List<String> strings(JsonNode values) throws CourseQuestionException {
        if (!values.isArray()) {
            throw invalid();
        }
        final List<String> strings = new ArrayList<>();
        for (JsonNode value : values) {
            if (!value.isTextual()) {
                throw invalid();
            }
            strings.add(value.asText());
        }
        return strings;
    }

    private static String text(JsonNode node, String field) throws CourseQuestionException {
        if (!node.path(field).isTextual()) {
            throw invalid();
        }
        return node.path(field).asText();
    }

    private static CourseQuestionException translate(DiscoveryException failure) {
        switch (failure.getCode()) {
            case INVALID_INPUT: return new CourseQuestionException(CourseQuestionException.Code.INVALID_INPUT);
            case PERMISSION_DENIED: return new CourseQuestionException(CourseQuestionException.Code.PERMISSION_DENIED);
            case INVALID_RESPONSE: return invalid();
            default: return new CourseQuestionException(CourseQuestionException.Code.CONTENT_UNAVAILABLE);
        }
    }

    private static CourseQuestionException invalid() {
        return new CourseQuestionException(CourseQuestionException.Code.INVALID_RESPONSE);
    }
}
