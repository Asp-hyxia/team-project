package view;

import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.Point;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Rectangle2D;
import java.io.IOException;
import java.net.URI;
import java.util.function.BiConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.swing.JOptionPane;
import javax.swing.JTextPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultCaret;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

/** A transcript with styled answers and actionable web addresses. */
final class ConversationPane extends JTextPane {
    private static final Object LINK_TARGET = new Object();
    private static final Color LINK_COLOR = new Color(0x1A5FB4);
    private static final Pattern WEB_ADDRESS = Pattern.compile(
            "(?i)\\bhttps?://[^\\s\\p{Z}<>\"`，。！？；：、）】》“”‘’]+");
    private static final Pattern TRAILING_PUNCTUATION = Pattern.compile("[.,!?;:*]+$");
    private final BiConsumer<Component, URI> openLink;

    ConversationPane() {
        this(ConversationPane::openInBrowser);
    }

    ConversationPane(BiConsumer<Component, URI> openLink) {
        this.openLink = openLink;
        setEditable(false);
        setFont(UIManager.getFont("TextArea.font"));
        if (getCaret() instanceof DefaultCaret) {
            ((DefaultCaret) getCaret()).setUpdatePolicy(DefaultCaret.NEVER_UPDATE);
        }
        addLinkActions();
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        return true;
    }

    void append(String text) {
        append(text, SimpleAttributeSet.EMPTY);
    }

    void append(String text, AttributeSet attributes) {
        final StyledDocument document = getStyledDocument();
        try {
            document.insertString(document.getLength(), text, attributes);
        }
        catch (BadLocationException exception) {
            throw new IllegalStateException(exception);
        }
    }

    void appendWithLinks(String text) {
        appendWithLinks(text, SimpleAttributeSet.EMPTY);
    }

    void appendWithLinks(String text, AttributeSet attributes) {
        final StyledDocument document = getStyledDocument();
        final int start = document.getLength();
        append(text, attributes);
        final Matcher matcher = WEB_ADDRESS.matcher(text);
        while (matcher.find()) {
            final String address = webAddress(matcher.group());
            document.setCharacterAttributes(start + matcher.start(), address.length(),
                    linkAttributes(address, attributes), false);
        }
    }

    AttributeSet linkAttributes(String address, AttributeSet attributes) {
        final URI target = webTarget(address);
        if (target == null) {
            return attributes;
        }
        final SimpleAttributeSet link = new SimpleAttributeSet(attributes);
        StyleConstants.setUnderline(link, true);
        StyleConstants.setForeground(link, LINK_COLOR);
        link.addAttribute(LINK_TARGET, target);
        return link;
    }

    void appendMarkdown(String markdown) {
        AnswerMarkdownRenderer.appendTo(this, markdown);
    }

    void appendTable(String html) {
        final MarkdownTablePane table = new MarkdownTablePane(this, html);
        final SimpleAttributeSet attributes = new SimpleAttributeSet();
        StyleConstants.setComponent(attributes, table);
        append(table.transcriptText(), attributes);
    }

    void openWebLink(String address) {
        final URI target = webTarget(address);
        if (target != null) {
            openLink.accept(this, target);
        }
    }

    private static URI webTarget(String address) {
        try {
            final URI target = URI.create(address);
            if (target.getHost() != null && ("https".equalsIgnoreCase(target.getScheme())
                    || "http".equalsIgnoreCase(target.getScheme()))) {
                return target;
            }
        }
        catch (IllegalArgumentException exception) {
            return null;
        }
        return null;
    }

    void truncate(int start) {
        final StyledDocument document = getStyledDocument();
        try {
            document.remove(start, document.getLength() - start);
        }
        catch (BadLocationException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static String webAddress(String match) {
        final String address = TRAILING_PUNCTUATION.matcher(match).replaceFirst("");
        int parentheses = 0;
        int brackets = 0;
        for (int i = 0; i < address.length(); i++) {
            switch (address.charAt(i)) {
                case '(': parentheses++; break;
                case ')': parentheses--; break;
                case '[': brackets++; break;
                case ']': brackets--; break;
                default: break;
            }
        }
        int end = address.length();
        while (end > 0) {
            final char last = address.charAt(end - 1);
            if (last == ')' && parentheses < 0) {
                parentheses++;
            }
            else if (last == ']' && brackets < 0) {
                brackets++;
            }
            else {
                break;
            }
            end--;
        }
        return address.substring(0, end);
    }

    private void addLinkActions() {
        final MouseAdapter links = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent event) {
                setCursor(Cursor.getPredefinedCursor(linkAt(event.getPoint()) == null
                        ? Cursor.TEXT_CURSOR : Cursor.HAND_CURSOR));
            }

            @Override
            public void mouseClicked(MouseEvent event) {
                if (SwingUtilities.isLeftMouseButton(event) && event.getClickCount() == 1
                        && getSelectionStart() == getSelectionEnd()) {
                    final URI target = linkAt(event.getPoint());
                    if (target != null) {
                        openLink.accept(ConversationPane.this, target);
                    }
                }
            }
        };
        addMouseListener(links);
        addMouseMotionListener(links);
    }

    private URI linkAt(Point point) {
        final int nearest = viewToModel2D(point);
        final URI target = linkAt(point, nearest);
        return target != null ? target : linkAt(point, nearest - 1);
    }

    private URI linkAt(Point point, int offset) {
        final StyledDocument document = getStyledDocument();
        if (offset < 0 || offset >= document.getLength()) {
            return null;
        }
        final AttributeSet attributes = document.getCharacterElement(offset).getAttributes();
        final Object target = attributes.getAttribute(LINK_TARGET);
        if (target == null) {
            return null;
        }
        try {
            final Rectangle2D character = modelToView2D(offset);
            if (character == null) {
                return null;
            }
            final double width = getFontMetrics(document.getFont(attributes)).stringWidth(document.getText(offset, 1));
            return point.x >= character.getX() && point.x < character.getX() + width
                    && point.y >= character.getY() && point.y < character.getMaxY() ? (URI) target : null;
        }
        catch (BadLocationException exception) {
            return null;
        }
    }

    private static void openInBrowser(Component parent, URI target) {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(target);
                return;
            }
        }
        catch (IOException | RuntimeException exception) {
            // Keep the address visible if the default browser cannot be opened.
        }
        JOptionPane.showMessageDialog(parent, "Could not open the browser. Copy the link from the conversation.",
                "Open link", JOptionPane.WARNING_MESSAGE);
    }
}
