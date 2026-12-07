package view;

import interface_adapter.announcements.AnnouncementsController;
import interface_adapter.announcements.AnnouncementsViewModel;
import interface_adapter.find_resources.ResourcesViewModel;
import interface_adapter.summarize_announcements.AnnouncementTaskImportController;
import interface_adapter.summarize_announcements.ImportTasksViewModel;
import interface_adapter.summarize_announcements.SummarizeAnnouncementsController;
import interface_adapter.summarize_announcements.SummarizeAnnouncementsViewModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;

/** Course selector and announcement list for UC5. */
public final class AnnouncementsView extends JPanel {
    private static final int MAX_BATCH_SIZE = 10;
    private static final int SUMMARY_SELECTION = 3;
    private final ResourcesViewModel courses;
    private final AnnouncementsController controller;
    private final AnnouncementsViewModel announcementsModel;
    private final ImportTasksViewModel importModel;
    private final SummarizeAnnouncementsController summarizeController;
    private final SummarizeAnnouncementsViewModel summarizeModel;
    private final AnnouncementTaskImportController taskImportController;
    private final JComboBox<ResourcesViewModel.CourseOption> coursePicker = new JComboBox<>();
    private final JLabel status = new JLabel("Select a course to view announcements.");
    private final JTextArea details = new JTextArea();
    private final JTextArea analysisOutput = new JTextArea();
    private final JPanel potentialTodos = new JPanel();
    private final JButton addSelectedTodos = new JButton("Add selected to To-Do");
    private final JButton refresh = new JButton("Load announcements");
    private final JButton selectFirst = new JButton("Select first 10");
    private final JButton summarizeSelected = new JButton();
    private boolean summarizing;
    private List<AnnouncementsViewModel.Row> batch = List.of();
    private int completed;
    private int succeeded;
    private final DefaultTableModel rows = new DefaultTableModel(
            new String[]{"Posted", "Announcement", "Potential To-Do", "Select"}, 0) {
        @Override public Class<?> getColumnClass(int column) {
            return column == SUMMARY_SELECTION ? Boolean.class : String.class;
        }

        @Override public boolean isCellEditable(int row, int column) {
            return column == SUMMARY_SELECTION && !summarizing;
        }

        @Override public void setValueAt(Object value, int row, int column) {
            if (column == SUMMARY_SELECTION && (summarizing || (Boolean.TRUE.equals(value)
                    && !Boolean.TRUE.equals(getValueAt(row, column)) && selectedCount() >= MAX_BATCH_SIZE))) {
                fireTableCellUpdated(row, column);
                return;
            }
            super.setValueAt(value, row, column);
        }
    };
    private final JTable table = new JTable(rows);
    private List<AnnouncementsViewModel.Row> announcements = List.of();
    private final Map<String, String> taskMarkers = new LinkedHashMap<>();
    private final Map<String, PendingImport> importCandidates = new LinkedHashMap<>();
    private boolean updatingCourses;

