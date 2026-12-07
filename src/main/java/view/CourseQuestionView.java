package view;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BiConsumer;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;

import interface_adapter.course_question.CourseQuestionController;
import interface_adapter.course_question.CourseQuestionViewModel;

public final class CourseQuestionView extends JPanel {
    private static final int ANSWER_REFRESH_MS = 50;
    /** Marks transcript text that belongs to a citation. */
    private static final Object CITATION = new Object();
    private static final java.util.regex.Pattern MODULE_POSITION =
            java.util.regex.Pattern.compile("^Modules / (.+ #[0-9]+) @([0-9]{1,9})(?: / .*)?$");

    private final JTextArea question = new JTextArea(3, 45);
    private final ConversationPane result = new ConversationPane();
    private final JButton send = new JButton("Send");
    private final JPanel references = new JPanel();
    private final JTextField referenceSearch = new JTextField();
    private final JLabel noReferenceMatches = new JLabel("No matching titles.");
    private final JLabel referenceUsage = new JLabel();
    private final Map<String, List<JCheckBox>> selections = new LinkedHashMap<>();
    private final CourseQuestionViewModel model;
    private final CourseQuestionController controller;
    private final BiConsumer<String, String> saveCitation;
    private final long courseId;
    private final Timer answerUpdates;
    private List<CourseQuestionViewModel.PageOption> displayedPages = List.of();
    private boolean hasTurns;
    private int answerStart = -1;
    private boolean showingAnswer;
    private boolean catalogLoading;
    private boolean catalogQueued;
    private boolean inputsEnabled;

    public CourseQuestionView(CourseQuestionController controller, CourseQuestionViewModel model,
            long courseId, String title) {
        this(controller, model, courseId, title, null);
    }

