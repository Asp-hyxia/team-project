
package view;

import interface_adapter.deadline_briefing.DeadlineBriefingState.Row;
import interface_adapter.deadline_briefing.DeadlineBriefingController;
import interface_adapter.deadline_briefing.DeadlineBriefingViewModel;
import interface_adapter.deadline_briefing.DeadlineBriefingState;
import interface_adapter.find_resources.ResourcesViewModel;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.DefaultTableCellRenderer;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Color;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.Component;

import java.io.IOException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

public final class DeadlineBriefingView extends JPanel {

    private static final ZoneId ZONE =
            ZoneId.of("America/Toronto");

    private final DeadlineBriefingController controller;
    private final DeadlineBriefingViewModel model;
    private final ResourcesViewModel resourceModel;

    private final JComboBox<ResourcesViewModel.CourseOption> courses =
            new JComboBox<>();

    private final JTextField startDate = new JTextField(10);
    private final JTextField endDate = new JTextField(10);

    private final JButton search =
            new JButton("Load Deadlines");

    private final JButton openSource =
            new JButton("Open Canvas Source");

    private final JLabel status =
            new JLabel("Select a course and a date range.");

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
    private boolean updatingCourses;
    private boolean pendingCourseUpdate;

    private List<Row> deadlines = List.of();

