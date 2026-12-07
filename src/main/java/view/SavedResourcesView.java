package view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.font.TextAttribute;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import interface_adapter.saved_resources.SavedReferenceHandoff;
import interface_adapter.saved_resources.SavedResourceViewData;
import interface_adapter.saved_resources.SavedResourcesController;
import interface_adapter.saved_resources.SavedResourcesViewModel;

/**
 * UC4 Saved view: saved links grouped by course, with title search, notes, open, remove,
 * and optional selection of references for Course questions.
 */
public class SavedResourcesView extends JPanel implements PropertyChangeListener {
    private static final int SEARCH_DELAY_MS = 250;
    private static final int NOTE_PREVIEW_LENGTH = 120;
    private static final int SEARCH_COLUMNS = 24;
    private static final int REFERENCE_GAP = 12;
    private static final int LARGE_GAP = 10;
    private static final int MEDIUM_GAP = 8;
    private static final int SMALL_GAP = 6;
    private static final int TINY_GAP = 4;
    private static final int SCROLL_INCREMENT = 16;
    private static final int NOTE_ROWS = 6;
    private static final int NOTE_COLUMNS = 40;
    private static final float HEADER_FONT_GROWTH = 2f;
    private static final String SPACE = " ";
    private static final String HTML_DISABLE = "html.disable";
    private static final Color ERROR = new Color(170, 0, 0);
    private static final Color LINK = new Color(0x0B, 0x5C, 0xAD);
    private static final Color LINK_HOVER = new Color(0x06, 0x3A, 0x70);

    private final SavedResourcesController controller;
    private final SavedResourcesViewModel viewModel;
    private final SavedReferenceHandoff handoff;
    private final JTextField searchField = new JTextField(SEARCH_COLUMNS);
    private final JLabel messageLabel = new JLabel(SPACE);
    private final JPanel resourcesPanel = new JPanel();
    private final Timer searchTimer = new Timer(SEARCH_DELAY_MS, event -> refresh());
    /** Checked items by saved ID, kept in check order and across searches and re-renders. */
    private final Map<String, SavedResourceViewData> selected = new LinkedHashMap<>();
    private final JButton useAsReferences = new JButton("Use as references");
    private final JLabel selectionCount = new JLabel(SPACE);
    private final JLabel referenceStatus = plainLabel(SPACE);

    public SavedResourcesView(SavedResourcesController controller, SavedResourcesViewModel viewModel) {
        this(controller, viewModel, null);
    }

    /**
     * Creates the Saved view.
     *
     * @param controller the saved resources controller
     * @param viewModel the saved resources view model
     * @param handoff receives checked items, or null to hide reference selection
     */
    public SavedResourcesView(SavedResourcesController controller, SavedResourcesViewModel viewModel,
                              SavedReferenceHandoff handoff) {
        this.controller = controller;
        this.viewModel = viewModel;
        this.handoff = handoff;
        viewModel.addListener(this);

        setLayout(new BorderLayout(LARGE_GAP, LARGE_GAP));
        setBorder(BorderFactory.createEmptyBorder(LARGE_GAP, LARGE_GAP, LARGE_GAP, LARGE_GAP));
        add(searchBar(), BorderLayout.NORTH);

        resourcesPanel.setLayout(new BoxLayout(resourcesPanel, BoxLayout.Y_AXIS));
        final JScrollPane scroll = new JScrollPane(resourcesPanel);
        scroll.getVerticalScrollBar().setUnitIncrement(SCROLL_INCREMENT);
        add(scroll, BorderLayout.CENTER);
        render();
    }

