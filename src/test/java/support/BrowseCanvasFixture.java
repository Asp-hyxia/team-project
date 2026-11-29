package support;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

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
                        body = "{\"url\":\"welcome\",\"title\":\"Welcome\",\"body\":\"<h1>Course home</h1>"
                                + "<a href='/courses/42/pages/notes'>Read notes</a>\"}"; break;
                    case "/api/v1/courses/42/pages/notes":
                        body = "{\"url\":\"notes\",\"title\":\"Notes\",\"body\":\"<p>Bring your notes.</p>\"}"; break;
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

    public URI origin() { return URI.create("http://127.0.0.1:" + server.getAddress().getPort()); }
    public List<String> requests() { return List.copyOf(requests); }
    @Override public void close() { server.stop(0); }
}