    private final DefaultTableModel tableModel =
            new DefaultTableModel(
                    new String[]{"Deadline", "Due Date", "Source URL"},
                    0
            ) {
                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }
            };

    private final JTable table = new JTable(tableModel);

    public DeadlineBriefingView(
            DeadlineBriefingController controller,
            DeadlineBriefingViewModel model,
            ResourcesViewModel resourceModel) {

        super(new BorderLayout(8, 8));

        this.controller = controller;
        this.model = model;
        this.resourceModel = resourceModel;

        setBorder(BorderFactory.createEmptyBorder(
                12, 12, 12, 12
        ));

        // Heading
        JPanel heading = new JPanel(new BorderLayout());

        JLabel title = new JLabel("Upcoming Deadlines");
        title.setFont(title.getFont().deriveFont(20f));

        heading.add(title, BorderLayout.NORTH);

        // Course and date selection
        JPanel controls = new JPanel(
                new FlowLayout(FlowLayout.LEFT)
        );

        startDate.setEditable(false);
        endDate.setEditable(false);

        courses.setPreferredSize(new Dimension(300, 28));

        controls.add(new JLabel("Course:"));
        controls.add(courses);

        controls.add(new JLabel("Start Date:"));
        controls.add(startDate);

        controls.add(new JLabel("End Date:"));
        controls.add(endDate);

        controls.add(search);

        JPanel courseControls = new JPanel(
                new FlowLayout(FlowLayout.LEFT)
        );

        courseControls.add(new JLabel("Course:"));
        courseControls.add(courses);

        JPanel dateControls = new JPanel(
                new FlowLayout(FlowLayout.LEFT)
        );

        dateControls.add(new JLabel("Start Date:"));
        dateControls.add(startDate);
        dateControls.add(new JLabel("End Date:"));
        dateControls.add(endDate);
        dateControls.add(search);

        JPanel allControls = new JPanel(
                new GridLayout(2, 1)
        );

        allControls.add(courseControls);
        allControls.add(dateControls);

        heading.add(allControls, BorderLayout.CENTER);
        add(heading, BorderLayout.NORTH);

        // Calendar
        JPanel calendarPanel =
                new JPanel(new BorderLayout(4, 4));

        JPanel navigation =
                new JPanel(new BorderLayout());

        navigation.add(previousMonth, BorderLayout.WEST);
        navigation.add(monthLabel, BorderLayout.CENTER);
        navigation.add(nextMonth, BorderLayout.EAST);

        calendarPanel.add(navigation, BorderLayout.NORTH);
        calendarPanel.add(calendar, BorderLayout.CENTER);

        // Deadline table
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

                        JLabel label = (JLabel)
                                super.getTableCellRendererComponent(
                                        t, value, selected,
                                        focused, row, column
                                );

                        label.putClientProperty("html", null);
                        return label;
                    }
                }
        );

        courses.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(
                    JList<?> list, Object value, int index,
                    boolean selected, boolean focused) {

                JLabel label = (JLabel)
                        super.getListCellRendererComponent(
                                list, value, index,
                                selected, focused
                        );

                label.putClientProperty("html", null);
                return label;
            }
        });

        JScrollPane results = new JScrollPane(table);

        JSplitPane splitPane = new JSplitPane(
                JSplitPane.VERTICAL_SPLIT,
                calendarPanel,
                results
        );

        splitPane.setResizeWeight(0.65);

        add(splitPane, BorderLayout.CENTER);

        // Footer
        JPanel footer = new JPanel(new BorderLayout());

        footer.add(status, BorderLayout.CENTER);
        footer.add(openSource, BorderLayout.EAST);

        add(footer, BorderLayout.SOUTH);

        // Month navigation
        previousMonth.addActionListener(event -> {
            displayedMonth = displayedMonth.minusMonths(1);
            renderCalendar();
        });

        nextMonth.addActionListener(event -> {
            displayedMonth = displayedMonth.plusMonths(1);
            renderCalendar();
        });

        // Load deadlines
        search.addActionListener(event -> submit());

        // Course selection
        courses.addActionListener(event -> {
            if (!busy && !updatingCourses) {
                clearResults();
                status.setText(
                        "Select a date range and load deadlines."
                );
                updateControls();
            }
        });

        // Open original Canvas source
        openSource.addActionListener(
                event -> openSelectedSource()
        );

        table.getSelectionModel().addListSelectionListener(
                event -> updateControls()
        );

        // Listen for course list updates
        resourceModel.addListener(event ->
                SwingUtilities.invokeLater(() ->
                        updateCourses(resourceModel.getState())
                )
        );

        // Listen for deadline results
        model.addListener(event ->
                SwingUtilities.invokeLater(() ->
                        renderResults(model.getState())
                )
        );

        updateCourses(resourceModel.getState());
        renderCalendar();
        updateControls();
    }

    private void updateCourses(ResourcesViewModel.State state) {

        if (busy) {
            pendingCourseUpdate = true;
            return;
        }

        pendingCourseUpdate = false;

        ResourcesViewModel.CourseOption previous =
                (ResourcesViewModel.CourseOption)
                        courses.getSelectedItem();

        updatingCourses = true;

        try {
            courses.removeAllItems();

            for (ResourcesViewModel.CourseOption course : state.courses) {
                courses.addItem(course);

                if (previous != null && course.id == previous.id) {
                    courses.setSelectedItem(course);
                }
            }
        } finally {
            updatingCourses = false;
        }

        ResourcesViewModel.CourseOption current =
                (ResourcesViewModel.CourseOption)
                        courses.getSelectedItem();

        if (previous == null || current == null
                || previous.id != current.id) {

            clearResults();

            status.setText(
                    "Select a date range and load deadlines."
            );
        }

        if (courses.getItemCount() == 0) {
            status.setText("Courses unavailable: " + state.message);
        }

        updateControls();
    }

    private void renderCalendar() {

        monthLabel.setText(displayedMonth.toString());

        calendar.removeAll();

        String[] weekdays = {
                "Mon", "Tue", "Wed", "Thu",
                "Fri", "Sat", "Sun"
        };

        for (String weekday : weekdays) {
            calendar.add(
                    new JLabel(weekday, SwingConstants.CENTER)
            );
        }

        LocalDate firstDay = displayedMonth.atDay(1);

        int offset = firstDay.getDayOfWeek().getValue() - 1;

        for (int i = 0; i < offset; i++) {
            calendar.add(new JLabel(""));
        }

        int daysInMonth = displayedMonth.lengthOfMonth();

        for (int day = 1; day <= daysInMonth; day++) {

            LocalDate date = displayedMonth.atDay(day);

            long count = countDeadlines(date);

            String label = String.valueOf(day);

            if (count > 0) {
                label = "<html><center>" + day
                        + "<br>" + count
                        + " due</center></html>";
            }

            JButton dayButton = new JButton(label);

            if (date.equals(selectedStart)
                    || date.equals(selectedEnd)) {

                dayButton.setBackground(new Color(37, 99, 235));
                dayButton.setForeground(Color.WHITE);

            } else if (isInSelectedRange(date)) {

                dayButton.setBackground(new Color(219, 234, 254));
                dayButton.setForeground(Color.BLACK);
            }

            if (count > 0) {
                dayButton.setToolTipText(
                        count + " deadline(s)"
                );
            }

            dayButton.setEnabled(!busy);

            dayButton.addActionListener(
                    event -> selectDate(date)
            );

            calendar.add(dayButton);
        }

        int remaining =
                (7 - (offset + daysInMonth) % 7) % 7;

        for (int i = 0; i < remaining; i++) {
            calendar.add(new JLabel(""));
        }

        calendar.revalidate();
        calendar.repaint();
    }

    private void selectDate(LocalDate date) {

        if (busy) {
            return;
        }

        if (selectedStart == null || selectedEnd != null) {

            selectedStart = date;
            selectedEnd = null;

        } else if (date.isBefore(selectedStart)) {

            selectedEnd = selectedStart;
            selectedStart = date;

        } else {

            selectedEnd = date;
        }

        startDate.setText(selectedStart.toString());

        if (selectedEnd == null) {

            endDate.setText("");
            status.setText("Select an end date.");

        } else {

            endDate.setText(selectedEnd.toString());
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

    private long countDeadlines(LocalDate date) {

        long count = 0;

        for (Row deadline : deadlines) {

            LocalDate dueDate = deadline.getDueAt()
                    .atZone(ZONE)
                    .toLocalDate();

            if (date.equals(dueDate)) {
                count++;
            }
        }

        return count;
    }

    private void submit() {

        ResourcesViewModel.CourseOption course =
                (ResourcesViewModel.CourseOption)
                        courses.getSelectedItem();

        if (busy || course == null
                || selectedStart == null
                || selectedEnd == null) {

            return;
        }

        busy = true;

        clearResults();

        status.setText("Loading deadlines...");

        updateControls();

        controller.execute(
                course.id,
                selectedStart,
                selectedEnd
        );
    }

    private void renderResults(DeadlineBriefingState state) {

        busy = false;

        deadlines = state.getDeadlines();

        tableModel.setRowCount(0);

        DateTimeFormatter formatter =
                DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

        for (Row deadline : deadlines) {

            String dueDate = deadline.getDueAt()
                    .atZone(ZONE)
                    .format(formatter);

            tableModel.addRow(new Object[]{
                    deadline.getTitle(),
                    dueDate,
                    deadline.getSourceUrl().toString()
            });
        }

        if (state.getErrorMessage() != null
                && !state.getErrorMessage().isBlank()) {

            status.setText(state.getErrorMessage());

        } else {

            status.setText(
                    deadlines.size() + " deadline(s) found."
            );
        }

        if (pendingCourseUpdate) {
            updateCourses(resourceModel.getState());
        }

        renderCalendar();
        updateControls();
    }

    private void clearResults() {

        deadlines = List.of();

        tableModel.setRowCount(0);

        renderCalendar();
    }

    private void updateControls() {

        courses.setEnabled(!busy);

        search.setEnabled(
                !busy
                        && courses.getSelectedItem() != null
                        && selectedStart != null
                        && selectedEnd != null
        );

        previousMonth.setEnabled(!busy);
        nextMonth.setEnabled(!busy);

        table.setEnabled(!busy);

        openSource.setEnabled(
                !busy && table.getSelectedRow() >= 0
        );
    }

    private void openSelectedSource() {

        int selected = table.getSelectedRow();

        if (selected < 0 || busy) {
            return;
        }

        int index = table.convertRowIndexToModel(selected);

        if (index >= deadlines.size()) {
            return;
        }

        try {

            if (!Desktop.isDesktopSupported()
                    || !Desktop.getDesktop().isSupported(
                    Desktop.Action.BROWSE)) {

                status.setText(
                        "Copy the source URL into your browser."
                );

                return;
            }

            Desktop.getDesktop().browse(
                    deadlines.get(index).getSourceUrl()
            );

        } catch (IOException | RuntimeException exception) {

            status.setText("Unable to open Canvas source.");
        }
    }
}
