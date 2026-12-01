package app;

import data_access.deepseek.DeepSeekQuestionModelGateway;
import infrastructure.mcp.CanvasMcpServer;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import use_case.question_answering.CourseQuestionException;
import use_case.question_answering.QuestionModelGateway;

/** Launch the Canvas application or a UC2 demo. */
public final class Main {
    private Main() { }

    public static void main(String[] args) {
        ExecutorService worker = Executors.newFixedThreadPool(2);
        if (Arrays.asList(args).contains("--uc2-deepseek")) {
            launchDeepSeekDemo(worker);
            return;
        }
        if (Arrays.asList(args).contains("--uc2-demo")) {
            SwingUtilities.invokeLater(() -> showWindow(AppBuilder.buildUc2Demo(worker), worker, null));
            return;
        }
        worker.shutdownNow();
        BrowseCourseMain.main(args);
    }

    private static void launchDeepSeekDemo(ExecutorService worker) {
        try {
            QuestionModelGateway model = DeepSeekQuestionModelGateway.fromEnvironment();
            SwingUtilities.invokeLater(() -> showWindow(
                    AppBuilder.buildUc2Demo(worker, model, "UC2 demo: simulated course and DeepSeek"),
                    worker, null));
        }
        catch (CourseQuestionException exception) {
            worker.shutdownNow();
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(null,
                    "Set DEEPSEEK_API_KEY in the run configuration to use --uc2-deepseek.",
                    "DeepSeek configuration", JOptionPane.ERROR_MESSAGE));
        }
    }

    private static void showWindow(JComponent contents, ExecutorService worker, CanvasMcpServer server) {
        JFrame frame = new JFrame("Canvas Academic Assistant");
        frame.setContentPane(contents);
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter() {
            @Override public void windowClosed(WindowEvent event) {
                worker.shutdownNow();
                if (server != null) {
                    server.close();
                }
            }
        });
        frame.setSize(1150, 650);
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

}
