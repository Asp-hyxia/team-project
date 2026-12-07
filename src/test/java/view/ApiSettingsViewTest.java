package view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

final class ApiSettingsViewTest {
    @Test
    void masksCredentialsAndOmitsEnvironmentOverridesOnSave() throws Exception {
        final AtomicReference<Map<String, String>> edits = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            final ApiSettingsView view = new ApiSettingsView(edits::set);
            view.display(Map.of("CANVAS_TOKEN", "saved-canvas-token"), Set.of("DEEPSEEK_API_KEY"));
            final JTextField origin = (JTextField) label(view, "Canvas base URL").getLabelFor();
            final JPasswordField canvas = (JPasswordField) label(view, "Canvas access token").getLabelFor();
            final JPasswordField model = (JPasswordField) label(view, "DeepSeek API key (for AI features) (environment)")
                    .getLabelFor();
            assertEquals("https://q.utoronto.ca", origin.getText());
            assertTrue(canvas.echoCharIsSet());
            assertFalse(model.isEditable());
            assertEquals(0, model.getPassword().length);

            canvas.setText("new-canvas-token");
            find(view, JButton.class, button -> button.getText().equals("Save and Apply")).doClick(0);
        });

        assertEquals("new-canvas-token", edits.get().get("CANVAS_TOKEN"));
        assertFalse(edits.get().containsKey("DEEPSEEK_API_KEY"));
    }

    private static JLabel label(Container container, String caption) {
        return find(container, JLabel.class, label -> caption.equals(label.getText()));
    }

    private static <T extends Component> T find(Container container, Class<T> type, Predicate<T> matches) {
        for (Component child : container.getComponents()) {
            if (type.isInstance(child) && matches.test(type.cast(child))) {
                return type.cast(child);
            }
            if (child instanceof Container) {
                final T nested = find((Container) child, type, matches);
                if (nested != null) {
                    return nested;
                }
            }
        }
        return null;
    }
}
