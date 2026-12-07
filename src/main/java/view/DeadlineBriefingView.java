
package view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Desktop;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.io.IOException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

import interface_adapter.deadline_briefing.DeadlineBriefingController;
import interface_adapter.deadline_briefing.DeadlineBriefingState.Row;
import interface_adapter.deadline_briefing.DeadlineBriefingState;
import interface_adapter.deadline_briefing.DeadlineBriefingViewModel;
import interface_adapter.deadline_briefing.DeadlineTaskImportController;

public final class DeadlineBriefingView extends JPanel {

    private static final ZoneId ZONE =
            ZoneId.of("America/Toronto");

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final DeadlineBriefingController controller;
    private final DeadlineBriefingViewModel model;

    private final JTextField startDate = new JTextField(10);
    private final JTextField endDate = new JTextField(10);

    private final JButton search =
            new JButton("Refresh Calendar");

    private final JButton generateAi =
            new JButton("Generate with AI");

    private final JButton openSource =
            new JButton("Open Sources");

    private final JButton addToTodo =
            new JButton("Add to To Do");

    private final JButton currentMonth =
            new JButton("Current Month");

    private final JLabel status =
            new JLabel("Loading calendar...");

    private final JPanel calendar =
            new JPanel(new GridLayout(0, 7, 4, 4));

    private YearMonth displayedMonth = YearMonth.now(ZONE);

    private final JLabel monthLabel =
            new JLabel("", SwingConstants.CENTER);

    private final JButton previousMonth = new JButton("<");
    private final JButton nextMonth = new JButton(">");

    private LocalDate selectedStart;
    private LocalDate selectedEnd;

    private boolean busy;
    private boolean importing;
    private boolean pendingRefresh;

    private DeadlineTaskImportController importController;

    private List<Row> entries = List.of();

