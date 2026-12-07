package view;

import interface_adapter.browse_course.BrowseCourseController;
import interface_adapter.browse_course.BrowseCourseViewModel;
import interface_adapter.find_resources.ResourcesViewModel;
import interface_adapter.find_resources.ResourcesViewModel.CourseOption;
import interface_adapter.saved_resources.SaveResourceController;
import java.awt.BorderLayout;
import java.awt.Desktop;
import java.awt.FlowLayout;
import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.event.HyperlinkEvent;
import org.jsoup.Jsoup;
import org.jsoup.safety.Safelist;
import java.awt.Point;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.net.URISyntaxException;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.Element;
import javax.swing.text.html.HTML;
import javax.swing.text.html.HTMLDocument;

public final class BrowseCourseView extends JPanel {
    /** The href and visible text of a link in the preview. */
    private static final class PreviewLink {
        final String href;
        final String text;

        PreviewLink(String href, String text) {
            this.href = href;
            this.text = text;
        }
    }
    private final JTextField address = new JTextField(24);
    private final JButton open = new JButton("Open course");
    private final JButton original = new JButton("Open original in Canvas");
    private final JButton recent = new JButton("Recent courses");
    private final JLabel title = new JLabel();
    private final JLabel status = new JLabel();
    private final JEditorPane preview = new JEditorPane("text/html", "");
    private final JPanel courseContent = new JPanel(new BorderLayout());
    private String renderedHtml = "";
    private URI renderedSource;
    private long courseRevision;

    public BrowseCourseView(BrowseCourseController controller, BrowseCourseViewModel model) {
        this(controller, model, null, null, null, null);
    }

    public BrowseCourseView(BrowseCourseController controller, BrowseCourseViewModel model,
            SaveResourceController saveController) {
        this(controller, model, null, saveController, null, null);
    }

    BrowseCourseView(BrowseCourseController controller, BrowseCourseViewModel model, Consumer<URI> browser) {
        this(controller, model, browser, null, null, null);
    }

    public BrowseCourseView(BrowseCourseController controller, BrowseCourseViewModel model,
            SaveResourceController saveController, ResourcesViewModel favorites, Runnable reloadFavorites) {
        this(controller, model, null, saveController, favorites, reloadFavorites);
    }