    public CourseQuestionView(CourseQuestionController controller, CourseQuestionViewModel model,
            long courseId, String title, BiConsumer<String, String> saveCitation) {
        super(new BorderLayout(12, 12));
        this.model = model;
        this.controller = controller;
        this.courseId = courseId;
        this.saveCitation = saveCitation;
        answerUpdates = new Timer(ANSWER_REFRESH_MS, event -> flushAnswerDelta());
        setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        final JLabel heading = new JLabel(title);
        heading.setFont(heading.getFont().deriveFont(20f));
        add(heading, BorderLayout.NORTH);

        references.setLayout(new BoxLayout(references, BoxLayout.Y_AXIS));
        final JScrollPane referencePane = new JScrollPane(references);
        referencePane.setBorder(BorderFactory.createTitledBorder("Page and PDF references"));
        final JPanel referenceArea = new JPanel(new BorderLayout(0, 4));
        final JLabel searchLabel = new JLabel("Search titles");
        searchLabel.setLabelFor(referenceSearch);
        final JPanel search = new JPanel(new BorderLayout(6, 4));
        search.add(searchLabel, BorderLayout.WEST);
        search.add(referenceSearch, BorderLayout.CENTER);
        search.add(noReferenceMatches, BorderLayout.SOUTH);
        referenceArea.add(search, BorderLayout.NORTH);
        referenceArea.add(referencePane, BorderLayout.CENTER);
        referenceUsage.getAccessibleContext().setAccessibleName("Reference usage");
        referenceArea.add(referenceUsage, BorderLayout.SOUTH);
        referenceArea.setPreferredSize(new Dimension(285, 0));
        noReferenceMatches.setVisible(false);
        referenceSearch.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent event) {
                filterReferences();
            }
            @Override public void removeUpdate(DocumentEvent event) {
                filterReferences();
            }
            @Override public void changedUpdate(DocumentEvent event) {
                filterReferences();
            }
        });

        final JScrollPane answerPane = new JScrollPane(result);
        result.addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent event) {
                showCitationMenu(event);
            }
            @Override public void mouseReleased(MouseEvent event) {
                showCitationMenu(event);
            }
        });
        answerPane.setBorder(BorderFactory.createTitledBorder("Conversation"));
        final JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, referenceArea, answerPane);
        split.setResizeWeight(0.25);
        add(split, BorderLayout.CENTER);

        final JPanel composer = new JPanel(new BorderLayout(8, 0));
        question.setLineWrap(true);
        question.setWrapStyleWord(true);
        question.getAccessibleContext().setAccessibleName("Course question");
        final JScrollPane questionPane = new JScrollPane(question);
        questionPane.setBorder(BorderFactory.createTitledBorder("Question"));
        composer.add(questionPane, BorderLayout.CENTER);
        composer.add(send, BorderLayout.EAST);
        add(composer, BorderLayout.SOUTH);

        send.addActionListener(event -> {
            final List<String> selectedIds = selectedReferenceIds();
            final String submittedQuestion = question.getText();
            question.setText("");
            setInputsEnabled(false);
            startTurn(submittedQuestion);
            answerUpdates.start();
            controller.ask(courseId, submittedQuestion, selectedIds);
        });
        model.addListener(event -> {
            final var state = (CourseQuestionViewModel.State) event.getNewValue();
            SwingUtilities.invokeLater(() -> render(state));
        });
        render(model.getState());
        refreshCatalog();
    }

    public void refreshCatalog() {
        if (catalogLoading || answerStart >= 0) {
            catalogQueued = true;
            return;
        }
        catalogLoading = true;
        setInputsEnabled(false);
        controller.loadCatalog(courseId);
    }

    /** Applies saved references to this course's current question on the Swing event dispatch thread. */
    public CourseQuestionViewModel.SavedSelection selectSavedReferences(
            List<CourseQuestionViewModel.SavedReference> saved) {
        if (catalogLoading || answerStart >= 0) {
            return new CourseQuestionViewModel.SavedSelection(List.of(),
                    "Wait for Course questions to finish loading or answering, then try again.");
        }
        final var result = controller.selectSavedReferences(courseId, selectedReferenceIds(), saved);
        for (String id : result.referenceIds) {
            selections.get(id).get(0).setSelected(true);
        }
        if (!result.referenceIds.isEmpty()) {
            referenceSearch.setText("");
        }
        return result;
    }

    @Override
    public void removeNotify() {
        answerUpdates.stop();
        super.removeNotify();
    }

    private void startTurn(String submittedQuestion) {
        if (hasTurns) {
            result.append("\n\n");
        }
        else {
            result.setText("");
        }
        if (!submittedQuestion.isBlank()) {
            result.appendWithLinks("You\n" + submittedQuestion.strip() + "\n\nAssistant\n");
        }
        answerStart = result.getDocument().getLength();
        result.append("Reading Page and PDF references and generating an answer...");
        result.setCaretPosition(answerStart);
        hasTurns = true;
    }

    private void flushAnswerDelta() {
        final String delta = model.drainAnswerDelta();
        if (delta.isEmpty()) {
            return;
        }
        if (!showingAnswer) {
            result.truncate(answerStart);
            showingAnswer = true;
        }
        result.append(delta);
    }

    private void render(CourseQuestionViewModel.State state) {
        catalogLoading = false;
        answerUpdates.stop();
        model.drainAnswerDelta();
        if (!displayedPages.equals(state.pages)) {
            rebuildReferences(state.pages);
        }
        renderConversation(state);
        setInputsEnabled(!state.pages.isEmpty());
        if (catalogQueued) {
            catalogQueued = false;
            refreshCatalog();
        }
    }

    private void rebuildReferences(List<CourseQuestionViewModel.PageOption> pages) {
        references.removeAll();
        final var previous = new LinkedHashMap<>(selections);
        final Map<String, JPanel> groups = new LinkedHashMap<>();
        final Map<Integer, String> orderedModules = orderedModuleLocations(pages);
        selections.clear();
        for (CourseQuestionViewModel.PageOption page : pages) {
            final List<JCheckBox> old = previous.get(page.id);
            final boolean selected = old != null && old.get(0).isSelected();
            selections.put(page.id, addReferenceOptions(page, selected, groups, orderedModules));
        }
        displayedPages = pages;
        filterReferences();
    }

    private static Map<Integer, String> orderedModuleLocations(List<CourseQuestionViewModel.PageOption> pages) {
        final Map<Integer, String> orderedModules = new TreeMap<>();
        for (CourseQuestionViewModel.PageOption page : pages) {
            for (String location : page.locations) {
                final var match = MODULE_POSITION.matcher(location);
                if (match.matches()) {
                    orderedModules.putIfAbsent(Integer.parseInt(match.group(2)),
                            "Modules / " + match.group(1) + " @" + match.group(2));
                }
            }
        }
        return orderedModules;
    }

    private List<JCheckBox> addReferenceOptions(CourseQuestionViewModel.PageOption page, boolean selected,
            Map<String, JPanel> groups, Map<Integer, String> orderedModules) {
        final List<JCheckBox> boxes = new ArrayList<>();
        final List<String> locations = page.locations.isEmpty() ? List.of("") : page.locations;
        for (String location : new LinkedHashSet<>(locations)) {
            final JCheckBox box = new JCheckBox(page.title, selected);
            box.putClientProperty("html.disable", Boolean.TRUE);
            box.setToolTipText(page.locations.isEmpty() ? null
                    : String.join(" | ", page.locations).replaceAll(" #[0-9]+(?: @[0-9]+)?", ""));
            if (location.startsWith("Modules / ") && !groups.containsKey(" / Modules")) {
                orderedModules.values().forEach(module -> referenceGroup(module, groups));
            }
            referenceGroup(location, groups).add(box);
            boxes.add(box);
            box.addItemListener(event -> {
                boxes.forEach(peer -> {
                    if (peer.isSelected() != box.isSelected()) {
                        peer.setSelected(box.isSelected());
                    }
                });
                updateReferenceUsage();
            });
        }
        return boxes;
    }

    private void renderConversation(CourseQuestionViewModel.State state) {
        if (answerStart >= 0) {
            result.truncate(answerStart);
            if (state.citations.isEmpty()) {
                result.appendWithLinks(state.result);
            }
            else {
                result.appendMarkdown(state.result);
                appendCitations(state.citations);
            }
            answerStart = -1;
            showingAnswer = false;
        }
        else if (!hasTurns) {
            result.setText(state.result);
            result.setCaretPosition(0);
        }
    }

    private void filterReferences() {
        final String query = referenceSearch.getText().strip().toLowerCase(Locale.ROOT);
        final boolean found = showMatchingTitles(references, query);
        noReferenceMatches.setVisible(!query.isEmpty() && !found);
        references.revalidate();
        references.repaint();
    }

    private static boolean showMatchingTitles(JPanel group, String query) {
        boolean found = false;
        for (Component component : group.getComponents()) {
            final boolean matches = component instanceof JCheckBox
                    ? ((JCheckBox) component).getText().toLowerCase(Locale.ROOT).contains(query)
                    : showMatchingTitles((JPanel) component, query);
            component.setVisible(matches);
            found |= matches;
        }
        return found;
    }

    private void appendCitations(List<CourseQuestionViewModel.Citation> citations) {
        result.append("\n\nSources:");
        for (var citation : citations) {
            final var source = new SimpleAttributeSet();
            source.addAttribute(CITATION, citation);
            result.append("\n");
            result.append(citation.title, source);
            result.append("\n");
            result.appendWithLinks(citation.url, source);
            if (saveCitation != null) {
                final JButton save = new JButton("Save");
                save.getAccessibleContext().setAccessibleName("Save " + citation.title);
                save.addActionListener(event -> saveCitation.accept(citation.title, citation.url));
                final var attributes = new SimpleAttributeSet();
                StyleConstants.setComponent(attributes, save);
                result.append(" ", attributes);
            }
        }
    }

    private void showCitationMenu(MouseEvent event) {
        if (!event.isPopupTrigger()) {
            return;
        }
        final JPopupMenu menu = citationMenu(result.viewToModel2D(event.getPoint()));
        if (menu != null) {
            menu.show(result, event.getX(), event.getY());
        }
    }

    /** Returns the context menu for the citation at this transcript offset, or null. */
    JPopupMenu citationMenu(int offset) {
        final var document = result.getStyledDocument();
        if (offset < 0 || offset >= document.getLength()) {
            return null;
        }
        final Object value = document.getCharacterElement(offset).getAttributes().getAttribute(CITATION);
        if (!(value instanceof CourseQuestionViewModel.Citation)) {
            return null;
        }
        final var citation = (CourseQuestionViewModel.Citation) value;
        final JPopupMenu menu = new JPopupMenu();
        final JMenuItem open = new JMenuItem("Open link");
        open.addActionListener(choice -> result.openWebLink(citation.url));
        menu.add(open);
        if (saveCitation != null) {
            final JMenuItem save = new JMenuItem("Save to Saved");
            save.addActionListener(choice -> saveCitation.accept(citation.title, citation.url));
            menu.add(save);
        }
        return menu;
    }

    private JPanel referenceGroup(String location, Map<String, JPanel> groups) {
        JPanel parent = references;
        String key = "";
        for (String part : location.split(" / ")) {
            if (part.isBlank()) {
                continue;
            }
            key += " / " + part;
            JPanel group = groups.get(key);
            if (group == null) {
                group = new JPanel();
                group.setLayout(new BoxLayout(group, BoxLayout.Y_AXIS));
                group.setAlignmentX(LEFT_ALIGNMENT);
                group.setBorder(BorderFactory.createTitledBorder(part.replaceFirst(" #[0-9]+(?: @[0-9]+)?$", "")));
                parent.add(group);
                groups.put(key, group);
            }
            parent = group;
        }
        return parent;
    }

    private void setInputsEnabled(boolean enabled) {
        inputsEnabled = enabled;
        question.setEnabled(enabled);
        selections.values().forEach(boxes -> boxes.forEach(box -> box.setEnabled(enabled)));
        updateReferenceUsage();
    }

    private List<String> selectedReferenceIds() {
        final List<String> ids = new ArrayList<>();
        selections.forEach((id, boxes) -> {
            if (boxes.get(0).isSelected()) {
                ids.add(id);
            }
        });
        return ids;
    }

    private void updateReferenceUsage() {
        final int count = controller.referenceCount(courseId, selectedReferenceIds());
        final int limit = controller.referenceLimit();
        final int defaults = controller.referenceCount(courseId, List.of());
        String label = count + " / " + limit + " references";
        if (defaults > 0) {
            label += " (" + defaults + (defaults == 1 ? " default)" : " defaults)");
        }
        if (count > limit) {
            label += ". Deselect " + (count - limit) + " to send.";
        }
        referenceUsage.setText(label);
        send.setEnabled(inputsEnabled && count <= limit);
    }
}
