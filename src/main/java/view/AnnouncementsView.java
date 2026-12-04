package view;

import entity.Announcement;
import interface_adapter.announcements.AnnouncementsController;
import interface_adapter.find_resources.ResourcesViewModel;
import java.util.concurrent.Executor;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import javax.swing.JButton;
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
import org.jsoup.Jsoup;
import use_case.summarize_announcements.AnnouncementGateway;

/** Course selector and announcement list for UC5. */
public final class AnnouncementsView extends JPanel {
    private static final ZoneId ZONE = ZoneId.of("America/Toronto");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final ResourcesViewModel courses;
    private final AnnouncementsController controller;
    private final JComboBox<ResourcesViewModel.CourseOption> coursePicker = new JComboBox<>();
    private final JLabel status = new JLabel("Select a course to view announcements.");
    private final JTextArea details = new JTextArea();
    private final DefaultTableModel rows = new DefaultTableModel(new String[]{"Posted", "Announcement"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable table = new JTable(rows);
    private List<Announcement> announcements = List.of();
    private boolean updatingCourses;

    public AnnouncementsView(AnnouncementGateway gateway, Executor worker, ResourcesViewModel courses) {
        super(new BorderLayout(8, 8));
        this.courses = courses;
        this.controller = new AnnouncementsController(gateway, worker, SwingUtilities::invokeLater, this::render);
        JButton refresh = new JButton("Load announcements");
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEADING));
        controls.add(new JLabel("Course:"));
        controls.add(coursePicker);
        controls.add(refresh);
        add(controls, BorderLayout.NORTH);

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        details.setEditable(false);
        details.setLineWrap(true);
        details.setWrapStyleWord(true);
        JSplitPane content = new JSplitPane(JSplitPane.VERTICAL_SPLIT,
                new JScrollPane(table), new JScrollPane(details));
        content.setResizeWeight(0.55);
        add(content, BorderLayout.CENTER);
        add(status, BorderLayout.SOUTH);

        refresh.addActionListener(event -> loadSelectedCourse());
        coursePicker.addActionListener(event -> {
            if (!updatingCourses) { loadSelectedCourse(); }
        });
        table.getSelectionModel().addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) { showSelectedAnnouncement(); }
        });
        courses.addListener(event -> SwingUtilities.invokeLater(this::refreshCourses));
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
            rows.addRow(new Object[]{DATE.format(announcement.getTime().atZone(ZONE)), announcement.getTitle()});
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
}
