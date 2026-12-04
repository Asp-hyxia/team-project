package view;

import entity.Announcement;
import interface_adapter.announcements.AnnouncementsController;
import interface_adapter.find_resources.ResourcesViewModel;
import interface_adapter.summarize_announcements.SummarizeAnnouncementsController;
import interface_adapter.summarize_announcements.SummarizeAnnouncementsViewModel;
import java.util.concurrent.Executor;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.stream.Collectors;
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
import javax.swing.BoxLayout;
import org.jsoup.Jsoup;
import use_case.summarize_announcements.AnnouncementGateway;
import use_case.manage_task.TaskHandoffInputBoundary;
import use_case.manage_task.ManageTaskOutputBoundary;
import use_case.manage_task.TaskImportRequest;
import use_case.manage_task.TaskImportResult;
import use_case.academic_analysis.AcademicDueDate;

/** Course selector and announcement list for UC5. */
public final class AnnouncementsView extends JPanel {
    private static final ZoneId ZONE = ZoneId.of("America/Toronto");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final ResourcesViewModel courses;
    private final AnnouncementsController controller;
    private final SummarizeAnnouncementsController summarizeController;
    private final SummarizeAnnouncementsViewModel summarizeModel;
    private final TaskHandoffInputBoundary taskHandoff;
    private final Executor worker;
    private final JComboBox<ResourcesViewModel.CourseOption> coursePicker = new JComboBox<>();
    private final JLabel status = new JLabel("Select a course to view announcements.");
    private final JTextArea details = new JTextArea();
    private final JTextArea analysisOutput = new JTextArea();
    private final JPanel potentialTodos = new JPanel();
    private final JButton addSelectedTodos = new JButton("Add selected to To-Do");
    private final DefaultTableModel rows = new DefaultTableModel(
            new String[]{"Posted", "Announcement", "Potential To-Do"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable table = new JTable(rows);
    private List<Announcement> announcements = List.of();
    private final Map<String, String> taskMarkers = new LinkedHashMap<>();
    private final Map<String, ImportCandidate> importCandidates = new LinkedHashMap<>();
    private boolean updatingCourses;

    public AnnouncementsView(AnnouncementGateway gateway, Executor worker, ResourcesViewModel courses,
            SummarizeAnnouncementsController summarizeController,
            SummarizeAnnouncementsViewModel summarizeModel,
            TaskHandoffInputBoundary taskHandoff) {
        super(new BorderLayout(8, 8));
        this.courses = courses;
        this.summarizeController = summarizeController;
        this.summarizeModel = summarizeModel;
        this.taskHandoff = taskHandoff;
        this.worker = worker;
        this.controller = new AnnouncementsController(gateway, worker, SwingUtilities::invokeLater, this::render);
        JButton refresh = new JButton("Load announcements");
        JButton summarizeAll = new JButton("Summarize all");
        JButton summarizeSelected = new JButton("Summarize selected");
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEADING));
        controls.add(new JLabel("Course:"));
        controls.add(coursePicker);
        controls.add(refresh);
        controls.add(summarizeAll);
        controls.add(summarizeSelected);
        add(controls, BorderLayout.NORTH);

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS);

        int postedWidth =
                table.getFontMetrics(table.getFont()).stringWidth("0000-00-00 00:00") + 16;

        var columns = table.getColumnModel();
        columns.getColumn(0).setMinWidth(postedWidth);
        columns.getColumn(0).setMaxWidth(postedWidth);
        columns.getColumn(0).setPreferredWidth(postedWidth);

        columns.getColumn(1).setPreferredWidth(280); // Announcement
        columns.getColumn(2).setPreferredWidth(500); // Potential To-Do
        details.setEditable(false);
        details.setLineWrap(true);
        details.setWrapStyleWord(true);
        analysisOutput.setEditable(false);
        analysisOutput.setLineWrap(true);
        analysisOutput.setWrapStyleWord(true);
        javax.swing.JTabbedPane detailTabs = new javax.swing.JTabbedPane();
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
        summarizeAll.addActionListener(event -> {
            if (announcements.isEmpty()) {
                status.setText("Load a course with announcements first.");
                return;
            }
            analysisOutput.setText("");
            clearPotentialTodos();
            detailTabs.setSelectedIndex(1);
            status.setText("Summarizing " + announcements.size() + " announcement(s)…");
            summarizeController.summarizeAll(announcements);
        });
        summarizeSelected.addActionListener(event -> {
            int selected = table.getSelectedRow();
            if (selected < 0) {
                status.setText("Select an announcement to summarize.");
                return;
            }
            int modelRow = table.convertRowIndexToModel(selected);
            analysisOutput.setText("");
            clearPotentialTodos();
            detailTabs.setSelectedIndex(1);
            status.setText("Summarizing selected announcement…");
            summarizeController.summarize(announcements.get(modelRow));
        });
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

    private void render(AnnouncementsController.State state) {
        announcements = state.announcements;
        status.setText(state.message);
        rows.setRowCount(0);
        details.setText("");
        for (Announcement announcement : announcements) {
            String url = announcement.getSourceUrl().toString();
            rows.addRow(new Object[]{DATE.format(announcement.getTime().atZone(ZONE)), announcement.getTitle(),
                    taskMarkers.getOrDefault(url, "Not analyzed")});
        }
        if (!announcements.isEmpty()) { table.setRowSelectionInterval(0, 0); }
    }

