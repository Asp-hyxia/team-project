package view;

import interface_adapter.saved_resources.SavedResourceViewData;
import interface_adapter.saved_resources.SavedResourcesController;
import interface_adapter.saved_resources.SavedResourcesViewModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.Cursor;
import java.awt.font.TextAttribute;
import java.util.HashMap;
import javax.swing.SwingConstants;
import interface_adapter.saved_resources.SavedReferenceHandoff;
import java.util.LinkedHashMap;
import javax.swing.JCheckBox;

/** UC4 Saved view: saved links grouped by course, with title search, notes, open, and remove. */
public class SavedResourcesView extends JPanel implements PropertyChangeListener {
    private static final int SEARCH_DELAY_MS = 250;
    private static final int NOTE_PREVIEW_LENGTH = 120;
    private static final Color ERROR = new Color(170, 0, 0);

    private static final Color LINK = new Color(0x0B, 0x5C, 0xAD);
    private static final Color LINK_HOVER = new Color(0x06, 0x3A, 0x70);

    private final SavedResourcesController controller;
    private final SavedResourcesViewModel viewModel;
    private final JTextField searchField = new JTextField(24);
    private final JLabel messageLabel = new JLabel(" ");
    private final JPanel resourcesPanel = new JPanel();
    private final Timer searchTimer = new Timer(SEARCH_DELAY_MS, event -> refresh());
    private final SavedReferenceHandoff handoff;
    /** Checked items by saved ID, kept in check order and across searches and re-renders. */
    private final Map<String, SavedResourceViewData> selected = new LinkedHashMap<>();
    private final JButton useAsReferences = new JButton("Use as references");
    private final JLabel selectionCount = new JLabel(" ");
    private final JLabel referenceStatus = plainLabel(" ");

    public SavedResourcesView(SavedResourcesController controller, SavedResourcesViewModel viewModel) {
        this(controller, viewModel, null);
    }

    /** @param handoff receives checked items, or null to hide reference selection */
    public SavedResourcesView(SavedResourcesController controller, SavedResourcesViewModel viewModel,
                              SavedReferenceHandoff handoff) {
        this.controller = controller;
        this.viewModel = viewModel;
        this.handoff = handoff;
        viewModel.addListener(this);

        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        add(searchBar(), BorderLayout.NORTH);

        resourcesPanel.setLayout(new BoxLayout(resourcesPanel, BoxLayout.Y_AXIS));
        JScrollPane scroll = new JScrollPane(resourcesPanel);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        add(scroll, BorderLayout.CENTER);
        render();
    }

    /** Reloads saved resources with the current search text. Call on the Event Dispatch Thread. */
    public void refresh() {
        controller.search(searchField.getText());
    }

    @Override
    public void propertyChange(PropertyChangeEvent event) {
        if (SwingUtilities.isEventDispatchThread()) {
            render();
        }
        else {
            SwingUtilities.invokeLater(this::render);
        }
    }

