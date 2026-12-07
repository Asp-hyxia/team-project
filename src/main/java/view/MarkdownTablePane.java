package view;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.stream.Collectors;

import javax.swing.JEditorPane;
import javax.swing.event.HyperlinkEvent;
import javax.swing.text.View;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.StyleSheet;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.TextNode;
import org.jsoup.safety.Cleaner;
import org.jsoup.safety.Safelist;

/** An inline Swing table whose rows wrap at the current transcript width. */
final class MarkdownTablePane extends JEditorPane {
    private static final Safelist TABLE_TAGS = Safelist.none()
            .addTags("table", "thead", "tbody", "tr", "th", "td", "strong", "em", "code", "a", "br")
            .addAttributes("td", "align").addAttributes("th", "align")
            .addAttributes("a", "href").addProtocols("a", "href", "http", "https");
    private static final int DEFAULT_WIDTH = 480;
    private final ConversationPane transcript;
    private final String transcriptText;
    private final ComponentAdapter transcriptResize = new ComponentAdapter() {
        @Override
        public void componentResized(ComponentEvent event) {
            revalidate();
            repaint();
        }
    };
    private Dimension measuredSize;

    MarkdownTablePane(ConversationPane transcript, String html) {
        this.transcript = transcript;
        final var markup = Jsoup.parseBodyFragment(html);
        markup.select("img").forEach(image -> image.replaceWith(new TextNode(image.attr("alt"))));
        final var safeMarkup = new Cleaner(TABLE_TAGS).clean(markup);
        final Element table = safeMarkup.expectFirst("table");
        table.attr("width", "100%").attr("border", "1").attr("cellspacing", "0").attr("cellpadding", "5");
        final var headings = table.select("th");
        if (headings.size() == 2) {
            headings.get(0).attr("width", "24%");
        }

        // Keep a plain version in the parent document in one Swing character element.
        final String text = table.select("tr").stream()
                .map(row -> row.children().stream().map(Element::text).collect(Collectors.joining("\t")))
                .collect(Collectors.joining("\u2028"));
        transcriptText = text.isEmpty() ? "\ufffc" : text;

        final HTMLEditorKit editor = new HTMLEditorKit();
        final StyleSheet styles = new StyleSheet();
        styles.addStyleSheet(editor.getStyleSheet());
        styles.addRule("body { margin: 0; color: " + hex(transcript.getForeground()) + "; }");
        final Color background = transcript.getBackground();
        final Color textColor = transcript.getForeground();
        final Color header = new Color((7 * background.getRed() + textColor.getRed()) / 8,
                (7 * background.getGreen() + textColor.getGreen()) / 8,
                (7 * background.getBlue() + textColor.getBlue()) / 8);
        styles.addRule("th { background-color: " + hex(header) + "; text-align: left; }");
        styles.addRule("a { color: #1a5fb4; }");
        editor.setStyleSheet(styles);
        setEditorKit(editor);
        putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
        setFont(transcript.getFont());
        setBorder(null);
        setOpaque(false);
        setEditable(false);
        setText(safeMarkup.outerHtml());
        setCaretPosition(0);
        getAccessibleContext().setAccessibleName("Answer table");
        addHyperlinkListener(event -> {
            if (event.getEventType() == HyperlinkEvent.EventType.ACTIVATED && event.getDescription() != null) {
                transcript.openWebLink(event.getDescription());
            }
        });
    }

    String transcriptText() {
        return transcriptText;
    }

    @Override
    public void addNotify() {
        super.addNotify();
        transcript.addComponentListener(transcriptResize);
    }

    @Override
    public void removeNotify() {
        transcript.removeComponentListener(transcriptResize);
        super.removeNotify();
    }

    @Override
    public Dimension getPreferredSize() {
        final Insets insets = transcript.getInsets();
        final int available = transcript.getWidth() - insets.left - insets.right;
        final int width = available > 0 ? available : DEFAULT_WIDTH;
        if (measuredSize == null || measuredSize.width != width) {
            final View document = getUI().getRootView(this);
            document.setSize(width, Short.MAX_VALUE);
            final int height = (int) Math.ceil(document.getPreferredSpan(View.Y_AXIS));
            measuredSize = new Dimension(width, height);
        }
        return new Dimension(measuredSize);
    }

    @Override
    public Dimension getMinimumSize() {
        return new Dimension(0, getPreferredSize().height);
    }

    @Override
    public Dimension getMaximumSize() {
        return getPreferredSize();
    }

    private static String hex(Color color) {
        return String.format("#%02x%02x%02x", color.getRed(), color.getGreen(), color.getBlue());
    }
}
