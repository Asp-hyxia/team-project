package view;

import java.awt.BorderLayout;
import java.awt.Component;
import java.util.List;

import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import interface_adapter.browse_course.BrowseCourseController;
import interface_adapter.browse_course.BrowseCourseViewModel;
import interface_adapter.find_resources.ResourcesViewModel.CourseOption;
import interface_adapter.find_resources.ResourcesViewModel;

/** Opens an active Canvas favorite without requiring its URL. */
final class CanvasFavoritesPicker extends JPanel {
    private static final int HORIZONTAL_GAP = 6;
    private static final String EMPTY_SELECTION = "Select a course";

    private final BrowseCourseViewModel browse;
    private final ResourcesViewModel favorites;
    private final JComboBox<CourseOption> picker = new JComboBox<>();
    private final JLabel status = new JLabel("Loading Canvas favorites\u2026");
    private final JButton reload = new JButton("Reload favorites");

    CanvasFavoritesPicker(BrowseCourseController controller, BrowseCourseViewModel browse,
            ResourcesViewModel favorites, Runnable reloadFavorites) {
        super(new BorderLayout(HORIZONTAL_GAP, 2));
        this.browse = browse;
        this.favorites = favorites;
        picker.setPrototypeDisplayValue(new CourseOption(0, "Select a Canvas course"));
        picker.setEnabled(false);
        picker.setRenderer(new PlainCourseRenderer());

        final JLabel label = new JLabel("Canvas favorites");
        label.setLabelFor(picker);
        add(label, BorderLayout.WEST);
        add(picker, BorderLayout.CENTER);
        add(reload, BorderLayout.EAST);
        add(status, BorderLayout.SOUTH);

        picker.addActionListener(event -> openSelectedCourse(controller));
        reload.addActionListener(event -> {
            reload.setEnabled(false);
            status.setText("Refreshing Canvas favorites\u2026");
            status.setVisible(true);
            reloadFavorites.run();
        });
        favorites.addListener(event -> SwingUtilities.invokeLater(this::updateFavorites));
        browse.addListener(event -> updateSelection());
    }

    private void openSelectedCourse(BrowseCourseController controller) {
        final CourseOption selected = (CourseOption) picker.getSelectedItem();
        final var state = browse.state();
        if (selected != null && !state.loading && selected.id != state.courseId) {
            controller.open(selected.id);
        }
    }

    private void updateFavorites() {
        final var catalog = favorites.getState();
        final var state = browse.state();
        final CourseOption selected = (CourseOption) picker.getSelectedItem();
        long selectedId = state.courseId;
        if (state.loading && selected != null) {
            selectedId = selected.id;
        }
        final var options = new DefaultComboBoxModel<>(catalog.courses.toArray(new CourseOption[0]));
        options.setSelectedItem(findCourse(catalog.courses, selectedId));
        picker.setModel(options);
        picker.setEnabled(!state.loading && options.getSize() > 0);
        reload.setEnabled(true);
        status.setText(catalog.message);
        status.setVisible(catalog.courses.isEmpty());
    }

    private void updateSelection() {
        final var state = browse.state();
        picker.setEnabled(!state.loading && picker.getItemCount() > 0);
        if (!state.loading) {
            picker.setSelectedItem(findCourse(favorites.getState().courses, state.courseId));
        }
    }

    private static CourseOption findCourse(List<CourseOption> courses, long courseId) {
        return courses.stream().filter(course -> course.id == courseId).findFirst().orElse(null);
    }

    private static final class PlainCourseRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value,
                int index, boolean selected, boolean focused) {
            putClientProperty("html.disable", Boolean.TRUE);
            Object display = value;
            if (display == null) {
                display = EMPTY_SELECTION;
            }
            return super.getListCellRendererComponent(list, display, index, selected, focused);
        }
    }
}