    public AnnouncementsView(AnnouncementsController controller, AnnouncementsViewModel announcementsModel,
            ImportTasksViewModel importModel, ResourcesViewModel courses,
            SummarizeAnnouncementsController summarizeController,
            SummarizeAnnouncementsViewModel summarizeModel,
            AnnouncementTaskImportController taskImportController) {
        super(new BorderLayout(8, 8));
        this.controller = controller;
        this.announcementsModel = announcementsModel;
        this.importModel = importModel;
        this.courses = courses;
        this.summarizeController = summarizeController;
        this.summarizeModel = summarizeModel;
        this.taskImportController = taskImportController;
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEADING));
        controls.add(new JLabel("Course:"));
        controls.add(coursePicker);
        controls.add(refresh);
        controls.add(selectFirst);
        controls.add(summarizeSelected);
        add(controls, BorderLayout.NORTH);

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS);
        table.moveColumn(SUMMARY_SELECTION, 0);
        var selectionColumn = table.getColumnModel().getColumn(0);
        selectionColumn.setMaxWidth(64);
        selectionColumn.setPreferredWidth(54);
        rows.addTableModelListener(event -> {
            if (event.getColumn() == SUMMARY_SELECTION) { updateBatchControls(); }
        });

        int postedWidth =
                table.getFontMetrics(table.getFont()).stringWidth("0000-00-00 00:00") + 16;

        var columns = table.getColumnModel();
        columns.getColumn(1).setMinWidth(postedWidth);
        columns.getColumn(1).setMaxWidth(postedWidth);
        columns.getColumn(1).setPreferredWidth(postedWidth);

        columns.getColumn(2).setPreferredWidth(280); // Announcement
        columns.getColumn(3).setPreferredWidth(500); // Potential To-Do
        details.setEditable(false);
        details.setLineWrap(true);
        details.setWrapStyleWord(true);
        analysisOutput.setEditable(false);
        analysisOutput.setLineWrap(true);
        analysisOutput.setWrapStyleWord(true);
        JTabbedPane detailTabs = new JTabbedPane();
        detailTabs.addTab("Announcement", new JScrollPane(details));
        detailTabs.addTab("Summary and suggestions", new JScrollPane(analysisOutput));
        potentialTodos.setLayout(new BoxLayout(potentialTodos, BoxLayout.Y_AXIS));
        JPanel potentialTodoTab = new JPanel(new BorderLayout(6, 6));
        potentialTodoTab.add(new JScrollPane(potentialTodos), BorderLayout.CENTER);
        potentialTodoTab.add(addSelectedTodos, BorderLayout.SOUTH);
        detailTabs.addTab("Potential To-Do", potentialTodoTab);
        JSplitPane content = new JSplitPane(JSplitPane.VERTICAL_SPLIT,
                new JScrollPane(table), detailTabs);
        content.setResizeWeight(0.55);
        add(content, BorderLayout.CENTER);
        add(status, BorderLayout.SOUTH);

        refresh.addActionListener(event -> loadSelectedCourse());
        selectFirst.addActionListener(event -> selectFirstBatch());
        summarizeSelected.addActionListener(event -> summarizeSelection(detailTabs));
        updateBatchControls();
        addSelectedTodos.addActionListener(event -> addSelectedToDoItems());
        coursePicker.addActionListener(event -> {
            if (!updatingCourses) { loadSelectedCourse(); }
        });
        table.getSelectionModel().addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) { showSelectedAnnouncement(); }
        });
        courses.addListener(event -> SwingUtilities.invokeLater(this::refreshCourses));
        summarizeModel.addListener(event -> SwingUtilities.invokeLater(
                () -> renderAnalysis((SummarizeAnnouncementsViewModel.State) event.getNewValue())));
        announcementsModel.addListener(event -> SwingUtilities.invokeLater(
                () -> render((AnnouncementsViewModel.State) event.getNewValue())));
        importModel.addListener(event -> SwingUtilities.invokeLater(
                () -> renderImport((ImportTasksViewModel.State) event.getNewValue())));
        refreshCourses();
    }

    private void refreshCourses() {
        long selectedId = coursePicker.getSelectedItem() instanceof ResourcesViewModel.CourseOption
                ? ((ResourcesViewModel.CourseOption) coursePicker.getSelectedItem()).id : -1;
        updatingCourses = true;
        coursePicker.removeAllItems();
        for (ResourcesViewModel.CourseOption course : courses.getState().courses) {
            coursePicker.addItem(course);
            if (course.id == selectedId) { coursePicker.setSelectedItem(course); }
        }
        updatingCourses = false;
        if (coursePicker.getItemCount() == 0) {
            status.setText("No available courses. Check Canvas access and starred courses.");
        }
    }

    private void loadSelectedCourse() {
        Object selected = coursePicker.getSelectedItem();
        if (selected instanceof ResourcesViewModel.CourseOption) {
            controller.load(((ResourcesViewModel.CourseOption) selected).id);
        }
    }

    private int selectedCount() {
        int selected = 0;
        for (int row = 0; row < rows.getRowCount(); row++) {
            if (Boolean.TRUE.equals(rows.getValueAt(row, SUMMARY_SELECTION))) { selected++; }
        }
        return selected;
    }

    private void updateBatchControls() {
        int selected = selectedCount();
        summarizeSelected.setText("Summarize selected (" + selected + "/" + MAX_BATCH_SIZE + ")");
        summarizeSelected.setEnabled(!summarizing && selected > 0);
        selectFirst.setEnabled(!summarizing && rows.getRowCount() > 0);
        selectFirst.setText(selected > 0 ? "Clear selection" : "Select first " + MAX_BATCH_SIZE);
    }

    private void selectFirstBatch() {
        if (selectedCount() > 0) {
            for (int row = 0; row < rows.getRowCount(); row++) {
                if (Boolean.TRUE.equals(rows.getValueAt(row, SUMMARY_SELECTION))) {
                    rows.setValueAt(false, row, SUMMARY_SELECTION);
                }
            }
            return;
        }
        for (int row = 0; row < Math.min(rows.getRowCount(), MAX_BATCH_SIZE); row++) {
            rows.setValueAt(true, table.convertRowIndexToModel(row), SUMMARY_SELECTION);
        }
    }

    private void summarizeSelection(JTabbedPane detailTabs) {
        if (table.isEditing()) { table.getCellEditor().stopCellEditing(); }
        List<AnnouncementsViewModel.Row> checked = new ArrayList<>();
        for (int row = 0; row < announcements.size(); row++) {
            if (Boolean.TRUE.equals(rows.getValueAt(row, SUMMARY_SELECTION))) { checked.add(announcements.get(row)); }
        }
        if (summarizing || checked.isEmpty() || checked.size() > MAX_BATCH_SIZE) { return; }
        batch = List.copyOf(checked);
        completed = 0;
        succeeded = 0;
        summarizing = true;
        refresh.setEnabled(false);
        coursePicker.setEnabled(false);
        updateBatchControls();
        analysisOutput.setText("");
        clearPotentialTodos();
        detailTabs.setSelectedIndex(1);
        status.setText("Summarizing 0 / " + batch.size() + " announcements…");
        summarizeController.summarizeAll(batch.stream().map(row -> row.url).collect(Collectors.toList()),
                () -> SwingUtilities.invokeLater(this::finishBatch));
    }

    private void finishBatch() {
        status.setText("Summarized " + succeeded + " / " + batch.size() + " announcements.");
        summarizing = false;
        batch = List.of();
        refresh.setEnabled(true);
        coursePicker.setEnabled(true);
        updateBatchControls();
    }

    private void render(AnnouncementsViewModel.State state) {
        announcements = state.rows;
        status.setText(state.message);
        rows.setRowCount(0);
        details.setText("");
        for (AnnouncementsViewModel.Row row : state.rows) {
            rows.addRow(new Object[]{row.posted, row.title,
                    taskMarkers.getOrDefault(row.url, "Not analyzed"), false});
        }
        if (!announcements.isEmpty()) { table.setRowSelectionInterval(0, 0); }
        updateBatchControls();
    }

    private void showSelectedAnnouncement() {
        int selected = table.getSelectedRow();
        if (selected < 0 || selected >= announcements.size()) { details.setText(""); return; }
        AnnouncementsViewModel.Row row = announcements.get(table.convertRowIndexToModel(selected));
        details.setText(row.title + "\n\n" + row.plainText + "\n\nCanvas source: " + row.url);
        details.setCaretPosition(0);
    }

    private void renderAnalysis(SummarizeAnnouncementsViewModel.State state) {
        addDeadlineCandidates(state);
        if (!state.rows.isEmpty()) {
            String url = state.rows.get(0).url;
            String marker = state.deadlineCandidates.isEmpty() ? "No potential To-Do found"
                    : "Yes: " + state.deadlineCandidates.stream().map(candidate -> candidate.due.isBlank()
                                                                    ? candidate.title
                                                                    : candidate.title + " — " + candidate.due)
                            .collect(Collectors.joining("; "));
            taskMarkers.put(url, marker);
            for (int row = 0; row < announcements.size(); row++) {
                if (announcements.get(row).url.equals(url)) {
                    rows.setValueAt(marker, row, 2);
                    break;
                }
            }
        }
        StringBuilder text = new StringBuilder();
        if (summarizing && completed < batch.size()) {
            text.append(batch.get(completed).title).append("\n");
            completed++;
            if (!state.rows.isEmpty()) { succeeded++; }
            status.setText("Summarizing " + completed + " / " + batch.size() + " announcements…");
        } else if (!state.rows.isEmpty()) {
            text.append(state.rows.get(0).title).append("\n");
        }
        if (!state.message.isBlank()) { text.append(state.message).append("\n"); }
        if (!state.summary.isBlank()) { text.append("\nSummary\n").append(state.summary).append("\n"); }
        appendDeadlineCandidates(text, state.deadlineCandidates);
        if (!state.retrievalNote.isBlank()) { text.append("\n").append(state.retrievalNote); }
        if (text.length() > 0) {
            if (analysisOutput.getText().isBlank()) {
                analysisOutput.setText(text.toString());
                analysisOutput.setCaretPosition(0);
            } else {
                analysisOutput.append("\n\n--------------------\n\n" + text);
            }
        }
    }

    private static void appendDeadlineCandidates(StringBuilder text,
            List<SummarizeAnnouncementsViewModel.DeadlineCandidate> candidates) {
        text.append("\nPotential To-Do\n");
        if (candidates.isEmpty()) { text.append("(none)\n"); return; }
        for (SummarizeAnnouncementsViewModel.DeadlineCandidate candidate : candidates) {
            text.append("• ").append(candidate.title);
            if (!candidate.due.isBlank()) { text.append(" — ").append(candidate.due); }
            text.append("\nEvidence: ").append(candidate.evidence).append("\n");
        }
    }

    private void addDeadlineCandidates(SummarizeAnnouncementsViewModel.State state) {
        if (state.rows.isEmpty() || state.deadlineCandidates.isEmpty()) { return; }
        for (SummarizeAnnouncementsViewModel.DeadlineCandidate candidate : state.deadlineCandidates) {
            if (candidate.dueDate == null && candidate.dueAt == null) { continue; }
            String key = candidate.sourceUrl + "|" + candidate.title + "|" + candidate.due;
            if (importCandidates.containsKey(key)) { continue; }
            String label = candidate.title + " — " + candidate.due;
            JCheckBox checkBox = new JCheckBox(label);
            checkBox.setToolTipText("Evidence: " + candidate.evidence);
            importCandidates.put(key, new PendingImport(candidate, checkBox));
            potentialTodos.add(checkBox);
        }
        potentialTodos.revalidate();
        potentialTodos.repaint();
    }

    private void clearPotentialTodos() {
        importCandidates.clear();
        potentialTodos.removeAll();
        potentialTodos.revalidate();
        potentialTodos.repaint();
    }

    private void addSelectedToDoItems() {
        List<SummarizeAnnouncementsViewModel.DeadlineCandidate> selected = importCandidates.values().stream()
                .filter(pending -> pending.checkBox.isSelected() && pending.checkBox.isEnabled())
                .map(pending -> pending.candidate)
                .collect(Collectors.toList());
        if (selected.isEmpty()) {
            status.setText("Select one or more dated suggestions first.");
            return;
        }
        addSelectedTodos.setEnabled(false);
        status.setText("Adding selected tasks to To-Do…");
        taskImportController.importSelected(selected);
    }

    private void renderImport(ImportTasksViewModel.State state) {
        if (!state.message.isBlank()) { status.setText(state.message); }
        for (ImportTasksViewModel.Outcome outcome : state.outcomes) {
            PendingImport pending = findImport(outcome);
            if (pending == null || !pending.checkBox.isEnabled()) { continue; }
            if (outcome.status == ImportTasksViewModel.Status.CREATED) {
                pending.checkBox.setText("Added: " + pending.checkBox.getText());
                pending.checkBox.setEnabled(false);
            } else if (outcome.status == ImportTasksViewModel.Status.ALREADY_EXISTS) {
                pending.checkBox.setText("Already in To-Do: " + pending.checkBox.getText());
                pending.checkBox.setEnabled(false);
            }
        }
        addSelectedTodos.setEnabled(true);
    }

    private PendingImport findImport(ImportTasksViewModel.Outcome outcome) {
        return importCandidates.values().stream()
                .filter(pending -> pending.candidate.sourceUrl.equals(outcome.announcementUrl)
                        && pending.candidate.title.equals(outcome.title)
                        && pending.candidate.due.equals(outcome.due))
                .findFirst().orElse(null);
    }

    private static final class PendingImport {
        private final SummarizeAnnouncementsViewModel.DeadlineCandidate candidate;
        private final JCheckBox checkBox;

        private PendingImport(SummarizeAnnouncementsViewModel.DeadlineCandidate candidate, JCheckBox checkBox) {
            this.candidate = candidate;
            this.checkBox = checkBox;
        }
    }
}
