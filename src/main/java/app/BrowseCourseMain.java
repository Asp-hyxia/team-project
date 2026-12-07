package app;

import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.LongFunction;

import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;

import data_access.canvas.CanvasCourseContentGateway;
import data_access.canvas.CanvasResourceGateway;
import data_access.canvas.LocalRecentCourses;
import data_access.deepseek.DeepSeekAcademicAnalysisGateway;
import data_access.deepseek.DeepSeekQuestionModelGateway;
import data_access.local.LocalCourseDefaults;
import data_access.mcp.HttpMcpToolGateway;
import infrastructure.mcp.CanvasMcpServer;
import use_case.academic_analysis.AcademicAnalysisException;
import use_case.browse_course.BrowseCourseInteractor;
import use_case.question_answering.CourseQuestionException;
import use_case.question_answering.QuestionModelGateway;
import view.ApiSettingsView;

/** Opens the live workspace and manages its connection settings. */
public final class BrowseCourseMain {
    private static final String SETTINGS = "Settings";
    private static final String SETUP_MESSAGE = "Enter your Canvas URL and access token to open the workspace.";
    private final JFrame frame = new JFrame("Canvas Academic Assistant");
    private final ApiSettingsView settingsView = new ApiSettingsView(this::applySettings);
    private LocalApiSettings settings = LocalApiSettings.empty();
    private Workspace workspace;

    private BrowseCourseMain() { }

    public static void main(String[] args) {
        final String initialCourse = args.length == 0 ? null : args[0];
        SwingUtilities.invokeLater(() -> new BrowseCourseMain().show(initialCourse));
    }