    /**
     * Reloads saved resources with the current search text. Call on the Event Dispatch Thread.
     */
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
            @Override
            public void insertUpdate(DocumentEvent e) {
                searchTimer.restart();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                searchTimer.restart();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                searchTimer.restart();
            }
        });
        searchField.addActionListener(event -> {
            searchTimer.stop();
            refresh();
        });
        final JButton clear = new JButton("Clear");
        clear.addActionListener(event -> searchField.setText(""));

        final JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, SMALL_GAP, 0));
        row.add(new JLabel("Search titles:"));
        row.add(searchField);
        row.add(clear);
        if (handoff != null) {
            useAsReferences.setToolTipText("Select saved Pages or PDFs for Course questions.");
            useAsReferences.addActionListener(event -> useSelected());
            row.add(Box.createHorizontalStrut(REFERENCE_GAP));
            row.add(useAsReferences);
            row.add(selectionCount);
        }

        referenceStatus.getAccessibleContext().setAccessibleName("Reference status");
        final JPanel messages = new JPanel();
        messages.setLayout(new BoxLayout(messages, BoxLayout.Y_AXIS));
        messages.add(messageLabel);
        messages.add(referenceStatus);

        final JPanel bar = new JPanel(new BorderLayout(0, SMALL_GAP));
        bar.add(row, BorderLayout.NORTH);
        bar.add(messages, BorderLayout.SOUTH);
        return bar;
    }

    private void render() {
        final SavedResourcesViewModel.State state = viewModel.getState();
        messageLabel.setText(displayMessage(state.getMessage()));
        Color messageColor = ERROR;
        if (state.isSuccessful()) {
            messageColor = UIManager.getColor("Label.foreground");
        }
        messageLabel.setForeground(messageColor);

        // Keep the newest data for items that are still checked.
        for (SavedResourceViewData resource : state.getResources()) {
            selected.computeIfPresent(resource.getId(), (id, old) -> resource);
        }

        resourcesPanel.removeAll();
        for (Map.Entry<String, List<SavedResourceViewData>> group : state.getGroups().entrySet()) {
            resourcesPanel.add(courseHeader(group.getKey(), group.getValue().size()));
            for (SavedResourceViewData resource : group.getValue()) {
                resourcesPanel.add(resourceRow(resource));
                resourcesPanel.add(Box.createVerticalStrut(SMALL_GAP));
            }
        }
        updateSelectionControls();
        resourcesPanel.revalidate();
        resourcesPanel.repaint();
    }

    private static String displayMessage(String message) {
        String text = SPACE;
        if (message != null && !message.isBlank()) {
            text = message;
        }
        return text;
    }

    private static JLabel courseHeader(String courseName, int count) {
        final JLabel header = plainLabel(courseName + " (" + count + ")");
        final Font font = header.getFont();
        header.setFont(font.deriveFont(Font.BOLD, font.getSize2D() + HEADER_FONT_GROWTH));
        header.setBorder(BorderFactory.createEmptyBorder(MEDIUM_GAP, 0, TINY_GAP, 0));
        header.setAlignmentX(LEFT_ALIGNMENT);
        return header;
    }

    private JComponent resourceRow(SavedResourceViewData resource) {
        final JPanel row = new JPanel(new BorderLayout(LARGE_GAP, TINY_GAP));
        row.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Color.LIGHT_GRAY),
            BorderFactory.createEmptyBorder(TINY_GAP, MEDIUM_GAP, TINY_GAP, MEDIUM_GAP)));
        if (handoff != null) {
            row.add(selectionBox(resource), BorderLayout.WEST);
        }
        row.add(informationPanel(resource), BorderLayout.CENTER);
        row.add(actionsPanel(resource), BorderLayout.EAST);
        row.setAlignmentX(LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, row.getPreferredSize().height));
        return row;
    }

    private JCheckBox selectionBox(SavedResourceViewData resource) {
        final JCheckBox pick = new JCheckBox();
        pick.setOpaque(false);
        pick.setSelected(selected.containsKey(resource.getId()));
        pick.getAccessibleContext().setAccessibleName("Select " + resource.getTitle());
        pick.addItemListener(event -> {
            if (pick.isSelected()) {
                selected.put(resource.getId(), resource);
            }
            else {
                selected.remove(resource.getId());
            }
            updateSelectionControls();
        });
        return pick;
    }

    private JComponent informationPanel(SavedResourceViewData resource) {
        final JLabel note = plainLabel(notePreview(resource.getNote()));
        if (resource.getNote().isBlank()) {
            note.setForeground(Color.GRAY);
        }
        else {
            note.setToolTipText(resource.getNote());
        }

        final JPanel information = new JPanel();
        information.setLayout(new BoxLayout(information, BoxLayout.Y_AXIS));
        information.setOpaque(false);
        information.add(titleLink(resource));
        information.add(note);

        final MouseAdapter doubleClickOpens = new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent event) {
                if (SwingUtilities.isLeftMouseButton(event) && event.getClickCount() == 2) {
                    LinkOpener.open(SavedResourcesView.this, resource.getSourceUrl());
                }
            }
        };
        // Labels with tooltips receive their own mouse events, so each part listens.
        information.addMouseListener(doubleClickOpens);
        note.addMouseListener(doubleClickOpens);
        return information;
    }

    private JComponent actionsPanel(SavedResourceViewData resource) {
        final JButton open = new JButton("Open in Canvas");
        open.addActionListener(event -> LinkOpener.open(this, resource.getSourceUrl()));
        open.getAccessibleContext().setAccessibleName("Open " + resource.getTitle());

        final JButton editNote = new JButton(editNoteLabel(resource.getNote()));
        editNote.addActionListener(event -> editNote(resource));
        editNote.getAccessibleContext().setAccessibleName("Edit note for " + resource.getTitle());

        final JButton remove = new JButton("Remove");
        remove.addActionListener(event -> {
            selected.remove(resource.getId());
            updateSelectionControls();
            controller.remove(resource.getId());
        });
        remove.getAccessibleContext().setAccessibleName("Remove " + resource.getTitle());

        final JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, SMALL_GAP, 0));
        actions.setOpaque(false);
        actions.add(open);
        actions.add(editNote);
        actions.add(remove);
        return actions;
    }

    private static String editNoteLabel(String note) {
        String label = "Edit note";
        if (note.isBlank()) {
            label = "Add note";
        }
        return label;
    }

    /**
     * Creates a title that looks like a hyperlink and opens on one click; Tab + Space also work.
     *
     * @param resource the saved resource to link to
     * @return the link button
     */
    private JButton titleLink(SavedResourceViewData resource) {
        final JButton link = new JButton(resource.getTitle());
        // Canvas titles are untrusted text, so Swing must not render them as HTML.
        link.putClientProperty(HTML_DISABLE, Boolean.TRUE);

        final Font bold = link.getFont().deriveFont(Font.BOLD);
        final Map<TextAttribute, Object> attributes = new HashMap<>(bold.getAttributes());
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
        link.setToolTipText(resource.getSourceUrl().toString());
        link.getAccessibleContext().setAccessibleName("Open " + resource.getTitle());

        link.addActionListener(event -> LinkOpener.open(this, resource.getSourceUrl()));
        link.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent event) {
                link.setForeground(LINK_HOVER);
            }

            @Override
            public void mouseExited(MouseEvent event) {
                link.setForeground(LINK);
            }
        });
        return link;
    }

    private void editNote(SavedResourceViewData resource) {
        final JTextArea area = new JTextArea(resource.getNote(), NOTE_ROWS, NOTE_COLUMNS);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        final int choice = JOptionPane.showConfirmDialog(this, new JScrollPane(area),
            "Note for " + resource.getTitle(), JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (choice == JOptionPane.OK_OPTION) {
            controller.updateNote(resource.getId(), area.getText());
        }
    }

    private void updateSelectionControls() {
        useAsReferences.setEnabled(!selected.isEmpty());
        String countText = SPACE;
        if (!selected.isEmpty()) {
            countText = selected.size() + " selected";
        }
        selectionCount.setText(countText);
    }

    /**
     * Hands the checked items to Course questions and shows its feedback.
     */
    private void useSelected() {
        if (handoff != null && !selected.isEmpty()) {
            final SavedReferenceHandoff.Outcome outcome = handoff.use(List.copyOf(selected.values()));
            referenceStatus.setText(displayMessage(outcome.message));
        }
    }

    private static String notePreview(String note) {
        String preview = "No note";
        if (!note.isBlank()) {
            preview = note.replaceAll("\\s+", SPACE).strip();
            if (preview.length() > NOTE_PREVIEW_LENGTH) {
                preview = preview.substring(0, NOTE_PREVIEW_LENGTH) + "...";
            }
        }
        return preview;
    }

    /**
     * Creates a label that never renders its text as HTML, because Canvas titles are untrusted.
     *
     * @param text the label text
     * @return the label
     */
    private static JLabel plainLabel(String text) {
        final JLabel label = new JLabel(text);
        label.putClientProperty(HTML_DISABLE, Boolean.TRUE);
        return label;
    }
}