    private void showSelectedAnnouncement() {
        int selected = table.getSelectedRow();
        if (selected < 0 || selected >= announcements.size()) { details.setText(""); return; }
        Announcement announcement = announcements.get(selected);
        details.setText(announcement.getTitle() + "\n\n"
                + Jsoup.parseBodyFragment(announcement.getContent()).text()
                + "\n\nCanvas source: " + announcement.getSourceUrl());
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
                if (announcements.get(row).getSourceUrl().toString().equals(url)) {
                    rows.setValueAt(marker, row, 2);
                    break;
                }
            }
        }
        StringBuilder text = new StringBuilder();
        if (!state.rows.isEmpty()) { text.append(state.rows.get(0).title).append("\n"); }
        if (!state.message.isBlank()) { text.append(state.message).append("\n"); }
        if (!state.summary.isBlank()) { text.append("\nSummary\n").append(state.summary).append("\n"); }
        appendDeadlineCandidates(text, state.deadlineCandidates);
        if (!state.retrievalNote.isBlank()) { text.append("\n").append(state.retrievalNote); }
        if (text.length() > 0) {
            if (analysisOutput.getText().isBlank()) { analysisOutput.setText(text.toString()); }
            else { analysisOutput.append("\n\n--------------------\n\n" + text); }
            analysisOutput.setCaretPosition(0);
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
        String sourceUrl = state.rows.get(0).url;
        Announcement source = announcements.stream()
                .filter(announcement -> announcement.getSourceUrl().toString().equals(sourceUrl))
                .findFirst().orElse(null);
        if (source == null) { return; }

        for (SummarizeAnnouncementsViewModel.DeadlineCandidate candidate : state.deadlineCandidates) {
            if (candidate.dueDate == null) { continue; }
            String key = importKey(source, candidate);
            if (importCandidates.containsKey(key)) { continue; }
            String label = candidate.title + " — " + candidate.due;
            JCheckBox checkBox = new JCheckBox(label);
            checkBox.setToolTipText("Evidence: " + candidate.evidence);
            ImportCandidate importCandidate = new ImportCandidate(source, candidate, checkBox);
            importCandidates.put(key, importCandidate);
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
        List<ImportCandidate> selected = importCandidates.values().stream()
                .filter(candidate -> candidate.checkBox.isSelected() && candidate.checkBox.isEnabled())
                .collect(Collectors.toList());
        if (selected.isEmpty()) {
            status.setText("Select one or more dated suggestions first.");
            return;
        }
        addSelectedTodos.setEnabled(false);
        status.setText("Adding selected tasks to To-Do…");
        try {
            worker.execute(() -> {
                int added = 0;
                int existing = 0;
                int failed = 0;
                for (ImportCandidate candidate : selected) {
                    TaskImportResult result;
                    try {
                        result = taskHandoff.importTask(toImportRequest(candidate));
                    } catch (RuntimeException exception) {
                        result = TaskImportResult.failed(ManageTaskOutputBoundary.Failure.STORAGE_ERROR);
                    }
                    TaskImportResult outcome = result;
                    if (outcome.getStatus() == TaskImportResult.Status.CREATED) { added++; }
                    else if (outcome.getStatus() == TaskImportResult.Status.ALREADY_EXISTS) { existing++; }
                    else { failed++; }
                    SwingUtilities.invokeLater(() -> markImportOutcome(candidate, outcome));
                }
                int addedCount = added;
                int existingCount = existing;
                int failedCount = failed;
                SwingUtilities.invokeLater(() -> {
                    addSelectedTodos.setEnabled(true);
                    status.setText("Added " + addedCount + ", already in To-Do " + existingCount
                            + ", failed " + failedCount + ".");
                });
            });
        } catch (RuntimeException exception) {
            addSelectedTodos.setEnabled(true);
            status.setText("Could not start To-Do import. Try again.");
        }
    }

    private static TaskImportRequest toImportRequest(ImportCandidate candidate) {
        AcademicDueDate due = candidate.deadlineCandidate.dueDate;
        LocalDate dueDate = due.dateTime == null ? due.date : null;
        Instant dueAt = due.dateTime == null ? null : due.dateTime.toInstant();
        return new TaskImportRequest(candidate.deadlineCandidate.title, dueDate, dueAt,
                candidate.announcement.getSourceUrl(), importKey(candidate.announcement, candidate.deadlineCandidate), null);
    }

    private static String importKey(Announcement announcement,
            SummarizeAnnouncementsViewModel.DeadlineCandidate candidate) {
        return "uc5:" + announcement.getCourseId() + ":" + announcement.getId() + ":"
                + candidate.title.strip().toLowerCase(Locale.ROOT) + ":" + candidate.dueDate;
    }

    private void markImportOutcome(ImportCandidate candidate, TaskImportResult result) {
        if (result.getStatus() == TaskImportResult.Status.CREATED) {
            candidate.checkBox.setText("Added: " + candidate.checkBox.getText());
            candidate.checkBox.setEnabled(false);
        } else if (result.getStatus() == TaskImportResult.Status.ALREADY_EXISTS) {
            candidate.checkBox.setText("Already in To-Do: " + candidate.checkBox.getText());
            candidate.checkBox.setEnabled(false);
        }
    }

    private static final class ImportCandidate {
        private final Announcement announcement;
        private final SummarizeAnnouncementsViewModel.DeadlineCandidate deadlineCandidate;
        private final JCheckBox checkBox;

        private ImportCandidate(Announcement announcement,
                SummarizeAnnouncementsViewModel.DeadlineCandidate deadlineCandidate, JCheckBox checkBox) {
            this.announcement = announcement;
            this.deadlineCandidate = deadlineCandidate;
            this.checkBox = checkBox;
        }
    }
}
