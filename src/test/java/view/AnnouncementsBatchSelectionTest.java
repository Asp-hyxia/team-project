package view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

import interface_adapter.announcements.AnnouncementsController;
import interface_adapter.announcements.AnnouncementsViewModel;
import interface_adapter.find_resources.ResourcesViewModel;
import interface_adapter.summarize_announcements.AnnouncementTaskImportController;
import interface_adapter.summarize_announcements.ImportTasksViewModel;
import interface_adapter.summarize_announcements.SummarizeAnnouncementsController;
import interface_adapter.summarize_announcements.SummarizeAnnouncementsPresenter;
import interface_adapter.summarize_announcements.SummarizeAnnouncementsViewModel;
import use_case.summarize_announcements.SummarizeAnnouncementsException;
import use_case.summarize_announcements.SummarizeAnnouncementsOutputData;

final class AnnouncementsBatchSelectionTest {
    @Test
    void limitsTheSelectionAndShowsEachResultFromOneSubmission() throws Exception {
        final List<AnnouncementsViewModel.Row> posts = IntStream.range(0, 13)
                .mapToObj(index -> new AnnouncementsViewModel.Row(
                        "https://canvas.example.edu/announcements/" + index, "Post " + index, "", "Body"))
                .collect(Collectors.toList());
        final AnnouncementsViewModel listing = new AnnouncementsViewModel();
        final SummarizeAnnouncementsViewModel summaries = new SummarizeAnnouncementsViewModel();
        final SummarizeAnnouncementsPresenter presenter = new SummarizeAnnouncementsPresenter(summaries);
        final Queue<Runnable> pending = new ArrayDeque<>();
        final List<String> requested = new ArrayList<>();
        final SummarizeAnnouncementsController summarize = new SummarizeAnnouncementsController(input -> {
            final String url = input.announcementUrl;
            requested.add(url);
            final AnnouncementsViewModel.Row post = posts.stream().filter(row -> row.url.equals(url)).findFirst()
                    .orElseThrow();
            if (post == posts.get(4)) {
                presenter.presentFailure(SummarizeAnnouncementsException.Code.SUMMARIZER_UNAVAILABLE);
            }
            else {
                presenter.present(new SummarizeAnnouncementsOutputData(
                        post.title, url, Instant.EPOCH, Instant.EPOCH, "Summary of " + post.title, List.of()));
            }
        }, pending::add, presenter);
        final AnnouncementsView view = edt(() -> {
            final AnnouncementsView result = new AnnouncementsView(
                    new AnnouncementsController(input -> { }, Runnable::run, failure -> { }),
                    listing, new ImportTasksViewModel(), new ResourcesViewModel(), summarize, summaries,
                    new AnnouncementTaskImportController(input -> { }, Runnable::run, failure -> { }));
            listing.setState(new AnnouncementsViewModel.State(posts, "Loaded"));
            return result;
        });

        edt(() -> {
            final JTable table = find(view, JTable.class, component -> true);
            final JButton select = find(view, JButton.class, button -> button.getText().equals("Select first 10"));
            final JButton submit = find(view, JButton.class, button -> button.getText().startsWith("Summarize selected"));
            select.doClick(0);
            table.setValueAt(true, 10, 0);
            assertEquals(Boolean.FALSE, table.getValueAt(10, 0));
            assertEquals("Summarize selected (10/10)", submit.getText());

            select.doClick(0);
            table.setValueAt(true, 0, 0);
            table.setValueAt(true, 4, 0);
            table.setValueAt(true, 12, 0);
            assertEquals("Summarize selected (3/10)", submit.getText());
            submit.doClick(0);
            assertFalse(submit.isEnabled());
            assertEquals(1, pending.size());
            return null;
        });

        pending.remove().run();

        edt(() -> {
            final JTabbedPane details = find(view, JTabbedPane.class, component -> true);
            final JTextArea output = find((Container) details.getSelectedComponent(), JTextArea.class, component -> true);
            assertEquals(List.of(posts.get(0).url, posts.get(4).url, posts.get(12).url), requested);
            assertTrue(output.getText().contains("Summary of Post 0"));
            assertTrue(output.getText().contains("Post 4\nThe summary could not be generated."));
            assertTrue(output.getText().contains("Summary of Post 12"));
            assertNotNull(find(view, JLabel.class,
                label -> label.getText().equals("Summarized 2 / 3 announcements.")));
            assertTrue(find(view, JButton.class, button -> button.getText().startsWith("Summarize selected")).isEnabled());
            return null;
        });
    }

    private static <T> T edt(Callable<T> action) throws Exception {
        final FutureTask<T> task = new FutureTask<>(action);
        SwingUtilities.invokeAndWait(task);
        return task.get();
    }

    private static <T extends Component> T find(Container container, Class<T> type, Predicate<T> matches) {
        for (Component child : container.getComponents()) {
            if (type.isInstance(child) && matches.test(type.cast(child))) {
                return type.cast(child);
            }
            if (child instanceof Container) {
                final T found = find((Container) child, type, matches);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}
