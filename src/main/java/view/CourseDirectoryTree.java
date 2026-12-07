package view;

import java.awt.Component;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.net.URI;
import java.util.List;
import java.util.function.Consumer;

import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JTree;
import javax.swing.KeyStroke;
import javax.swing.event.TreeExpansionEvent;
import javax.swing.event.TreeExpansionListener;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeCellRenderer;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;

import interface_adapter.browse_course.BrowseCourseController;
import interface_adapter.browse_course.BrowseCourseDirectory.Directory;
import interface_adapter.browse_course.BrowseCourseDirectory.Row;
import interface_adapter.browse_course.BrowseCourseDirectory.Section;
import interface_adapter.browse_course.BrowseCourseDirectory.Tab;

final class CourseDirectoryTree extends JTree implements TreeExpansionListener {
    private static final class Node extends DefaultMutableTreeNode {
        final Section section;
        final Row row;
        URI link;
        boolean loading;
        boolean loaded;

        Node(String label, Section section, Row row) {
            super(label);
            this.section = section;
            this.row = row;
        }

        boolean expandable() {
            return section != null || (row != null && row.moduleId > 0);
        }
    }

    /** The title and Canvas link of the selected tree entry, whether it is a tab or a listed item. */
    static final class SelectedResource {
        final String title;
        final URI source;

        SelectedResource(String title, URI source) {
            this.title = title;
            this.source = source;
        }
    }

    private final BrowseCourseController controller;
    private final DefaultTreeModel tree = new DefaultTreeModel(new Node("", null, null));
    private Node modules;
    private long courseId;

    CourseDirectoryTree(BrowseCourseController controller, Consumer<URI> open) {
        this.controller = controller;
        setModel(tree);
        setRootVisible(false);
        setShowsRootHandles(true);
        getAccessibleContext().setAccessibleName("Course materials");
        setCellRenderer(new DefaultTreeCellRenderer() {
            @Override
            public Component getTreeCellRendererComponent(JTree source, Object value, boolean selected,
                    boolean expanded, boolean leaf, int row, boolean focused) {
                putClientProperty("html.disable", Boolean.TRUE);
                super.getTreeCellRendererComponent(source, value, selected, expanded, leaf, row, focused);
                final Node node = (Node) value;
                if (node.row != null && node.row.indent > 0) {
                    setText("\u00a0".repeat(node.row.indent * 3) + getText());
                }
                return this;
            }
        });
        addTreeExpansionListener(this);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent event) {
                // Right-click selects the item for Save without opening it.
                if (javax.swing.SwingUtilities.isRightMouseButton(event)) {
                    final TreePath path = getPathForLocation(event.getX(), event.getY());
                    if (path != null) {
                        setSelectionPath(path);
                        requestFocusInWindow();
                    }
                }
            }

            @Override
            public void mouseClicked(MouseEvent event) {
                if (event.getClickCount() == 1 && javax.swing.SwingUtilities.isLeftMouseButton(event)) {
                    activate(getPathForLocation(event.getX(), event.getY()), open);
                }
            }
        });
        getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("ENTER"), "openEntry");
        getActionMap().put("openEntry", new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent event) {
                activate(getSelectionPath(), open);
            }
        });
    }

    private void activate(TreePath path, Consumer<URI> open) {
        if (path == null) {
            return;
        }
        final Node node = (Node) path.getLastPathComponent();
        if (node.row != null && node.row.source != null) {
            controller.discoverPageAttachments(courseId, node.row.source);
            open.accept(node.row.source);
        }
        else if (node.link != null) {
            open.accept(node.link);
        }
    }

    long selectedModule() {
        final TreePath selection = getSelectionPath();
        if (selection == null) {
            return 0;
        }
        for (Object step : selection.getPath()) {
            final Node node = (Node) step;
            if (node.row != null && node.row.moduleId > 0) {
                return node.row.moduleId;
            }
        }
        return 0;
    }

    SelectedResource selectedResource() {
        final TreePath selection = getSelectionPath();
        if (selection == null) {
            return null;
        }
        final Node node = (Node) selection.getLastPathComponent();
        if (node.row != null) {
            return node.row.source == null ? null : new SelectedResource(node.row.title, node.row.source);
        }
        // Top-level Canvas tabs (Syllabus, Pages, ...) keep their link on the node itself.
        if (node.link != null) {
            return new SelectedResource(String.valueOf(node.getUserObject()), node.link);
        }
        return null;
    }

    void showCourse(long id, boolean modulesHome, List<Tab> tabs, String warning) {
        courseId = id;
        modules = null;
        final Node root = new Node("", null, null);
        for (Tab tab : tabs) {
            final Node node = new Node(tab.title, tab.section, null);
            node.link = tab.source;
            if (tab.section != null) {
                pending(node);
            }
            root.add(node);
            if (tab.section == Section.MODULES) {
                modules = node;
            }
        }
        if (modulesHome && modules == null) {
            modules = new Node("Modules", Section.MODULES, null);
            pending(modules);
            root.insert(modules, 0);
        }
        if (!warning.isEmpty()) {
            root.add(new Node(warning, null, null));
        }
        tree.setRoot(root);
        if (modulesHome) {
            showModules();
        }
    }

    void showModules() {
        if (modules == null) {
            modules = new Node("Modules", Section.MODULES, null);
            pending(modules);
            final Node root = (Node) tree.getRoot();
            tree.insertNodeInto(modules, root, root.getChildCount());
        }
        final TreePath path = new TreePath(modules.getPath());
        expandPath(path);
        setSelectionPath(path);
        scrollPathToVisible(path);
        load(modules);
    }

    @Override
    public void treeExpanded(TreeExpansionEvent event) {
        load((Node) event.getPath().getLastPathComponent());
    }

    @Override public void treeCollapsed(TreeExpansionEvent event) { }

    private void load(Node node) {
        if (!node.expandable() || node.loading || node.loaded) {
            return;
        }
        node.loading = true;
        replaceWithMessage(node, "Loading…");
        if (node.section != null) {
            controller.listSection(courseId, node.section, result -> finish(node, result));
        }
        else {
            controller.listModuleItems(courseId, node.row.moduleId, result -> finish(node, result));
        }
    }

    private void finish(Node node, Directory result) {
        if (node.getRoot() != tree.getRoot()) {
            return;
        }
        if (result.error != null) {
            replaceWithMessage(node, result.error + " Collapse and reopen to retry.");
            node.loading = false;
            return;
        }
        node.loading = false;
        node.loaded = true;
        node.removeAllChildren();
        for (Row row : result.rows) {
            final Node child = new Node(row.title, null, row);
            if (child.expandable()) {
                pending(child);
            }
            node.add(child);
        }
        for (String warning : result.warnings) {
            node.add(new Node(warning, null, null));
        }
        if (node.getChildCount() == 0) {
            node.add(new Node("No items available.", null, null));
        }
        refresh(node);
    }

    private void replaceWithMessage(Node node, String message) {
        node.removeAllChildren();
        node.add(new Node(message, null, null));
        refresh(node);
    }

    private void refresh(Node node) {
        final TreePath path = new TreePath(node.getPath());
        final boolean expanded = isExpanded(path);
        tree.nodeStructureChanged(node);
        if (expanded) {
            expandPath(path);
        }
    }

    private static void pending(Node node) {
        node.add(new Node("Expand to load", null, null));
    }
}
