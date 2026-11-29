package view;

import interface_adapter.browse_course.BrowseCourseController;
import interface_adapter.browse_course.BrowseCourseViewModel;
import java.awt.BorderLayout;
import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;
import javax.swing.JButton;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JPopupMenu;
import javax.swing.JMenuItem;
import javax.swing.JTextField;
import javax.swing.event.HyperlinkEvent;

public final class BrowseCourseView extends JPanel {
    private final JTextField address = new JTextField(35);
    private final JButton open = new JButton("Open course");
    private final JButton original = new JButton("Open original in Canvas");
    private final JButton recent = new JButton("Recent courses");
    private final JButton failedPage = new JButton("Open requested Page in Canvas");
    private final JLabel title = new JLabel();
    private final JLabel status = new JLabel();
    private final JEditorPane preview = new JEditorPane("text/html", "");
    private final CourseDirectoryTree directory;
    private long courseRevision;
    private String renderedHtml = "";

    public BrowseCourseView(BrowseCourseController controller, BrowseCourseViewModel model) {
        super(new BorderLayout(8, 8));
        JLabel label = new JLabel("Canvas course URL");
        label.setLabelFor(address);
        JPanel controls = new JPanel();
        controls.add(label);
        controls.add(address);
        controls.add(open);
        controls.add(recent);
        controls.add(original);
        JPanel header = new JPanel(new BorderLayout());
        title.putClientProperty("html.disable", Boolean.TRUE);
        header.add(controls, BorderLayout.NORTH);
        header.add(title, BorderLayout.SOUTH);
        add(header, BorderLayout.NORTH);
        preview.setEditable(false);
        directory = new CourseDirectoryTree(controller, (source, inApp) -> {
            var state = model.state();
            if (state.loading) { return; }
            if (!inApp || !controller.follow(state.courseId, source)) { openExternal(source); }
        });
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,
                new JScrollPane(directory), new JScrollPane(preview));
        split.setDividerLocation(270);
        add(split, BorderLayout.CENTER);
        JPanel footer = new JPanel(new BorderLayout());
        footer.add(status, BorderLayout.CENTER);
        footer.add(failedPage, BorderLayout.EAST);
        add(footer, BorderLayout.SOUTH);

        open.addActionListener(event -> controller.open(address.getText()));
        recent.addActionListener(event -> {
            JPopupMenu menu = new JPopupMenu();
            for (String link : controller.recentCourses()) {
                JMenuItem item = new JMenuItem(link);
                item.addActionListener(choice -> {
                    address.setText(link);
                    controller.open(link);
                });
                menu.add(item);
            }
            if (menu.getComponentCount() == 0) {
                JMenuItem empty = new JMenuItem("No recent courses");
                empty.setEnabled(false);
                menu.add(empty);
            }
            menu.show(recent, 0, recent.getHeight());
        });
        address.addActionListener(event -> open.doClick());
        original.addActionListener(event -> openExternal(model.state().source));
        failedPage.addActionListener(event -> openExternal(model.failedPage()));
        preview.addHyperlinkListener(event -> {
            var state = model.state();
            if (event.getEventType() != HyperlinkEvent.EventType.ACTIVATED || state.loading
                    || state.source == null || event.getDescription() == null) { return; }
            try {
                URI link = state.source.resolve(event.getDescription().replace(" ", "%20"));
                if (controller.isModulesLink(state.courseId, link)) {
                    directory.showModules();
                } else if (!controller.follow(state.courseId, link)) {
                    openExternal(link);
                }
            } catch (IllegalArgumentException exception) {
                status.setText("This link could not be opened.");
            }
        });

        model.addListener(event -> {
            var state = model.state();
            if (model.courseRevision() != courseRevision) {
                courseRevision = model.courseRevision();
                directory.showCourse(state.courseId, model.modulesHome(), state.html.isEmpty() && !model.modulesHome());
            }
            failedPage.setVisible(model.failedPage() != null);
            render(state);
        });
        failedPage.setVisible(false);
        render(model.state());
    }

    private void render(BrowseCourseViewModel.State state) {
        address.setEnabled(!state.loading);
        open.setEnabled(!state.loading);
        recent.setEnabled(!state.loading);
        original.setEnabled(state.source != null);
        title.setText(state.title);
        status.setText(state.status);
        if (!renderedHtml.equals(state.html)) {
            renderedHtml = state.html;
            preview.setText(CanvasPageHtml.preview(renderedHtml));
            preview.setCaretPosition(0);
        }
    }

    private void openExternal(URI target) {
        if (target == null || target.getHost() == null || target.getUserInfo() != null
                || !("https".equalsIgnoreCase(target.getScheme()) || "http".equalsIgnoreCase(target.getScheme()))) {
            status.setText("This link could not be opened.");
            return;
        }
        try {
            Desktop.getDesktop().browse(target);
        } catch (IOException | UnsupportedOperationException | SecurityException exception) {
            JTextField url = new JTextField(target.toASCIIString(), 40);
            url.setEditable(false);
            JOptionPane.showMessageDialog(this, url, "Open this address in your browser",
                    JOptionPane.INFORMATION_MESSAGE);
        }
    }
}