    private final DefaultTableModel tableModel =
            new DefaultTableModel(
                    new String[]{
                            "Course",
                            "Title",
                            "Due Date",
                            "Source",
                            "Status",
                            "Review",
                            "To Do"
                    }, 0
            ) {
                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }
            };

    private final JTable table = new JTable(tableModel);

    public DeadlineBriefingView(
            DeadlineBriefingController controller,
            DeadlineBriefingViewModel model) {

        super(new BorderLayout(8, 8));

        this.controller = controller;
        this.model = model;

        setBorder(BorderFactory.createEmptyBorder(
                12, 12, 12, 12
        ));

        // Heading
        final JPanel heading = new JPanel(new BorderLayout());

        final JLabel title = new JLabel("Upcoming Deadlines");
        title.setFont(title.getFont().deriveFont(20f));

        heading.add(title, BorderLayout.NORTH);

        // Date selection
        final JPanel controls = new JPanel(
                new FlowLayout(FlowLayout.LEFT)
        );

        startDate.setEditable(false);
        endDate.setEditable(false);

        controls.add(new JLabel("All Courses"));
        controls.add(new JLabel("Start Date:"));
        controls.add(startDate);
        controls.add(new JLabel("End Date:"));
        controls.add(endDate);
        controls.add(search);
        controls.add(generateAi);
        controls.add(currentMonth);

        heading.add(controls, BorderLayout.CENTER);
        add(heading, BorderLayout.NORTH);

        // Calendar
        final JPanel calendarPanel =
                new JPanel(new BorderLayout(4, 4));

        final JPanel navigation =
                new JPanel(new BorderLayout());

        navigation.add(previousMonth, BorderLayout.WEST);
        navigation.add(monthLabel, BorderLayout.CENTER);
        navigation.add(nextMonth, BorderLayout.EAST);

        calendarPanel.add(navigation, BorderLayout.NORTH);
        calendarPanel.add(calendar, BorderLayout.CENTER);

        // Calendar entry table
        table.setSelectionMode(
                ListSelectionModel.SINGLE_SELECTION
        );

        table.setDefaultRenderer(
                Object.class,
                new DefaultTableCellRenderer() {
                    @Override
                    public Component getTableCellRendererComponent(
                            JTable t, Object value,
                            boolean selected, boolean focused,
                            int row, int column) {

                        final JLabel label = (JLabel)
                                super.getTableCellRendererComponent(
                                        t, value, selected,
                                        focused, row, column
                                );

                        label.putClientProperty("html", null);
                        return label;
                    }
                }
        );

        final JScrollPane results = new JScrollPane(table);

        final JSplitPane splitPane = new JSplitPane(
                JSplitPane.VERTICAL_SPLIT,
                calendarPanel,
                results
        );

        splitPane.setResizeWeight(0.45);
        splitPane.setOneTouchExpandable(true);

        add(splitPane, BorderLayout.CENTER);

        // Footer
        final JPanel footer = new JPanel(new BorderLayout());

        final JPanel actions = new JPanel(
                new FlowLayout(FlowLayout.RIGHT)
        );

        actions.add(addToTodo);
        actions.add(openSource);

        footer.add(status, BorderLayout.CENTER);
        footer.add(actions, BorderLayout.EAST);

        add(footer, BorderLayout.SOUTH);

        // Month navigation
        previousMonth.addActionListener(event -> {
            displayedMonth = displayedMonth.minusMonths(1);
            selectDisplayedMonth();
            submit();
        });

        nextMonth.addActionListener(event -> {
            displayedMonth = displayedMonth.plusMonths(1);
            selectDisplayedMonth();
            submit();
        });

        currentMonth.addActionListener(event -> {
            displayedMonth = YearMonth.now(ZONE);
            selectDisplayedMonth();
            submit();
        });

        search.addActionListener(event -> submit());

        generateAi.addActionListener(event -> {
            final int choice = JOptionPane.showConfirmDialog(
                    this,
                    "Generate a calendar using DeepSeek?\n"
                            + "Course materials, announcements and dated "
                            + "To Do items may be sent to the AI service.\n"
                            + "AI-generated dates must be reviewed.",
                    "Generate with AI",
                    JOptionPane.OK_CANCEL_OPTION,
                    JOptionPane.INFORMATION_MESSAGE
            );

            if (choice == JOptionPane.OK_OPTION) {
                submit(true);
            }
        });

        openSource.addActionListener(
                event -> openSelectedSource()
        );

        addToTodo.addActionListener(
                event -> addSelectedToTodo()
        );

        table.getSelectionModel().addListSelectionListener(
                event -> updateControls()
        );

        // Listen for calendar results
        model.addListener(event ->
                SwingUtilities.invokeLater(() ->
                        renderResults(model.getState())
                )
        );

        // Default date range
        selectDisplayedMonth();
        renderCalendar();
        updateControls();

        // Load the current month
        SwingUtilities.invokeLater(this::submit);
    }

    private void selectDisplayedMonth() {

        selectedStart = displayedMonth.atDay(1);
        selectedEnd = displayedMonth.atEndOfMonth();

        updateDateFields();
    }

    private void updateDateFields() {

        startDate.setText(
                selectedStart == null
                        ? "" : selectedStart.toString()
        );

        endDate.setText(
                selectedEnd == null
                        ? "" : selectedEnd.toString()
        );
    }

    private void renderCalendar() {

        monthLabel.setText(displayedMonth.toString());

        calendar.removeAll();

        final String[] weekdays = {
                "Mon", "Tue", "Wed", "Thu",
                "Fri", "Sat", "Sun"
        };

        for (String weekday : weekdays) {
            calendar.add(
                    new JLabel(weekday, SwingConstants.CENTER)
            );
        }

        final LocalDate firstDay = displayedMonth.atDay(1);

        final int offset = firstDay.getDayOfWeek().getValue() - 1;

        for (int i = 0; i < offset; i++) {
            calendar.add(new JLabel(""));
        }

        final int daysInMonth = displayedMonth.lengthOfMonth();

        for (int day = 1; day <= daysInMonth; day++) {

            final LocalDate date = displayedMonth.atDay(day);

            final long count = countEntries(date);

            String label = String.valueOf(day);

            if (count > 0) {
                label = "<html><center>" + day
                        + "<br>" + count
                        + " item(s)</center></html>";
            }

            final JButton dayButton = new JButton(label);

            if (date.equals(selectedStart)
                    || date.equals(selectedEnd)) {

                dayButton.setBackground(new Color(37, 99, 235));
                dayButton.setForeground(Color.WHITE);

            }
            else if (isInSelectedRange(date)) {

                dayButton.setBackground(new Color(219, 234, 254));
                dayButton.setForeground(Color.BLACK);
            }

            if (count > 0) {
                dayButton.setToolTipText(
                        count + " calendar item(s)"
                );
            }

            dayButton.setEnabled(!busy && !importing);

            dayButton.addActionListener(
                    event -> selectDate(date)
            );

            calendar.add(dayButton);
        }

        final int remaining =
                (7 - (offset + daysInMonth) % 7) % 7;

        for (int i = 0; i < remaining; i++) {
            calendar.add(new JLabel(""));
        }

        calendar.revalidate();
        calendar.repaint();
    }

    private void selectDate(LocalDate date) {

        if (busy || importing) {
            return;
        }

        if (selectedStart == null || selectedEnd != null) {

            selectedStart = date;
            selectedEnd = null;

        }
        else if (date.isBefore(selectedStart)) {

            selectedEnd = selectedStart;
            selectedStart = date;

        }
        else {

            selectedEnd = date;
        }

        updateDateFields();

        if (selectedEnd == null) {
            status.setText("Select an end date.");
        }
        else {
            status.setText("Date range selected.");
        }

        clearResults();
        updateControls();
    }

    private boolean isInSelectedRange(LocalDate date) {

        if (selectedStart == null || selectedEnd == null) {
            return false;
        }

        return !date.isBefore(selectedStart)
                && !date.isAfter(selectedEnd);
    }

    private long countEntries(LocalDate date) {

        long count = 0;

        for (Row entry : entries) {

            if (date.equals(entry.getCalendarDate(ZONE))) {
                count++;
            }
        }

        return count;
    }

    private void submit() {
        submit(false);
    }

    private void submit(boolean useAi) {

        if (busy || importing
                || selectedStart == null
                || selectedEnd == null) {

            return;
        }

        pendingRefresh = false;
        busy = true;

        if (useAi) {
            renderCalendar();
        }
        else {
            clearResults();
        }

        status.setText(useAi
                ? "Generating calendar with AI. Please wait..."
                : "Loading calendar items...");

        status.setToolTipText(null);

        updateControls();

        if (useAi) {
            controller.generateWithAi(
                    selectedStart, selectedEnd);
        }
        else {
            controller.execute(
                    selectedStart, selectedEnd);
        }
    }

    private void renderResults(DeadlineBriefingState state) {

        busy = false;

        entries = state.getRows();

        tableModel.setRowCount(0);

        for (Row entry : entries) {

            final String course = entry.getCourseCode() == null
                    ? "Personal"
                    : entry.getCourseCode();

            final String source;

            switch (entry.getSource()) {
                case "CANVAS_ASSIGNMENT":
                    source = "Canvas Assignment";
                    break;
                case "CANVAS_TODO":
                    source = "Canvas To Do";
                    break;
                case "AI_GENERATED":
                    source = "AI Generated";
                    break;
                default:
                    source = "To Do";
            }

            final String reviewStatus =
                    entry.hasConflictingDates()
                            ? "Conflict"
                            : entry.isRequiresReview()
                            ? "Review"
                            : "";

            final String taskStatus = entry.isCompleted()
                    ? "Completed"
                    : "Pending";

            final String todoStatus = entry.isAddedToTodo()
                    ? "Added"
                    : "Not Added";

            tableModel.addRow(new Object[]{
                    course,
                    entry.getTitle(),
                    formatDueDate(entry),
                    source,
                    taskStatus,
                    reviewStatus,
                    todoStatus
            });
        }

        if (state.getErrorMessage() != null
                && !state.getErrorMessage().isBlank()) {

            status.setText(state.getErrorMessage());

        }
        else {

            status.setText(
                    entries.size() + " calendar item(s) found."
            );
        }

        if (!state.getWarnings().isEmpty()) {
            status.setText(entries.size()
                    + " item(s). AI/source warnings available.");

            status.setToolTipText(
                    String.join(" | ", state.getWarnings()));

            showWarnings(state.getWarnings());
        }
        else {
            status.setToolTipText(null);
        }

        renderCalendar();
        updateControls();
        runPendingRefresh();
    }

    private void showWarnings(List<String> warnings) {
        if (!isShowing()) {
            return;
        }
        final JTextArea warningArea = new JTextArea(String.join("\n", warnings));
        warningArea.setEditable(false);
        warningArea.setLineWrap(true);
        warningArea.setWrapStyleWord(true);
        warningArea.setRows(6);
        warningArea.setColumns(45);
        JOptionPane.showMessageDialog(this, new JScrollPane(warningArea), "Calendar Warnings",
                JOptionPane.WARNING_MESSAGE);
    }

    private String formatDueDate(Row entry) {

        if (entry.getDueAt() != null) {

            return entry.getDueAt()
                    .atZone(ZONE)
                    .format(FORMATTER);
        }

        return entry.getDueDate().toString();
    }

    private void clearResults() {

        entries = List.of();

        tableModel.setRowCount(0);

        renderCalendar();
    }

    private Row getSelectedEntry() {

        final int selected = table.getSelectedRow();

        if (selected < 0) {
            return null;
        }

        final int index = table.convertRowIndexToModel(selected);

        if (index >= entries.size()) {
            return null;
        }

        return entries.get(index);
    }

    private void updateControls() {

        final boolean available = !busy && !importing;

        search.setEnabled(
                available
                        && selectedStart != null
                        && selectedEnd != null
        );

        generateAi.setEnabled(
                available
                        && selectedStart != null
                        && selectedEnd != null
        );

        previousMonth.setEnabled(available);
        nextMonth.setEnabled(available);
        currentMonth.setEnabled(available);

        table.setEnabled(available);

        final Row selected = getSelectedEntry();

        openSource.setEnabled(
                available
                        && selected != null
                        && (selected.getSourceUrl() != null
                        || !selected.getSourceUrls().isEmpty())
        );

        addToTodo.setEnabled(
                available
                        && importController != null
                        && selected != null
                        && !selected.isAddedToTodo()
                        && selected.getDeadlineId() != null
        );
    }

    private void openSelectedSource() {

        final Row selected = getSelectedEntry();

        if (busy || importing
                || selected == null
                || (selected.getSourceUrl() == null
                        && selected.getSourceUrls().isEmpty())) {

            return;
        }

        try {

            if (!Desktop.isDesktopSupported()
                    || !Desktop.getDesktop().isSupported(
                    Desktop.Action.BROWSE)) {

                status.setText("Browser unavailable.");
                return;
            }

            List<java.net.URI> urls = selected.getSourceUrls();

            if (urls.isEmpty()) {
                urls = List.of(selected.getSourceUrl());
            }

            java.net.URI chosen = urls.get(0);

            if (urls.size() > 1) {
                final Object result = JOptionPane.showInputDialog(
                        this,
                        "Choose an original source:",
                        "Calendar Sources",
                        JOptionPane.PLAIN_MESSAGE,
                        null,
                        urls.toArray(),
                        chosen
                );

                if (result == null) {
                    return;
                }

                chosen = (java.net.URI) result;
            }

            if (!"https".equalsIgnoreCase(chosen.getScheme())
                    || chosen.getHost() == null
                    || chosen.getUserInfo() != null) {
                status.setText("Invalid source URL.");
                return;
            }

            Desktop.getDesktop().browse(chosen);

        }
        catch (IOException | RuntimeException exception) {

            status.setText("Unable to open source.");
        }
    }

    private void addSelectedToTodo() {

        final Row selected = getSelectedEntry();

        if (busy || importing
                || importController == null
                || selected == null
                || selected.isAddedToTodo()
                || selected.getDeadlineId() == null) {

            return;
        }

        if (selected.isRequiresReview()) {

            final int choice = JOptionPane.showConfirmDialog(
                    this,
                    "This item requires review.\n"
                            + "Check its original source and due date "
                            + "before adding it to To Do.\n"
                            + "Add this item anyway?",
                    "Review Calendar Item",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.WARNING_MESSAGE
            );

            if (choice != JOptionPane.YES_OPTION) {
                return;
            }
        }

        importing = true;

        status.setText("Adding task to To Do...");

        renderCalendar();
        updateControls();

        importController.execute(selected);
    }

    public void setImportController(
            DeadlineTaskImportController importController) {

        this.importController = importController;

        updateControls();
    }

    public void handleImportMessage(String message) {

        SwingUtilities.invokeLater(() -> {

            importing = false;

            status.setText(message);

            renderCalendar();
            updateControls();
            runPendingRefresh();
        });
    }

    public void refreshCalendar() {

        SwingUtilities.invokeLater(() -> {

            pendingRefresh = true;

            runPendingRefresh();
        });
    }

    private void runPendingRefresh() {

        if (pendingRefresh
                && !busy
                && !importing
                && selectedStart != null
                && selectedEnd != null) {

            pendingRefresh = false;

            submit();
        }
    }
}