    private JComponent searchBar() {
        searchTimer.setRepeats(false);
        searchField.getAccessibleContext().setAccessibleName("Search saved titles");
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { searchTimer.restart(); }
            @Override public void removeUpdate(DocumentEvent e) { searchTimer.restart(); }
            @Override public void changedUpdate(DocumentEvent e) { searchTimer.restart(); }
        });
        searchField.addActionListener(event -> {
            searchTimer.stop();
            refresh();
        });
        JButton clear = new JButton("Clear");
        clear.addActionListener(event -> searchField.setText(""));

        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        row.add(new JLabel("Search titles:"));
        row.add(searchField);
        row.add(clear);
        if (handoff != null) {
            useAsReferences.setToolTipText("Select saved Pages or PDFs for Course questions.");
            useAsReferences.addActionListener(event -> useSelected());
            row.add(Box.createHorizontalStrut(12));
            row.add(useAsReferences);
            row.add(selectionCount);
        }

        referenceStatus.getAccessibleContext().setAccessibleName("Reference status");
        JPanel messages = new JPanel();
        messages.setLayout(new BoxLayout(messages, BoxLayout.Y_AXIS));
        messages.add(messageLabel);
        messages.add(referenceStatus);

        JPanel bar = new JPanel(new BorderLayout(0, 6));
        bar.add(row, BorderLayout.NORTH);
        bar.add(messages, BorderLayout.SOUTH);
        return bar;
    }

    private void render() {
        SavedResourcesViewModel.State state = viewModel.getState();
        messageLabel.setText(state.message == null || state.message.isBlank() ? " " : state.message);
        messageLabel.setForeground(state.successful ? UIManager.getColor("Label.foreground") : ERROR);

        resourcesPanel.removeAll();
        for (Map.Entry<String, List<SavedResourceViewData>> group : state.groups.entrySet()) {
            resourcesPanel.add(courseHeader(group.getKey(), group.getValue().size()));
            for (SavedResourceViewData resource : group.getValue()) {
                resourcesPanel.add(resourceRow(resource));
                resourcesPanel.add(Box.createVerticalStrut(6));
            }
        }
        for (SavedResourceViewData resource : state.resources) {
            selected.computeIfPresent(resource.getId(), (id, old) -> resource);   // keep the newest data
        }
        updateSelectionControls();
        resourcesPanel.revalidate();
        resourcesPanel.repaint();
    }

    private static JLabel courseHeader(String courseName, int count) {
        JLabel header = plainLabel(courseName + " (" + count + ")");
        header.setFont(header.getFont().deriveFont(Font.BOLD, header.getFont().getSize2D() + 2f));
        header.setBorder(BorderFactory.createEmptyBorder(8, 0, 4, 0));
        header.setAlignmentX(LEFT_ALIGNMENT);
        return header;
    }

    private JComponent resourceRow(SavedResourceViewData resource) {
        JButton title = titleLink(resource);
        JLabel note = plainLabel(notePreview(resource.getNote()));
        if (resource.getNote().isBlank()) {
            note.setForeground(Color.GRAY);
        }
        else {
            note.setToolTipText(resource.getNote());
        }

        JPanel information = new JPanel();
        information.setLayout(new BoxLayout(information, BoxLayout.Y_AXIS));
        information.setOpaque(false);
        information.add(title);
        information.add(note);
        MouseAdapter doubleClickOpens = new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent event) {
                if (SwingUtilities.isLeftMouseButton(event) && event.getClickCount() == 2) {
                    LinkOpener.open(SavedResourcesView.this, resource.getSourceUrl());
                }
            }
        };
        // Labels with tooltips receive their own mouse events, so each part listens.
        information.addMouseListener(doubleClickOpens);
        note.addMouseListener(doubleClickOpens);

        JButton open = new JButton("Open in Canvas");
        open.addActionListener(event -> LinkOpener.open(this, resource.getSourceUrl()));
        JButton editNote = new JButton(resource.getNote().isBlank() ? "Add note" : "Edit note");
        editNote.addActionListener(event -> editNote(resource));
        JButton remove = new JButton("Remove");
        remove.addActionListener(event -> {
            selected.remove(resource.getId());
            updateSelectionControls();
            controller.remove(resource.getId());
        });;
        open.getAccessibleContext().setAccessibleName("Open " + resource.getTitle());
        editNote.getAccessibleContext().setAccessibleName("Edit note for " + resource.getTitle());
        remove.getAccessibleContext().setAccessibleName("Remove " + resource.getTitle());

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        actions.setOpaque(false);
        actions.add(open);
        actions.add(editNote);
        actions.add(remove);

        JPanel row = new JPanel(new BorderLayout(10, 4));
        row.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Color.LIGHT_GRAY),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)));
        row.add(information, BorderLayout.CENTER);
        row.add(actions, BorderLayout.EAST);
        if (handoff != null) {
            JCheckBox pick = new JCheckBox();
            pick.setOpaque(false);
            pick.setSelected(selected.containsKey(resource.getId()));
            pick.getAccessibleContext().setAccessibleName("Select " + resource.getTitle());
            pick.addItemListener(event -> {
                if (pick.isSelected()) { selected.put(resource.getId(), resource); }
                else { selected.remove(resource.getId()); }
                updateSelectionControls();
            });
            row.add(pick, BorderLayout.WEST);
        }
        row.setAlignmentX(LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, row.getPreferredSize().height));
        return row;
    }

    /** A title that looks like a hyperlink and opens on one click; Tab + Space also work. */
    private JButton titleLink(SavedResourceViewData resource) {
        JButton link = new JButton(resource.getTitle());
        // Canvas titles are untrusted text, so Swing must not render them as HTML.
        link.putClientProperty("html.disable", Boolean.TRUE);

        Font bold = link.getFont().deriveFont(Font.BOLD);
        Map<TextAttribute, Object> attributes = new HashMap<>(bold.getAttributes());
        attributes.put(TextAttribute.UNDERLINE, TextAttribute.UNDERLINE_ON);
        link.setFont(bold.deriveFont(attributes));
        link.setForeground(LINK);

        link.setBorder(BorderFactory.createEmptyBorder(1, 0, 1, 0));
        link.setBorderPainted(false);
        link.setContentAreaFilled(false);
        link.setOpaque(false);
        link.setHorizontalAlignment(SwingConstants.LEFT);
        link.setAlignmentX(LEFT_ALIGNMENT);
        link.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        link.setToolTipText(resource.getSourceUrl().toString());   // URI → String
        link.getAccessibleContext().setAccessibleName("Open " + resource.getTitle());

        link.addActionListener(event -> LinkOpener.open(this, resource.getSourceUrl()));
        link.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent event) { link.setForeground(LINK_HOVER); }
            @Override public void mouseExited(MouseEvent event) { link.setForeground(LINK); }
        });
        return link;
    }

    private void editNote(SavedResourceViewData resource) {
        JTextArea area = new JTextArea(resource.getNote(), 6, 40);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        int choice = JOptionPane.showConfirmDialog(this, new JScrollPane(area),
                "Note for " + resource.getTitle(), JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (choice == JOptionPane.OK_OPTION) {
            controller.updateNote(resource.getId(), area.getText());
        }
    }

    private void updateSelectionControls() {
        useAsReferences.setEnabled(!selected.isEmpty());
        selectionCount.setText(selected.isEmpty() ? " " : selected.size() + " selected");
    }

    /** Hands the checked items to Course questions and shows its feedback. */
    private void useSelected() {
        if (handoff == null || selected.isEmpty()) { return; }
        SavedReferenceHandoff.Outcome outcome = handoff.use(List.copyOf(selected.values()));
        referenceStatus.setText(outcome.message.isBlank() ? " " : outcome.message);
    }

    private static String notePreview(String note) {
        if (note.isBlank()) {
            return "No note";
        }
        String oneLine = note.replaceAll("\\s+", " ").strip();
        return oneLine.length() <= NOTE_PREVIEW_LENGTH ? oneLine
                : oneLine.substring(0, NOTE_PREVIEW_LENGTH) + "…";
    }

    /** Canvas titles are untrusted text, so Swing must not render them as HTML. */
    private static JLabel plainLabel(String text) {
        JLabel label = new JLabel(text);
        label.putClientProperty("html.disable", Boolean.TRUE);
        return label;
    }
}