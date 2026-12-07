package view;

import java.awt.BorderLayout;
import java.awt.Desktop;
import java.awt.FlowLayout;
import java.io.IOException;
import java.net.URI;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

import interface_adapter.manage_task.ManageTaskController;
import interface_adapter.manage_task.ManageTaskViewModel;

/** Swing presentation for UC1. Business logic stays in the controller. */
public final class ManageTaskView extends JPanel {
    private final ManageTaskController controller;
    private final ManageTaskViewModel model;
    private final JTextField titleField = new JTextField(23);
    private final JTextField dueField = new JTextField(10);
    private final JLabel status = new JLabel("Loading tasks...");
    private final JButton complete = new JButton("Complete");
    private final JButton reopen = new JButton("Reopen");
    private final JButton delete = new JButton("Delete");
    private final JButton openSource = new JButton("Open source");
    private final DefaultTableModel tableModel = new DefaultTableModel(
            new Object[]{"Done", "Course", "Task", "Due", "Source"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }

        @Override
        public Class<?> getColumnClass(int column) {
            return column == 0 ? Boolean.class : String.class;
        }
    };
    private final JTable table = new JTable(tableModel);
    private List<ManageTaskViewModel.Row> rows = List.of();

    public ManageTaskView(ManageTaskController controller,
                          ManageTaskViewModel model) {
        super(new BorderLayout(8, 8));
        this.controller = controller;
        this.model = model;
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        titleField.getAccessibleContext().setAccessibleName("Task title");
        dueField.getAccessibleContext().setAccessibleName("Due date YYYY-MM-DD");

        final JPanel input = new JPanel(new FlowLayout(FlowLayout.LEFT));
        input.add(new JLabel("Task:"));
        input.add(titleField);
        input.add(new JLabel("Due (YYYY-MM-DD):"));
        input.add(dueField);
        final JButton add = new JButton("Add task");
        input.add(add);
        final JButton refresh = new JButton("Refresh");
        input.add(refresh);
        add(input, BorderLayout.NORTH);

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoCreateRowSorter(true);
        table.setDefaultRenderer(String.class, new DefaultTableCellRenderer() {
            @Override
            public java.awt.Component getTableCellRendererComponent(JTable current,
                    Object value, boolean selected, boolean focused,
                    int row, int column) {
                final JLabel label = (JLabel) super.getTableCellRendererComponent(
                        current, value, selected, focused, row, column);
                // Keep task titles as plain text even when starting with <html>.
                label.putClientProperty("html", null);
                return label;
            }
        });
        add(new JScrollPane(table), BorderLayout.CENTER);

        final JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        actions.add(complete);
        actions.add(reopen);
        actions.add(delete);
        actions.add(openSource);
        final JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(actions, BorderLayout.NORTH);
        bottom.add(status, BorderLayout.SOUTH);
        add(bottom, BorderLayout.SOUTH);

        add.addActionListener(event -> controller.create(
                titleField.getText(), dueField.getText()));
        titleField.addActionListener(event -> add.doClick());
        refresh.addActionListener(event -> controller.refresh());
        complete.addActionListener(event -> {
            final ManageTaskViewModel.Row selected = selectedTask();
            if (selected != null) {
                controller.complete(selected.id);
            }
        });
        reopen.addActionListener(event -> {
            final ManageTaskViewModel.Row selected = selectedTask();
            if (selected != null) {
                controller.reopen(selected.id);
            }
        });
        delete.addActionListener(event -> {
            final ManageTaskViewModel.Row selected = selectedTask();
            if (selected != null) {
                controller.delete(selected.id);
            }
        });
        openSource.addActionListener(event -> openSelectedSource());
        table.getSelectionModel().addListSelectionListener(event -> updateButtons());
        model.addListener(event -> {
            if (SwingUtilities.isEventDispatchThread()) {
                render(model.getState());
            }
            else {
                SwingUtilities.invokeLater(() -> render(model.getState()));
            }
        });
        render(model.getState());
    }

    private ManageTaskViewModel.Row selectedTask() {
        final int selected = table.getSelectedRow();
        if (selected < 0) {
            return null;
        }
        final int index = table.convertRowIndexToModel(selected);
        return index >= 0 && index < rows.size() ? rows.get(index) : null;
    }

    private void updateButtons() {
        final ManageTaskViewModel.Row selected = selectedTask();
        complete.setEnabled(selected != null && !selected.completed);
        reopen.setEnabled(selected != null && selected.completed);
        delete.setEnabled(selected != null);
        openSource.setEnabled(selected != null && selected.sourceUrl != null);
    }

    private void render(ManageTaskViewModel.State state) {
        final ManageTaskViewModel.Row previouslySelected = selectedTask();
        final String previousId = previouslySelected == null ? null : previouslySelected.id;
        rows = state.tasks;
        tableModel.setRowCount(0);
        int selectedIndex = -1;
        for (int index = 0; index < rows.size(); index++) {
            final ManageTaskViewModel.Row task = rows.get(index);
            tableModel.addRow(new Object[]{task.completed, task.courseCode == null ? "" : task.courseCode,
                    task.title, task.due,
                    task.sourceUrl == null ? "Manual" : "Imported"});
            if (task.id.equals(previousId)) {
                selectedIndex = index;
            }
        }
        if (selectedIndex >= 0) {
            final int viewIndex = table.convertRowIndexToView(selectedIndex);
            if (viewIndex >= 0) {
                table.setRowSelectionInterval(viewIndex, viewIndex);
            }
        }
        status.setText(state.message);
        updateButtons();
    }

    private void openSelectedSource() {
        final ManageTaskViewModel.Row selected = selectedTask();
        if (selected == null || selected.sourceUrl == null) {
            return;
        }
        try {
            if (!Desktop.isDesktopSupported()
                    || !Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                throw new UnsupportedOperationException("Desktop browsing unavailable");
            }
            Desktop.getDesktop().browse(URI.create(selected.sourceUrl));
        }
        catch (IOException | RuntimeException exception) {
            status.setText("Could not open source in a browser.");
        }
    }
}