    private BrowseCourseView(BrowseCourseController controller, BrowseCourseViewModel model, Consumer<URI> browser,
            SaveResourceController saveController, ResourcesViewModel favorites, Runnable reloadFavorites) {
        super(new BorderLayout(8, 8));
        Consumer<URI> openLink = browser == null ? this::openExternal : browser;
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEADING, 6, 4));
        JPanel controls = new JPanel(new BorderLayout());
        if (favorites == null) {
            JLabel label = new JLabel("Canvas course URL");
            label.setLabelFor(address);
            JPanel linkRow = new JPanel(new BorderLayout(6, 0));
            linkRow.add(label, BorderLayout.WEST);
            linkRow.add(address, BorderLayout.CENTER);
            controls.add(linkRow, BorderLayout.NORTH);
            actions.add(open);
            actions.add(recent);
        }
        else {
            controls.add(favoritesPicker(controller, model, favorites, reloadFavorites), BorderLayout.NORTH);
        }
        actions.add(original);
        controls.add(actions, BorderLayout.SOUTH);
        JPanel header = new JPanel(new BorderLayout());
        title.putClientProperty("html.disable", Boolean.TRUE);
        header.add(controls, BorderLayout.NORTH);
        header.add(title, BorderLayout.SOUTH);
        add(header, BorderLayout.NORTH);
        CourseDirectoryTree directory = new CourseDirectoryTree(controller, openLink);
        JButton save = new JButton("Save selected resource");
        if (saveController != null) {
            save.setEnabled(false);
            save.setToolTipText("Right-click an item to select it without opening it, then click Save.");
            actions.add(save);
            save.addActionListener(event -> {
                var state = model.state();
                var resource = directory.selectedResource();
                if (!state.loading && state.courseId > 0 && resource != null) {
                    saveController.save(resource.title, resource.source.toASCIIString(),
                            state.courseId, state.courseName);
                }
            });
        }
        JButton findAttachments = new JButton("Find module PDFs");
        findAttachments.setToolTipText("Select a module to check its Pages for linked PDFs.");
        findAttachments.setEnabled(false);
        actions.add(findAttachments);
        directory.addTreeSelectionListener(event -> {
            findAttachments.setEnabled(!model.state().loading && directory.selectedModule() > 0);
            save.setEnabled(!model.state().loading && directory.selectedResource() != null);
        });
        findAttachments.addActionListener(event ->
                controller.discoverModuleAttachments(model.state().courseId, directory.selectedModule()));
        JScrollPane directoryPane = new JScrollPane(directory);
        JSplitPane previewLayout = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, directoryPane, new JScrollPane(preview));
        previewLayout.setDividerLocation(230);
        courseContent.add(previewLayout, BorderLayout.CENTER);
        add(courseContent, BorderLayout.CENTER);
        add(status, BorderLayout.SOUTH);
        preview.setEditable(false);

        open.addActionListener(event -> controller.open(address.getText()));
        address.addActionListener(event -> open.doClick());
        original.addActionListener(event -> {
            var state = model.state();
            openLink.accept(state.pageSource == null ? state.source : state.pageSource);
        });
        preview.addHyperlinkListener(event -> {
            var state = model.state();
            if (event.getEventType() != HyperlinkEvent.EventType.ACTIVATED || state.loading
                    || state.pageSource == null || event.getDescription() == null) { return; }
            try {
                URI target = state.pageSource.resolve(event.getDescription().replace(" ", "%20"));
                if (controller.isModulesLink(state.courseId, target)) {
                    directory.showModules();
                    return;
                }
                if (!controller.follow(state.courseId, target, () -> openLink.accept(target))) {
                    openLink.accept(target);
                }
            } catch (IllegalArgumentException exception) {
                status.setText("This link could not be opened.");
            }
        });
        if (saveController != null) {
            preview.setToolTipText("Right-click a link to save it.");
            preview.addMouseListener(new MouseAdapter() {
                @Override public void mousePressed(MouseEvent event) { showSaveMenu(event); }
                @Override public void mouseReleased(MouseEvent event) { showSaveMenu(event); }

                private void showSaveMenu(MouseEvent event) {
                    if (!event.isPopupTrigger()) { return; }
                    var state = model.state();
                    if (state.loading || state.courseId <= 0 || state.pageSource == null) { return; }
                    PreviewLink link = linkAt(event.getPoint());
                    if (link == null) { return; }
                    URI target;
                    try {
                        target = savableLink(state.pageSource, link.href);
                    } catch (IllegalArgumentException | URISyntaxException exception) {
                        status.setText("This link could not be saved.");
                        return;
                    }
                    if (target == null) { return; }
                    String name = link.text.isEmpty() ? target.toASCIIString() : link.text;
                    JMenuItem item = new JMenuItem("Save link \"" + shorten(name) + "\"");
                    item.putClientProperty("html.disable", Boolean.TRUE);
                    item.addActionListener(choice ->
                            saveController.save(name, target.toASCIIString(), state.courseId, state.courseName));
                    JPopupMenu menu = new JPopupMenu();
                    menu.add(item);
                    menu.show(preview, event.getX(), event.getY());
                }
            });
        }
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
        model.addListener(event -> {
            var state = model.state();
            findAttachments.setEnabled(!state.loading && directory.selectedModule() > 0);
            if (state.courseId > 0 && !state.loading && model.courseRevision() != courseRevision) {
                courseRevision = model.courseRevision();
                directory.showCourse(state.courseId, model.modulesHome(), model.tabs(), model.navigationWarning());
                if (state.pageSource == null && previewLayout.getParent() == courseContent) {
                    previewLayout.setLeftComponent(null);
                    courseContent.remove(previewLayout);
                    courseContent.add(directoryPane, BorderLayout.CENTER);
                } else if (state.pageSource != null && directoryPane.getParent() == courseContent) {
                    courseContent.remove(directoryPane);
                    previewLayout.setLeftComponent(directoryPane);
                    courseContent.add(previewLayout, BorderLayout.CENTER);
                }
                courseContent.revalidate();
                courseContent.repaint();
            }
            save.setEnabled(!state.loading && directory.selectedResource() != null);
            render(state);
        });
        render(model.state());
    }

    private static JPanel favoritesPicker(BrowseCourseController controller, BrowseCourseViewModel browse,
            ResourcesViewModel favorites, Runnable reloadFavorites) {
        JComboBox<CourseOption> picker = new JComboBox<>();
        picker.setPrototypeDisplayValue(new CourseOption(0, "Select a Canvas course"));
        picker.setEnabled(false);
        picker.setRenderer(new DefaultListCellRenderer() {
            @Override
            public java.awt.Component getListCellRendererComponent(JList<?> list, Object value,
                    int index, boolean selected, boolean focused) {
                putClientProperty("html.disable", Boolean.TRUE);
                return super.getListCellRendererComponent(list, value == null ? "Select a course" : value,
                        index, selected, focused);
            }
        });
        JLabel label = new JLabel("Canvas favorites");
        label.setLabelFor(picker);
        JLabel listStatus = new JLabel("Loading Canvas favorites…");
        JButton reload = new JButton("Reload favorites");
        JPanel row = new JPanel(new BorderLayout(6, 2));
        row.add(label, BorderLayout.WEST);
        row.add(picker, BorderLayout.CENTER);
        row.add(reload, BorderLayout.EAST);
        row.add(listStatus, BorderLayout.SOUTH);

        picker.addActionListener(event -> {
            CourseOption selected = (CourseOption) picker.getSelectedItem();
            var state = browse.state();
            if (selected != null && !state.loading && selected.id != state.courseId) {
                controller.open(selected.id);
            }
        });
        reload.addActionListener(event -> {
            reload.setEnabled(false);
            listStatus.setText("Refreshing Canvas favorites…");
            listStatus.setVisible(true);
            reloadFavorites.run();
        });
        favorites.addListener(event -> SwingUtilities.invokeLater(() -> {
            var catalog = favorites.getState();
            var state = browse.state();
            CourseOption selected = (CourseOption) picker.getSelectedItem();
            long selectedId = state.loading && selected != null ? selected.id : state.courseId;
            var options = new DefaultComboBoxModel<>(catalog.courses.toArray(new CourseOption[0]));
            options.setSelectedItem(findCourse(catalog.courses, selectedId));
            picker.setModel(options);
            picker.setEnabled(!state.loading && options.getSize() > 0);
            reload.setEnabled(true);
            listStatus.setText(catalog.message);
            listStatus.setVisible(catalog.courses.isEmpty());
        }));
        browse.addListener(event -> {
            var state = browse.state();
            picker.setEnabled(!state.loading && picker.getItemCount() > 0);
            if (!state.loading) {
                picker.setSelectedItem(findCourse(favorites.getState().courses, state.courseId));
            }
        });
        return row;
    }

    private static CourseOption findCourse(List<CourseOption> favorites, long courseId) {
        return favorites.stream().filter(course -> course.id == courseId).findFirst().orElse(null);
    }

    private void render(BrowseCourseViewModel.State state) {
        address.setEnabled(!state.loading);
        open.setEnabled(!state.loading);
        recent.setEnabled(!state.loading);
        original.setEnabled(state.source != null);
        title.setText(state.courseName);
        status.setText(state.status);
        if (!renderedHtml.equals(state.html) || !java.util.Objects.equals(renderedSource, state.pageSource)) {
            renderedHtml = state.html;
            renderedSource = state.pageSource;
            preview.setText(state.pageSource == null ? "" : safePreview(state));
            preview.setCaretPosition(0);
        }
    }

    private static String safePreview(BrowseCourseViewModel.State state) {
        var document = Jsoup.parseBodyFragment(state.html);
        document.select("a[data-api-endpoint]").forEach(link -> {
            try {
                URI metadata = state.pageSource.resolve(link.attr("data-api-endpoint")).normalize();
                String prefix = "/api/v1/courses/" + state.courseId + "/";
                String path = metadata.getRawPath();
                if (path != null && path.startsWith(prefix) && metadata.getUserInfo() == null
                        && state.pageSource.getScheme().equalsIgnoreCase(metadata.getScheme())
                        && state.pageSource.getAuthority().equalsIgnoreCase(metadata.getAuthority())) {
                    String item = path.substring(prefix.length());
                    if (item.startsWith("pages/") || item.equals("modules")) {
                        link.attr("href", path.substring("/api/v1".length()));
                    }
                }
            } catch (IllegalArgumentException ignored) {
                // The original href remains available.
            }
        });
        return Jsoup.clean(document.body().html(), state.pageSource.toASCIIString(),
                Safelist.relaxed().removeTags("img").removeProtocols("a", "href", "ftp", "mailto"));
    }

    /** Finds the <a> element under the mouse, if any, together with its full visible text. */
    private PreviewLink linkAt(Point point) {
        if (!(preview.getDocument() instanceof HTMLDocument)) {
            return null;
        }

        HTMLDocument document = (HTMLDocument) preview.getDocument();
        int position = preview.viewToModel2D(point);

        if (position < 0) {
            return null;
        }

        Element element = document.getCharacterElement(position);
        Object anchor = element.getAttributes().getAttribute(HTML.Tag.A);

        if (!(anchor instanceof AttributeSet)) {
            return null;
        }

        Object href = ((AttributeSet) anchor).getAttribute(HTML.Attribute.HREF);

        if (href == null) {
            return null;
        }

        // Link text can span several elements, e.g. <a><b>Course</b> Syllabus</a>.
        int start = element.getStartOffset();
        int end = element.getEndOffset();

        while (start > 0 && sameAnchor(document, start - 1, anchor)) {
            start = document.getCharacterElement(start - 1).getStartOffset();
        }

        while (end < document.getLength() && sameAnchor(document, end, anchor)) {
            end = document.getCharacterElement(end).getEndOffset();
        }

        String text;
        try {
            text = document
                    .getText(start, end - start)
                    .replaceAll("\\s+", " ")
                    .trim();
        } catch (BadLocationException exception) {
            text = "";
        }

        return new PreviewLink(href.toString(), text);
    }

    private static boolean sameAnchor(
            HTMLDocument document,
            int position,
            Object anchor) {
        return anchor.equals(
                document.getCharacterElement(position)
                        .getAttributes()
                        .getAttribute(HTML.Tag.A));
    }

    /** Resolves a preview href to a savable web address, or null if it should not be saved. */
    private static URI savableLink(
            URI page,
            String href) throws URISyntaxException {
        String trimmed = href.trim();

        if (trimmed.isEmpty() || trimmed.startsWith("#")) {
            return null;
        }

        URI target = page.resolve(trimmed.replace(" ", "%20")).normalize();
        String scheme = target.getScheme();

        if (target.getHost() == null
                || target.getUserInfo() != null
                || !("https".equalsIgnoreCase(scheme)
                || "http".equalsIgnoreCase(scheme))) {
            return null;
        }

        if (target.getHost().equalsIgnoreCase(page.getHost())) {
            // Canvas file links can carry access tokens (?verifier=...);
            // keep only the page address.
            target = new URI(
                    target.getScheme(),
                    target.getAuthority(),
                    target.getPath(),
                    null,
                    null);
        }

        return target;
    }

    private static String shorten(String text) {
        return text.length() <= 50
                ? text
                : text.substring(0, 47) + "…";
    }

    public void openCourse(String courseUrl) {
        address.setText(courseUrl);
        open.doClick(0);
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
