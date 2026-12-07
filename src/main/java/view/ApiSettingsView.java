package view;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;

/** Edits local connection settings. Credential fields are masked. */
public final class ApiSettingsView extends JPanel {
    private static final String DEFAULT_CANVAS_ORIGIN = "https://q.utoronto.ca";
    private static final int FIELD_COLUMNS = 32;

    private final Map<String, JTextField> fields = new LinkedHashMap<>();
    private final Map<String, JLabel> labels = new LinkedHashMap<>();
    private final Map<String, String> captions = new LinkedHashMap<>();
    private final JLabel status = new JLabel(" ");

    public ApiSettingsView(Consumer<Map<String, String>> onApply) {
        super(new BorderLayout());
        setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));
        final JPanel pane = new JPanel(new BorderLayout(0, 12));
        final JPanel form = new JPanel(new GridLayout(0, 2, 12, 8));
        addField(form, "CANVAS_ORIGIN", "Canvas base URL", new JTextField(FIELD_COLUMNS));
        addField(form, "CANVAS_TOKEN", "Canvas access token", new JPasswordField(FIELD_COLUMNS));
        addField(form, "DEEPSEEK_API_KEY", "DeepSeek API key (for AI features)", new JPasswordField(FIELD_COLUMNS));
        addField(form, "DEEPSEEK_MODEL", "DeepSeek model (optional)", new JTextField(FIELD_COLUMNS));
        pane.add(form, BorderLayout.CENTER);

        final JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, 0));
        final JButton apply = new JButton("Save and Apply");
        apply.addActionListener(event -> onApply.accept(enteredValues()));
        actions.add(apply);
        final JPanel footer = new JPanel(new BorderLayout(0, 8));
        footer.add(actions, BorderLayout.NORTH);
        footer.add(status, BorderLayout.SOUTH);
        pane.add(footer, BorderLayout.SOUTH);
        final JPanel alignment = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, 0));
        alignment.add(pane);
        add(alignment, BorderLayout.NORTH);
    }

    private void addField(JPanel form, String key, String caption, JTextField field) {
        final JLabel label = new JLabel(caption);
        label.setLabelFor(field);
        fields.put(key, field);
        labels.put(key, label);
        captions.put(key, caption);
        form.add(label);
        form.add(field);
    }

    public void display(Map<String, String> values, Set<String> overridden) {
        fields.forEach((key, field) -> {
            final boolean suppliedByEnvironment = overridden.contains(key);
            final String value = values.getOrDefault(key, "");
            if (suppliedByEnvironment) {
                field.setText("");
                labels.get(key).setText(captions.get(key) + " (environment)");
            }
            else {
                field.setText("CANVAS_ORIGIN".equals(key) && value.isBlank() ? DEFAULT_CANVAS_ORIGIN : value);
                labels.get(key).setText(captions.get(key));
            }
            field.setEditable(!suppliedByEnvironment);
        });
    }

    public void showStatus(String text) {
        status.setText(text);
    }

    private Map<String, String> enteredValues() {
        final Map<String, String> values = new LinkedHashMap<>();
        fields.forEach((key, field) -> {
            if (field.isEditable()) {
                values.put(key, readValue(field));
            }
        });
        return values;
    }

    private static String readValue(JTextField field) {
        if (field instanceof JPasswordField) {
            final char[] password = ((JPasswordField) field).getPassword();
            try {
                return new String(password);
            }
            finally {
                Arrays.fill(password, '\0');
            }
        }
        return field.getText();
    }
}