    private void show(String initialCourse) {
        final JTabbedPane setup = new JTabbedPane();
        setup.addTab(SETTINGS, settingsView);
        frame.setContentPane(setup);
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent event) {
                if (workspace != null) {
                    workspace.close();
                }
            }
        });
        frame.setSize(1400, 750);
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
        loadSettings(initialCourse);
    }

    private void loadSettings(String initialCourse) {
        try {
            settings = LocalApiSettings.load();
        }
        catch (IOException | IllegalArgumentException failure) {
            displayFields();
            settingsView.showStatus("The settings file could not be read. Enter your connection settings to continue.");
            return;
        }
        displayFields();
        if (settings.value("CANVAS_ORIGIN").isBlank() || settings.value("CANVAS_TOKEN").isBlank()) {
            settingsView.showStatus(SETUP_MESSAGE);
            return;
        }
        try {
            final boolean needsModel = settings.value("DEEPSEEK_API_KEY").isBlank();
            install(createWorkspace(settings, initialCourse), needsModel);
            if (needsModel) {
                settingsView.showStatus("Enter a DeepSeek API key to enable course questions and other AI features.");
            }
        }
        catch (IllegalArgumentException failure) {
            settingsView.showStatus(failure.getMessage());
        }
        catch (IOException failure) {
            settingsView.showStatus("Could not start the Canvas workspace. Check the settings and try again.");
        }
        catch (CourseQuestionException failure) {
            settingsView.showStatus("Check the DeepSeek API key and try again.");
        }
    }

    private void applySettings(Map<String, String> edits) {
        final LocalApiSettings next = settings.withEdits(edits);
        Workspace replacement = null;
        try {
            final boolean firstConnection = workspace == null;
            if (firstConnection || !settings.sameConnection(next)) {
                replacement = createWorkspace(next, null);
            }
            next.save();
            settings = next;
            displayFields();
            if (replacement != null) {
                install(replacement, !firstConnection);
                replacement = null;
            }
            settingsView.showStatus("Connection settings saved.");
        }
        catch (IllegalArgumentException failure) {
            settingsView.showStatus(failure.getMessage());
        }
        catch (IOException failure) {
            settingsView.showStatus("Could not apply settings. Check access to your home directory and try again.");
        }
        catch (CourseQuestionException failure) {
            settingsView.showStatus("Check the DeepSeek API key and try again.");
        }
        finally {
            if (replacement != null) {
                replacement.close();
            }
        }
    }

    private void displayFields() {
        settingsView.display(settings.formValues(), settings.environmentKeys());
    }

    private void install(Workspace replacement, boolean showSettings) {
        final Workspace previous = workspace;
        replacement.tabs.addTab(SETTINGS, settingsView);
        if (showSettings) {
            replacement.tabs.setSelectedComponent(settingsView);
        }
        frame.setContentPane(replacement.tabs);
        frame.revalidate();
        frame.repaint();
        workspace = replacement;
        if (previous != null) {
            previous.close();
        }
    }

    private static Workspace createWorkspace(LocalApiSettings config, String initialCourse)
            throws IOException, CourseQuestionException {
        final URI origin = canvasOrigin(config.value("CANVAS_ORIGIN"));
        final String token = config.value("CANVAS_TOKEN");
        if (token.isBlank() || token.indexOf('\n') >= 0 || token.indexOf('\r') >= 0) {
            throw new IllegalArgumentException("Enter a Canvas access token on one line.");
        }
        final CanvasResourceGateway canvas = new CanvasResourceGateway(origin, token);
        final QuestionModelGateway model = questionModel(config);
        final DeepSeekAcademicAnalysisGateway analysis = academicAnalysis(config);
        final var browse = new BrowseCourseInteractor(canvas, origin, new LocalRecentCourses(origin));
        final String bearer = UUID.randomUUID().toString();
        final ExecutorService worker = Executors.newFixedThreadPool(2);
        CanvasMcpServer server = null;
        try {
            server = new CanvasMcpServer(canvas, canvas, new CanvasCourseContentGateway(canvas), bearer);
            final var tools = new HttpMcpToolGateway(server.getEndpoint(), bearer, Set.of("list_content", "read_content"));
            final JTabbedPane tabs = AppBuilder.buildMcpWorkspace(tools, worker, browse, model, initialCourse,
                    courseDefaults(origin), canvas, canvas, canvas, analysis);
            return new Workspace(tabs, server, worker);
        }
        catch (IOException | RuntimeException failure) {
            worker.shutdownNow();
            if (server != null) {
                server.close();
            }
            throw failure;
        }
    }

    private static URI canvasOrigin(String address) {
        final String help = "Enter the HTTPS Canvas base URL, for example https://q.utoronto.ca.";
        final URI uri;
        try {
            uri = URI.create(address);
        }
        catch (IllegalArgumentException failure) {
            throw new IllegalArgumentException(help);
        }
        final boolean loopback = "http".equals(uri.getScheme()) && "127.0.0.1".equals(uri.getHost());
        if ((!"https".equals(uri.getScheme()) && !loopback) || uri.getHost() == null || uri.getUserInfo() != null
                || uri.getQuery() != null || uri.getFragment() != null
                || !(uri.getPath().isEmpty() || "/".equals(uri.getPath()))) {
            throw new IllegalArgumentException(help);
        }
        return uri;
    }

    private static LongFunction<List<String>> courseDefaults(URI origin) {
        try {
            return new LocalCourseDefaults(origin);
        }
        catch (IOException | SecurityException failure) {
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(null,
                    "Could not load course defaults. Check " + LocalCourseDefaults.FILE_NAME + " and restart.",
                    "UC2 course defaults", JOptionPane.WARNING_MESSAGE));
            return ignored -> List.of();
        }
    }

    private static QuestionModelGateway questionModel(LocalApiSettings config) throws CourseQuestionException {
        final String key = config.value("DEEPSEEK_API_KEY");
        if (key.isBlank()) {
            return prompt -> { throw new CourseQuestionException(CourseQuestionException.Code.MODEL_UNAVAILABLE); };
        }
        return DeepSeekQuestionModelGateway.fromCredentials(key, config.value("DEEPSEEK_MODEL"));
    }

    private static DeepSeekAcademicAnalysisGateway academicAnalysis(LocalApiSettings config) {
        try {
            return DeepSeekAcademicAnalysisGateway.fromCredentials(
                    config.value("DEEPSEEK_API_KEY"), config.value("DEEPSEEK_MODEL"));
        }
        catch (AcademicAnalysisException unavailable) {
            return null;
        }
    }

    private static final class Workspace {
        private final JTabbedPane tabs;
        private final CanvasMcpServer server;
        private final ExecutorService worker;

        private Workspace(JTabbedPane tabs, CanvasMcpServer server, ExecutorService worker) {
            this.tabs = tabs;
            this.server = server;
            this.worker = worker;
        }

        private void close() {
            worker.shutdownNow();
            server.close();
        }
    }
}
