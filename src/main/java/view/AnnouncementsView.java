package view;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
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
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;

import interface_adapter.announcements.AnnouncementsController;
import interface_adapter.announcements.AnnouncementsViewModel;
import interface_adapter.find_resources.ResourcesViewModel;
import interface_adapter.summarize_announcements.AnnouncementTaskImportController;
import interface_adapter.summarize_announcements.ImportTasksViewModel;
import interface_adapter.summarize_announcements.SummarizeAnnouncementsController;
import interface_adapter.summarize_announcements.SummarizeAnnouncementsViewModel;

/** Course selector and announcement list for UC5. */
public final class AnnouncementsView extends JPanel {
    private static final int COMPONENT_GAP = 8;
    private static final int POSTED_WIDTH_PADDING = 16;
    private static final int ANNOUNCEMENT_COLUMN_WIDTH = 280;
    private static final int POTENTIAL_TODO_COLUMN_WIDTH = 500;
    private static final double TABLE_RESIZE_WEIGHT = 0.55;
    private static final String LINE_BREAK = "\n";
    private static final String DUE_DATE_SEPARATOR = " \u2014 ";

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
    private final JButton summarizeAll = new JButton("Summarize all");
    private final JButton summarizeSelected = new JButton("Summarize selected");
    private final javax.swing.JTabbedPane detailTabs = new javax.swing.JTabbedPane();
    private final DefaultTableModel rows = new DefaultTableModel(
            new String[]{"Posted", "Announcement", "Potential To-Do"}, 0) {
        @Override public boolean isCellEditable(int row, int column) {
            return false;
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
        super(new BorderLayout(COMPONENT_GAP, COMPONENT_GAP));
        this.controller = controller;
        this.announcementsModel = announcementsModel;
        this.importModel = importModel;
        this.courses = courses;
        this.summarizeController = summarizeController;
        this.summarizeModel = summarizeModel;
        this.taskImportController = taskImportController;
        buildLayout();
        registerActions();
        registerModelListeners();
        refreshCourses();
    }

    private void buildLayout() {
        final JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEADING));
        controls.add(new JLabel("Course:"));
        controls.add(coursePicker);
        controls.add(refresh);
        controls.add(summarizeAll);
        controls.add(summarizeSelected);
        add(controls, BorderLayout.NORTH);

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS);

        final int postedWidth =
                table.getFontMetrics(table.getFont()).stringWidth("0000-00-00 00:00") + POSTED_WIDTH_PADDING;

        final var columns = table.getColumnModel();
        columns.getColumn(0).setMinWidth(postedWidth);
        columns.getColumn(0).setMaxWidth(postedWidth);
        columns.getColumn(0).setPreferredWidth(postedWidth);

        // Announcement
        columns.getColumn(1).setPreferredWidth(ANNOUNCEMENT_COLUMN_WIDTH);
        // Potential To-Do
        columns.getColumn(2).setPreferredWidth(POTENTIAL_TODO_COLUMN_WIDTH);
        details.setEditable(false);
        details.setLineWrap(true);
        details.setWrapStyleWord(true);
        analysisOutput.setEditable(false);
        analysisOutput.setLineWrap(true);
        analysisOutput.setWrapStyleWord(true);
        detailTabs.addTab("Announcement", new JScrollPane(details));
        detailTabs.addTab("Summary and suggestions", new JScrollPane(analysisOutput));
        potentialTodos.setLayout(new BoxLayout(potentialTodos, BoxLayout.Y_AXIS));
        final JPanel potentialTodoTab = new JPanel(new BorderLayout(6, 6));
        potentialTodoTab.add(new JScrollPane(potentialTodos), BorderLayout.CENTER);
        potentialTodoTab.add(addSelectedTodos, BorderLayout.SOUTH);
        detailTabs.addTab("Potential To-Do", potentialTodoTab);
        final JSplitPane content = new JSplitPane(JSplitPane.VERTICAL_SPLIT,
                new JScrollPane(table), detailTabs);
        content.setResizeWeight(TABLE_RESIZE_WEIGHT);
        add(content, BorderLayout.CENTER);
        add(status, BorderLayout.SOUTH);
    }

    private void registerActions() {
        refresh.addActionListener(event -> loadSelectedCourse());
        summarizeAll.addActionListener(event -> summarizeAllAnnouncements());
        summarizeSelected.addActionListener(event -> summarizeSelectedAnnouncement());
        addSelectedTodos.addActionListener(event -> addSelectedToDoItems());
        coursePicker.addActionListener(event -> loadSelectedCourseIfReady());
        table.getSelectionModel().addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                showSelectedAnnouncement();
            }
        });
    }

    private void registerModelListeners() {
        courses.addListener(event -> SwingUtilities.invokeLater(this::refreshCourses));
        summarizeModel.addListener(event -> {
            SwingUtilities.invokeLater(
                    () -> renderAnalysis((SummarizeAnnouncementsViewModel.State) event.getNewValue()));
        });
        announcementsModel.addListener(event -> {
            SwingUtilities.invokeLater(() -> render((AnnouncementsViewModel.State) event.getNewValue()));
        });
        importModel.addListener(event -> {
            SwingUtilities.invokeLater(() -> renderImport((ImportTasksViewModel.State) event.getNewValue()));
        });
    }

    private void summarizeAllAnnouncements() {
        if (announcements.isEmpty()) {
            status.setText("Load a course with announcements first.");
        }
        else {
            analysisOutput.setText("");
            clearPotentialTodos();
            detailTabs.setSelectedIndex(1);
            status.setText("Summarizing " + announcements.size() + " announcement(s)\u2026");
            summarizeController.summarizeAll(announcementUrls());
        }
    }

    private void summarizeSelectedAnnouncement() {
        final int selected = table.getSelectedRow();
        if (selected < 0) {
            status.setText("Select an announcement to summarize.");
        }
        else {
            final int modelRow = table.convertRowIndexToModel(selected);
            analysisOutput.setText("");
            clearPotentialTodos();
            detailTabs.setSelectedIndex(1);
            status.setText("Summarizing selected announcement\u2026");
            summarizeController.summarize(announcements.get(modelRow).url);
        }
    }

    private void loadSelectedCourseIfReady() {
        if (!updatingCourses) {
            loadSelectedCourse();
        }
    }

    private void refreshCourses() {
        final Object selectedCourse = coursePicker.getSelectedItem();
        final long selectedId;
        if (selectedCourse instanceof ResourcesViewModel.CourseOption) {
            selectedId = ((ResourcesViewModel.CourseOption) selectedCourse).id;
        }
        else {
            selectedId = -1;
        }
        updatingCourses = true;
        coursePicker.removeAllItems();
        for (ResourcesViewModel.CourseOption course : courses.getState().courses) {
            coursePicker.addItem(course);
            if (course.id == selectedId) {
                coursePicker.setSelectedItem(course);
            }
        }
        updatingCourses = false;
        if (coursePicker.getItemCount() == 0) {
            status.setText("No available courses. Check Canvas access and starred courses.");
        }
    }

    private void loadSelectedCourse() {
        final Object selected = coursePicker.getSelectedItem();
        if (selected instanceof ResourcesViewModel.CourseOption) {
            controller.load(((ResourcesViewModel.CourseOption) selected).id);
        }
    }

    private List<String> announcementUrls() {
        return announcements.stream().map(row -> row.url).collect(Collectors.toList());
    }

    private void render(AnnouncementsViewModel.State state) {
        announcements = state.rows;
        status.setText(state.message);
        rows.setRowCount(0);
        details.setText("");
        for (AnnouncementsViewModel.Row row : state.rows) {
            rows.addRow(new Object[]{row.posted, row.title,
                    taskMarkers.getOrDefault(row.url, "Not analyzed")});
        }
        if (!announcements.isEmpty()) {
            table.setRowSelectionInterval(0, 0);
        }
    }

    private void showSelectedAnnouncement() {
        final int selected = table.getSelectedRow();
        if (selected < 0 || selected >= announcements.size()) {
            details.setText("");
        }
        else {
            final AnnouncementsViewModel.Row row = announcements.get(selected);
            details.setText(row.title + "\n\n" + row.plainText + "\n\nCanvas source: " + row.url);
            details.setCaretPosition(0);
        }
    }

    private void renderAnalysis(SummarizeAnnouncementsViewModel.State state) {
        addDeadlineCandidates(state);
        updateTaskMarker(state);
        renderAnalysisText(state);
    }

    private void updateTaskMarker(SummarizeAnnouncementsViewModel.State state) {
        if (!state.rows.isEmpty()) {
            final String url = state.rows.get(0).url;
            final String marker;
            if (state.deadlineCandidates.isEmpty()) {
                marker = "No potential To-Do found";
            }
            else {
                marker = "Yes: " + state.deadlineCandidates.stream()
                        .map(this::formatDeadlineCandidate)
                        .collect(Collectors.joining("; "));
            }
            taskMarkers.put(url, marker);
            for (int row = 0; row < announcements.size(); row++) {
                if (announcements.get(row).url.equals(url)) {
                    rows.setValueAt(marker, row, 2);
                    break;
                }
            }
        }
    }

    private String formatDeadlineCandidate(SummarizeAnnouncementsViewModel.DeadlineCandidate candidate) {
        final String title;
        if (candidate.due.isBlank()) {
            title = candidate.title;
        }
        else {
            title = candidate.title + DUE_DATE_SEPARATOR + candidate.due;
        }
        return title;
    }

    private void renderAnalysisText(SummarizeAnnouncementsViewModel.State state) {
        final StringBuilder text = new StringBuilder();
        if (!state.rows.isEmpty()) {
            text.append(state.rows.get(0).title).append(LINE_BREAK);
        }
        if (!state.message.isBlank()) {
            text.append(state.message).append(LINE_BREAK);
        }
        if (!state.summary.isBlank()) {
            text.append(LINE_BREAK).append("Summary").append(LINE_BREAK)
                    .append(state.summary).append(LINE_BREAK);
        }
        appendDeadlineCandidates(text, state.deadlineCandidates);
        if (!state.retrievalNote.isBlank()) {
            text.append(LINE_BREAK).append(state.retrievalNote);
        }
        if (text.length() > 0) {
            if (analysisOutput.getText().isBlank()) {
                analysisOutput.setText(text.toString());
            }
            else {
                analysisOutput.append(LINE_BREAK + LINE_BREAK + "--------------------"
                        + LINE_BREAK + LINE_BREAK + text);
            }
            analysisOutput.setCaretPosition(0);
        }
    }

    private static void appendDeadlineCandidates(StringBuilder text,
            List<SummarizeAnnouncementsViewModel.DeadlineCandidate> candidates) {
        text.append(LINE_BREAK).append("Potential To-Do").append(LINE_BREAK);
        if (candidates.isEmpty()) {
            text.append("(none)").append(LINE_BREAK);
        }
        else {
            for (SummarizeAnnouncementsViewModel.DeadlineCandidate candidate : candidates) {
                appendDeadlineCandidate(text, candidate);
            }
        }
    }

    private static void appendDeadlineCandidate(StringBuilder text,
            SummarizeAnnouncementsViewModel.DeadlineCandidate candidate) {
        text.append("\u2022 ").append(candidate.title);
        if (!candidate.due.isBlank()) {
            text.append(DUE_DATE_SEPARATOR).append(candidate.due);
        }
        text.append(LINE_BREAK).append("Evidence: ").append(candidate.evidence).append(LINE_BREAK);
    }

    private void addDeadlineCandidates(SummarizeAnnouncementsViewModel.State state) {
        if (!state.rows.isEmpty() && !state.deadlineCandidates.isEmpty()) {
            for (SummarizeAnnouncementsViewModel.DeadlineCandidate candidate : state.deadlineCandidates) {
                addDeadlineCandidate(candidate);
            }
            potentialTodos.revalidate();
            potentialTodos.repaint();
        }
    }

    private void addDeadlineCandidate(SummarizeAnnouncementsViewModel.DeadlineCandidate candidate) {
        if (candidate.dueDate != null || candidate.dueAt != null) {
            final String key = candidate.sourceUrl + "|" + candidate.title + "|" + candidate.due;
            if (!importCandidates.containsKey(key)) {
            final String label = candidate.title + " — " + candidate.due;
            final JCheckBox checkBox = new JCheckBox(label);
            checkBox.setToolTipText("Evidence: " + candidate.evidence);
            importCandidates.put(key, new PendingImport(candidate, checkBox));
            potentialTodos.add(checkBox);
            }
        }
    }

    private void clearPotentialTodos() {
        importCandidates.clear();
        potentialTodos.removeAll();
        potentialTodos.revalidate();
        potentialTodos.repaint();
    }

    private void addSelectedToDoItems() {
        final List<SummarizeAnnouncementsViewModel.DeadlineCandidate> selected = importCandidates.values().stream()
                .filter(pending -> pending.checkBox.isSelected() && pending.checkBox.isEnabled())
                .map(pending -> pending.candidate)
                .collect(Collectors.toList());
        if (selected.isEmpty()) {
            status.setText("Select one or more dated suggestions first.");
        }
        else {
            addSelectedTodos.setEnabled(false);
            status.setText("Adding selected tasks to To-Do\u2026");
            taskImportController.importSelected(selected);
        }
    }

    private void renderImport(ImportTasksViewModel.State state) {
        if (!state.message.isBlank()) {
            status.setText(state.message);
        }
        for (ImportTasksViewModel.Outcome outcome : state.outcomes) {
            final PendingImport pending = findImport(outcome);
            if (pending == null || !pending.checkBox.isEnabled()) {
                continue;
            }
            if (outcome.status == ImportTasksViewModel.Status.CREATED) {
                pending.checkBox.setText("Added: " + pending.checkBox.getText());
                pending.checkBox.setEnabled(false);
            }
            else if (outcome.status == ImportTasksViewModel.Status.ALREADY_EXISTS) {
                pending.checkBox.setText("Already in To-Do: " + pending.checkBox.getText());
                pending.checkBox.setEnabled(false);
            }
        }
        addSelectedTodos.setEnabled(true);
    }

    private PendingImport findImport(ImportTasksViewModel.Outcome outcome) {
        return importCandidates.values().stream()
                .filter(pending -> {
                    return pending.candidate.sourceUrl.equals(outcome.announcementUrl)
                        && pending.candidate.title.equals(outcome.title)
                        && pending.candidate.due.equals(outcome.due);
                })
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
