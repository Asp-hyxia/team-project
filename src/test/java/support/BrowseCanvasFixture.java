package support;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.ByteArrayOutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

public final class BrowseCanvasFixture implements AutoCloseable {
    private final HttpServer server;
    private final List<String> requests = new CopyOnWriteArrayList<>();

    public BrowseCanvasFixture() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            requests.add(path);
            int status = 200;
            String body;
            if (!"GET".equals(exchange.getRequestMethod())
                    || !"Bearer uc3-fixture".equals(exchange.getRequestHeaders().getFirst("Authorization"))) {
                status = 401;
                body = "{}";
            } else {
                switch (path) {
                    case "/api/v1/courses/42":
                        body = "{\"id\":42,\"name\":\"Design\",\"default_view\":\"wiki\"}"; break;
                    case "/api/v1/courses/42/front_page":
                    case "/api/v1/courses/42/pages/welcome":
                        body = "{\"url\":\"welcome\",\"title\":\"Welcome\",\"body\":\"<h1>Course home</h1>"
                                + "<a href='/courses/42/pages/notes'>Read notes</a>\"}"; break;
                    case "/api/v1/courses/42/tabs":
                        body = "[{\"id\":\"home\",\"label\":\"Home\",\"html_url\":\"/courses/42\"},"
                                + "{\"id\":\"syllabus\",\"label\":\"Syllabus\",\"html_url\":\"/courses/42/assignments/syllabus\"},"
                                + "{\"id\":\"files\",\"label\":\"Files\",\"html_url\":\"/courses/42/files\",\"hidden\":true}]"; break;
                    case "/api/v1/courses/43/tabs":
                        body = "[{\"id\":\"modules\",\"label\":\"Modules\",\"html_url\":\"/courses/43/modules\"}]"; break;
                    case "/api/v1/courses/42/pages/notes":
                        body = "{\"url\":\"notes\",\"title\":\"Notes\",\"body\":\"<p>Bring your notes.</p>\"}"; break;
                    case "/api/v1/courses/42/pages":
                        body = "[{\"url\":\"welcome\",\"title\":\"Welcome\"},{\"url\":\"notes\",\"title\":\"Notes\"}]"; break;
                    case "/api/v1/courses/42/files":
                        body = "[{\"id\":7,\"display_name\":\"Readings PDF\"}]"; break;
                    case "/api/v1/courses/42/files/7":
                        body = "{\"id\":7,\"display_name\":\"Readings.pdf\",\"content-type\":\"application/pdf\","
                                + "\"url\":\"/courses/42/files/7/download\"}"; break;
                    case "/courses/42/files/7/download":
                        byte[] pdf = fixturePdf();
                        exchange.sendResponseHeaders(200, pdf.length);
                        try (var response = exchange.getResponseBody()) { response.write(pdf); }
                        return;
                    case "/api/v1/courses/42/modules":
                        body = "[{\"id\":12,\"name\":\"Start Here\"}]"; break;
                    case "/api/v1/courses/42/modules/12/items":
                        body = "[{\"id\":16,\"title\":\"Module notes\",\"type\":\"Page\",\"page_url\":\"notes\"},"
                                + "{\"id\":17,\"title\":\"Readings PDF\",\"type\":\"File\",\"content_id\":7},"
                                + "{\"id\":18,\"title\":\"External reading\",\"type\":\"ExternalUrl\"}]"; break;
                    case "/api/v1/courses/43":
                        body = "{\"id\":43,\"name\":\"Lectures\",\"default_view\":\"modules\"}"; break;
                    case "/api/v1/courses/43/modules":
                        body = "[{\"id\":12,\"name\":\"Start Here\"}]"; break;
                    case "/api/v1/courses/43/modules/12/items":
                        body = "[{\"id\":17,\"title\":\"Readings PDF\",\"type\":\"File\",\"content_id\":7}]"; break;
                    case "/api/v1/courses/43/files":
                        status = 403; body = "{}"; break;
                    case "/api/v1/courses/43/pages":
                        body = "[]"; break;
                    default:
                        status = 404; body = "{}";
                }
            }
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, bytes.length);
            try (var response = exchange.getResponseBody()) { response.write(bytes); }
        });
        server.start();
    }

    private static byte[] fixturePdf() throws IOException {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            document.addPage(page);
            try (PDPageContentStream contents = new PDPageContentStream(document, page)) {
                contents.beginText();
                contents.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                contents.newLineAtOffset(30, 720);
                contents.showText("Read the syllabus.");
                contents.endText();
            }
            document.save(bytes);
            return bytes.toByteArray();
        }
    }

    public URI origin() { return URI.create("http://127.0.0.1:" + server.getAddress().getPort()); }
    public List<String> requests() { return List.copyOf(requests); }
    @Override public void close() { server.stop(0); }
}
