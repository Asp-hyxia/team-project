package app;

import data_access.UnconfiguredAgentGateway;
import data_access.canvas.CanvasResourceGateway;
import data_access.canvas.CanvasCourseContentGateway;
import data_access.canvas.LocalRecentCourses;
import data_access.deepseek.DeepSeekQuestionModelGateway;
import data_access.gemini.GeminiAgentGateway;
import data_access.mcp.HttpMcpToolGateway;
import infrastructure.mcp.CanvasMcpServer;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.net.URI;
import java.util.Arrays;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JFrame;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import use_case.ask_page.AgentGateway;
import use_case.browse_course.BrowseCourseInteractor;
import use_case.question_answering.CourseQuestionException;
import use_case.question_answering.QuestionModelGateway;

/** Launch with Canvas origin/token or an existing compatible MCP endpoint/token. */
public final class Main {
    private Main() { }

    public static void main(String[] args) {
        ExecutorService worker = Executors.newFixedThreadPool(2);
        CanvasMcpServer localServer = null;
        try {
            if (Arrays.asList(args).contains("--uc2-deepseek")) {
                QuestionModelGateway model = DeepSeekQuestionModelGateway.fromEnvironment();
                SwingUtilities.invokeLater(() -> showWindow(AppBuilder.buildUc2Demo(worker, model,
                        "UC2 demo: simulated course and DeepSeek"), worker, null, 1150));
                return;
            }
            if (Arrays.asList(args).contains("--uc2-demo")) {
                SwingUtilities.invokeLater(() -> showWindow(AppBuilder.buildUc2Demo(worker), worker, null, 1150));
                return;
            }
            String mcpUrl = System.getenv("MCP_URL");
            String mcpToken = System.getenv("MCP_TOKEN");
            URI endpoint;
            BrowseCourseInteractor browser;
            String initialCourse;
            if (mcpUrl == null || mcpUrl.isBlank()) {
                Connection connection = canvasConnection();
                if (connection == null) { worker.shutdownNow(); return; }
                URI canvasOrigin = connection.origin;
                initialCourse = connection.courseUrl;
                CanvasResourceGateway canvas = new CanvasResourceGateway(canvasOrigin, connection.token);
                browser = new BrowseCourseInteractor(canvas, canvasOrigin, new LocalRecentCourses(canvasOrigin));
                mcpToken = UUID.randomUUID().toString();
                localServer = new CanvasMcpServer(canvas, canvas, new CanvasCourseContentGateway(canvas), mcpToken);
                endpoint = localServer.getEndpoint();
            }
            else {
                endpoint = URI.create(mcpUrl);
                browser = null;
                initialCourse = null;
            }
            HttpMcpToolGateway tools = new HttpMcpToolGateway(endpoint, mcpToken,
                    Set.of("list_courses", "list_resources", "read_page", "list_content", "read_content"));
            AgentGateway agent = System.getenv("GEMINI_API_KEY") == null || System.getenv("GEMINI_API_KEY").isBlank()
                    ? new UnconfiguredAgentGateway() : GeminiAgentGateway.fromEnvironment();
            CanvasMcpServer server = localServer;
            QuestionModelGateway questionModel = browser == null ? null :
                    agent instanceof QuestionModelGateway ? (QuestionModelGateway) agent : questionModel();
            SwingUtilities.invokeLater(() -> showWindow(
                    AppBuilder.buildMcpWorkspace(tools, agent, worker, browser, questionModel, initialCourse),
                    worker, server, browser == null ? 1150 : 1400));
        }
        catch (Exception exception) {
            worker.shutdownNow();
            if (localServer != null) { localServer.close(); }
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(null,
                    "Check the Canvas connection and your configured Gemini or DeepSeek key.",
                    "Application configuration", JOptionPane.ERROR_MESSAGE));
        }
    }

    private static void showWindow(JComponent view, ExecutorService worker, CanvasMcpServer server, int width) {
        JFrame frame = new JFrame("Canvas Academic Assistant");
        frame.setContentPane(view);
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter() {
            @Override public void windowClosed(WindowEvent event) {
                worker.shutdownNow();
                if (server != null) { server.close(); }
            }
        });
        frame.setSize(width, 750);
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    private static QuestionModelGateway questionModel() {
        try {
            return DeepSeekQuestionModelGateway.fromEnvironment();
        } catch (CourseQuestionException exception) {
            return prompt -> { throw new CourseQuestionException(CourseQuestionException.Code.MODEL_UNAVAILABLE); };
        }
    }

    private static Connection canvasConnection() throws Exception {
        String origin = System.getenv("CANVAS_ORIGIN");
        String token = System.getenv("CANVAS_TOKEN");
        if (origin != null && !origin.isBlank() && token != null && !token.isBlank()) {
            return new Connection(URI.create(origin), token, null);
        }
        AtomicReference<Connection> result = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            JTextField course = new JTextField("https://q.utoronto.ca/courses/", 32);
            JPasswordField password = new JPasswordField(32);
            JPanel fields = new JPanel(new java.awt.GridLayout(0, 1, 0, 4));
            fields.add(new JLabel("Canvas course URL"));
            fields.add(course);
            fields.add(new JLabel("Canvas API token"));
            fields.add(password);
            while (JOptionPane.showConfirmDialog(null, fields, "Add Canvas course",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
                char[] secret = password.getPassword();
                try {
                    URI url = URI.create(course.getText().strip());
                    if ("https".equalsIgnoreCase(url.getScheme()) && url.getHost() != null
                            && url.getUserInfo() == null && url.getRawPath() != null
                            && url.getRawQuery() == null && url.getRawFragment() == null
                            && url.getRawPath().matches("/courses/[1-9][0-9]*/?")
                            && !new String(secret).isBlank()) {
                        result.set(new Connection(url.resolve("/"), new String(secret).strip(), url.toString()));
                        break;
                    }
                } catch (IllegalArgumentException ignored) {
                    // The message below covers invalid URLs and missing tokens.
                } finally {
                    Arrays.fill(secret, '\0');
                    password.setText("");
                }
                JOptionPane.showMessageDialog(null, "Enter a Canvas course URL and API token.");
            }
        });
        return result.get();
    }

    private static final class Connection {
        private final URI origin;
        private final String token;
        private final String courseUrl;

        private Connection(URI origin, String token, String courseUrl) {
            this.origin = origin;
            this.token = token;
            this.courseUrl = courseUrl;
        }
    }
}
