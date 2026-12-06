package app;

import data_access.canvas.CanvasCourseContentGateway;
import data_access.canvas.CanvasResourceGateway;
import data_access.canvas.LocalRecentCourses;
import data_access.deepseek.DeepSeekQuestionModelGateway;
import data_access.local.LocalCourseDefaults;
import data_access.mcp.HttpMcpToolGateway;
import infrastructure.mcp.CanvasMcpServer;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.LongFunction;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import use_case.browse_course.BrowseCourseInteractor;
import use_case.question_answering.CourseQuestionException;
import use_case.question_answering.QuestionModelGateway;

/** Opens the UC3 workspace with the UC2 DeepSeek adapter. */
public final class BrowseCourseMain {
    private BrowseCourseMain() { }

    public static void main(String[] args) {
        ExecutorService worker = Executors.newFixedThreadPool(2);
        CanvasMcpServer localServer = null;
        try {
            URI origin = URI.create(required("CANVAS_ORIGIN"));
            var canvas = new CanvasResourceGateway(origin, required("CANVAS_TOKEN"));
            var model = questionModel();
            var defaults = courseDefaults(origin);
            var browse = new BrowseCourseInteractor(canvas, origin, new LocalRecentCourses(origin));
            String bearer = UUID.randomUUID().toString();
            localServer = new CanvasMcpServer(canvas, canvas, new CanvasCourseContentGateway(canvas), bearer);
            var tools = new HttpMcpToolGateway(localServer.getEndpoint(), bearer,
                    Set.of("list_content", "read_content"));
            CanvasMcpServer server = localServer;
            String initialCourse = args.length == 0 ? null : args[0];
            SwingUtilities.invokeLater(() -> {
                JFrame frame = new JFrame("Canvas Academic Assistant — Browse course");
                frame.setContentPane(
                        AppBuilder.buildMcpWorkspace(
                                tools,
                                worker,
                                browse,
                                model,
                                initialCourse,
                                defaults,
                                canvas,
                                canvas,
                                canvas
                        )
                );
                frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
                frame.addWindowListener(new WindowAdapter() {
                    @Override public void windowClosed(WindowEvent event) {
                        worker.shutdownNow();
                        server.close();
                    }
                });
                frame.setSize(1400, 750);
                frame.setLocationRelativeTo(null);
                frame.setVisible(true);
            });
        } catch (Exception failure) {
            worker.shutdownNow();
            if (localServer != null) { localServer.close(); }
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(null,
                    "Check CANVAS_ORIGIN, CANVAS_TOKEN, and DEEPSEEK_API_KEY.",
                    "Browse course configuration", JOptionPane.ERROR_MESSAGE));
        }
    }

    private static LongFunction<List<String>> courseDefaults(URI origin) {
        try {
            return new LocalCourseDefaults(origin);
        } catch (IOException | SecurityException failure) {
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(null,
                    "Could not load course defaults. Check " + LocalCourseDefaults.FILE_NAME + " and restart.",
                    "UC2 course defaults", JOptionPane.WARNING_MESSAGE));
            return ignored -> List.of();
        }
    }

    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) { throw new IllegalArgumentException(name + " is required."); }
        return value;
    }

    private static QuestionModelGateway questionModel() throws CourseQuestionException {
        String key = System.getenv("DEEPSEEK_API_KEY");
        if (key == null || key.isBlank()) {
            return prompt -> { throw new CourseQuestionException(CourseQuestionException.Code.MODEL_UNAVAILABLE); };
        }
        return DeepSeekQuestionModelGateway.fromEnvironment();
    }
}
