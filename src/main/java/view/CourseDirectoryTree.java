package view;

import interface_adapter.browse_course.BrowseCourseController;
import interface_adapter.browse_course.BrowseCourseViewModel.Directory;
import interface_adapter.browse_course.BrowseCourseViewModel.Row;
import interface_adapter.browse_course.BrowseCourseViewModel.Section;
import java.awt.Component;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.net.URI;
import java.util.Locale;
import java.util.function.BiConsumer;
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

final class CourseDirectoryTree extends JTree implements TreeExpansionListener {
    private static final class Node extends DefaultMutableTreeNode {
        final Section section;
        final Row row;
        boolean loading;
        boolean loaded;

        Node(String label, Section section, Row row) {
            super(label);
            this.section = section;
            this.row = row;
        }

        boolean expandable() { return section != null || (row != null && row.moduleId > 0); }
    }

    private final BrowseCourseController controller;
    private final DefaultTreeModel tree = new DefaultTreeModel(new Node("", null, null));
    private Node modules;
    private long courseId;

    CourseDirectoryTree(BrowseCourseController controller, BiConsumer<URI, Boolean> open) {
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
                Node node = (Node) value;
                if (node.row != null && node.row.indent > 0) {
                    setText("\u00a0".repeat(node.row.indent * 3) + getText());
                }
                return this;
            }
        });
        addTreeExpansionListener(this);
        addMouseListener(new MouseAdapter() {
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

    private void activate(TreePath path, BiConsumer<URI, Boolean> open) {
        if (path == null) { return; }
        Node node = (Node) path.getLastPathComponent();
        if (node.row != null && node.row.source != null) {
            Node parent = (Node) node.getParent();
            open.accept(node.row.source, parent.section == Section.PAGES);
        }
    }

    void showCourse(long id, boolean modulesHome, boolean fallback) {
        courseId = id;
        Node root = new Node("", null, null);
        for (Section section : Section.values()) {
            String name = section.name().toLowerCase(Locale.ROOT);
            Node node = new Node(Character.toUpperCase(name.charAt(0)) + name.substring(1), section, null);
            pending(node);
            root.add(node);
            if (section == Section.MODULES) { modules = node; }
        }
        tree.setRoot(root);
        if (modulesHome || fallback) { showModules(); }
        if (fallback) {
            expandPath(new TreePath(((Node) root.getChildAt(1)).getPath()));
            expandPath(new TreePath(((Node) root.getChildAt(2)).getPath()));
        }
    }

    void showModules() {
        if (modules == null) { return; }
        TreePath path = new TreePath(modules.getPath());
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
        if (!node.expandable() || node.loading || node.loaded) { return; }
        node.loading = true;
        replaceWithMessage(node, "Loading…");
        if (node.section != null) {
            controller.listSection(courseId, node.section, result -> finish(node, result));
        } else {
            controller.listModuleItems(courseId, node.row.moduleId, result -> finish(node, result));
        }
    }

    private void finish(Node node, Directory result) {
        if (node.getRoot() != tree.getRoot()) { return; }
        if (result.error != null) {
            replaceWithMessage(node, result.error + " Collapse and reopen to retry.");
            node.loading = false;
            return;
        }
        node.loading = false;
        node.loaded = true;
        node.removeAllChildren();
        for (Row row : result.rows) {
            Node child = new Node(row.title, null, row);
            if (child.expandable()) { pending(child); }
            node.add(child);
        }
        for (String warning : result.warnings) { node.add(new Node(warning, null, null)); }
        if (node.getChildCount() == 0) { node.add(new Node("No items available.", null, null)); }
        refresh(node);
    }

    private void replaceWithMessage(Node node, String message) {
        node.removeAllChildren();
        node.add(new Node(message, null, null));
        refresh(node);
    }

    private void refresh(Node node) {
        TreePath path = new TreePath(node.getPath());
        boolean expanded = isExpanded(path);
        tree.nodeStructureChanged(node);
        if (expanded) { expandPath(path); }
    }

    private static void pending(Node node) { node.add(new Node("Expand to load", null, null)); }
}
