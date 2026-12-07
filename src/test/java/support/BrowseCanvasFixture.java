package support;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import com.sun.net.httpserver.HttpServer;

public final class BrowseCanvasFixture implements AutoCloseable {
    private final HttpServer server;
    private final ExecutorService workers = Executors.newCachedThreadPool();
    private final List<String> requests = new CopyOnWriteArrayList<>();

    public BrowseCanvasFixture() throws IOException {
        this(null);
    }

    public BrowseCanvasFixture(CountDownLatch holdPdf) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(workers);
        server.createContext("/", exchange -> {
            final String path = exchange.getRequestURI().getPath();
            requests.add(path);
            int status = 200;
            final String body;
            if (!"GET".equals(exchange.getRequestMethod())
                    || !"Bearer uc3-fixture".equals(exchange.getRequestHeaders().getFirst("Authorization"))) {
                status = 401;
                body = "{}";
            }
            else {
                switch (path) {
                    case "/api/v1/courses":
                        body = "[{\"id\":42},{\"id\":43}]"; break;
                    case "/api/v1/users/self/favorites/courses":
                        body = "[{\"id\":42,\"name\":\"Design\",\"workflow_state\":\"available\"}]"; break;
                    case "/api/v1/courses/42":
                        body = "{\"id\":42,\"name\":\"Design\",\"default_view\":\"wiki\"}"; break;
                    case "/api/v1/courses/42/front_page":
                    case "/api/v1/courses/42/pages/welcome":
                        body = "{\"url\":\"welcome\",\"title\":\"Welcome\",\"body\":\"<h1>Course home</h1>"
                                + "<a href='/courses/42/pages/notes'>Read notes</a>\"}"; break;
                    case "/api/v1/courses/42/tabs":
                        body = "[{\"id\":\"home\",\"label\":\"Home\",\"html_url\":\"/courses/42\"},"
                                + "{\"id\":\"modules\",\"label\":\"Modules\",\"html_url\":\"/courses/42/modules\"},"
                                + "{\"id\":\"syllabus\",\"label\":\"Syllabus\",\"html_url\":\"/courses/42/assignments/syllabus\"},"
                                + "{\"id\":\"files\",\"label\":\"Files\",\"html_url\":\"/courses/42/files\",\"hidden\":true}]"; break;
                    case "/api/v1/courses/43/tabs":
                        body = "[{\"id\":\"modules\",\"label\":\"Modules\",\"html_url\":\"/courses/43/modules\"}]"; break;
                    case "/api/v1/courses/42/pages/notes":
                        body = "{\"url\":\"notes\",\"title\":\"Notes\",\"body\":\"<p>Bring your notes.</p>"
                                + "<a href='/courses/42/pages/extra'>Extra notes</a>"
                                + "<a href='/files/8/download'>Week 8 handout</a>\"}"; break;
                    case "/api/v1/courses/42/pages/locked":
                        body = "{\"url\":\"locked\",\"locked_for_user\":true}"; break;
                    case "/api/v1/courses/43/pages/schedule":
                        body = "{\"url\":\"schedule\",\"title\":\"Schedule\",\"body\":\"Lecture schedule.\"}"; break;
                    case "/api/v1/courses/42/pages":
                        body = "[{\"url\":\"welcome\",\"title\":\"Welcome\"},{\"url\":\"notes\",\"title\":\"Notes\"}]"; break;
                    case "/api/v1/courses/42/files":
                        body = "[{\"id\":7,\"display_name\":\"Readings PDF\",\"content-type\":\"application/pdf\"}]"; break;
                    case "/api/v1/courses/42/files/7":
                        body = "{\"id\":7,\"display_name\":\"Readings.pdf\",\"content-type\":\"application/pdf\","
                                + "\"url\":\"/courses/42/files/7/download\"}"; break;
                    case "/api/v1/courses/42/files/8":
                        body = "{\"id\":8,\"display_name\":\"Week 8 handout.pdf\",\"content-type\":\"application/pdf\","
                                + "\"url\":\"/courses/42/files/7/download\"}"; break;
                    case "/courses/42/files/7/download":
                        if (holdPdf != null) {
                            exchange.sendResponseHeaders(200, 64);
                            try (var response = exchange.getResponseBody()) {
                                response.write('%');
                                response.flush();
                                holdPdf.await();
                            }
                            catch (InterruptedException interrupted) {
                                Thread.currentThread().interrupt();
                            }
                            return;
                        }
                        final byte[] pdf = fixturePdf();
                        exchange.sendResponseHeaders(200, pdf.length);
                        try (var response = exchange.getResponseBody()) {
                            response.write(pdf);
                        }
                        return;
                    case "/api/v1/courses/42/modules":
                        body = "[{\"id\":12,\"name\":\"Start Here\"},{\"id\":22,\"name\":\"Week 2\"},"
                                + "{\"id\":13,\"name\":\"Week 10\"}]"; break;
                    case "/api/v1/courses/42/modules/22/items":
                        body = "[{\"id\":26,\"title\":\"Notes\",\"type\":\"Page\",\"page_url\":\"notes\"}]"; break;
                    case "/api/v1/courses/42/modules/13/items":
                        body = "[{\"id\":28,\"title\":\"Welcome\",\"type\":\"Page\",\"page_url\":\"welcome\"}]"; break;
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
            final byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, bytes.length);
            try (var response = exchange.getResponseBody()) {
                response.write(bytes);
            }
        });
        server.start();
    }

    private static byte[] fixturePdf() throws IOException {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            final PDPage page = new PDPage();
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

    public List<String> requests() {
        return List.copyOf(requests);
    }

    @Override public void close() { server.stop(0); workers.shutdownNow(); }
}
