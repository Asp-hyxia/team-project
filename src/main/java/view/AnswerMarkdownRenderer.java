package view;

import java.awt.Color;
import java.awt.Font;
import java.util.List;

import javax.swing.text.AttributeSet;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;

import org.commonmark.Extension;
import org.commonmark.ext.gfm.tables.TableBlock;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.node.AbstractVisitor;
import org.commonmark.node.BlockQuote;
import org.commonmark.node.BulletList;
import org.commonmark.node.Code;
import org.commonmark.node.CustomBlock;
import org.commonmark.node.Document;
import org.commonmark.node.Emphasis;
import org.commonmark.node.FencedCodeBlock;
import org.commonmark.node.HardLineBreak;
import org.commonmark.node.Heading;
import org.commonmark.node.HtmlBlock;
import org.commonmark.node.HtmlInline;
import org.commonmark.node.Image;
import org.commonmark.node.IndentedCodeBlock;
import org.commonmark.node.Link;
import org.commonmark.node.Node;
import org.commonmark.node.OrderedList;
import org.commonmark.node.SoftLineBreak;
import org.commonmark.node.StrongEmphasis;
import org.commonmark.node.Text;
import org.commonmark.node.ThematicBreak;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;

/** Renders Markdown into the Swing transcript without loading remote images. */
final class AnswerMarkdownRenderer extends AbstractVisitor {
    private static final List<Extension> EXTENSIONS = List.of(TablesExtension.create());
    private static final Parser PARSER = Parser.builder().extensions(EXTENSIONS).build();
    private static final HtmlRenderer TABLE_HTML = HtmlRenderer.builder().extensions(EXTENSIONS)
            .escapeHtml(true).sanitizeUrls(true).build();

    private final ConversationPane pane;
    private AttributeSet style = SimpleAttributeSet.EMPTY;
    private boolean autoLink = true;
    private int listDepth;

    private AnswerMarkdownRenderer(ConversationPane pane) {
        this.pane = pane;
    }

    static void appendTo(ConversationPane pane, String markdown) {
        PARSER.parse(markdown).accept(new AnswerMarkdownRenderer(pane));
    }

    @Override
    public void visit(Document document) {
        visitBlocks(document, "\n\n", "");
    }

    @Override
    public void visit(Text text) {
        if (autoLink) {
            pane.appendWithLinks(text.getLiteral(), style);
        }
        else {
            pane.append(text.getLiteral(), style);
        }
    }

    @Override
    public void visit(Heading heading) {
        final SimpleAttributeSet headingStyle = new SimpleAttributeSet(style);
        StyleConstants.setBold(headingStyle, true);
        StyleConstants.setFontSize(headingStyle, pane.getFont().getSize() + (7 - heading.getLevel()) * 2);
        visitStyled(heading, headingStyle);
    }

    @Override
    public void visit(StrongEmphasis emphasis) {
        final SimpleAttributeSet bold = new SimpleAttributeSet(style);
        StyleConstants.setBold(bold, true);
        visitStyled(emphasis, bold);
    }

    @Override
    public void visit(Emphasis emphasis) {
        final SimpleAttributeSet italic = new SimpleAttributeSet(style);
        StyleConstants.setItalic(italic, true);
        visitStyled(emphasis, italic);
    }

    @Override
    public void visit(BlockQuote quote) {
        visitBlocks(quote, "\n\n", "│ ");
    }

    @Override
    public void visit(CustomBlock block) {
        if (block instanceof TableBlock) {
            pane.appendTable(TABLE_HTML.render(block));
        }
        else {
            visitChildren(block);
        }
    }

    @Override
    public void visit(BulletList list) {
        visitList(list, null);
    }

    @Override
    public void visit(OrderedList list) {
        visitList(list, list.getMarkerStartNumber());
    }

    @Override
    public void visit(Code code) {
        pane.append(code.getLiteral(), codeStyle());
    }

    @Override
    public void visit(FencedCodeBlock code) {
        appendCodeBlock(code.getLiteral());
    }

    @Override
    public void visit(IndentedCodeBlock code) {
        appendCodeBlock(code.getLiteral());
    }

    @Override
    public void visit(Link link) {
        visitLabel(link, pane.linkAttributes(link.getDestination(), style));
    }

    @Override
    public void visit(Image image) {
        visitLabel(image, style);
    }

    @Override
    public void visit(HtmlInline html) {
        pane.append(html.getLiteral(), style);
    }

    @Override
    public void visit(HtmlBlock html) {
        pane.append(html.getLiteral(), style);
    }

    @Override
    public void visit(SoftLineBreak lineBreak) {
        pane.append("\n", style);
    }

    @Override
    public void visit(HardLineBreak lineBreak) {
        pane.append("\n", style);
    }

    @Override
    public void visit(ThematicBreak rule) {
        pane.append("────────", style);
    }

    private void visitBlocks(Node parent, String separator, String prefix) {
        for (Node block = parent.getFirstChild(); block != null; block = block.getNext()) {
            if (block != parent.getFirstChild()) {
                pane.append(separator);
            }
            if (!prefix.isEmpty()) {
                pane.append(prefix, style);
            }
            block.accept(this);
        }
    }

    private void visitList(Node list, Integer number) {
        final String indent = "  ".repeat(listDepth);
        listDepth++;
        for (Node item = list.getFirstChild(); item != null; item = item.getNext()) {
            if (item != list.getFirstChild()) {
                pane.append("\n");
            }
            final String marker = number == null ? "• " : number++ + ". ";
            pane.append(indent + marker, style);
            visitBlocks(item, "\n", "");
        }
        listDepth--;
    }

    private void visitStyled(Node node, AttributeSet newStyle) {
        final AttributeSet previous = style;
        style = newStyle;
        visitChildren(node);
        style = previous;
    }

    private void visitLabel(Node node, AttributeSet labelStyle) {
        final boolean previous = autoLink;
        autoLink = false;
        visitStyled(node, labelStyle);
        autoLink = previous;
    }

    private void appendCodeBlock(String text) {
        final String code = text.endsWith("\n") ? text.substring(0, text.length() - 1) : text;
        pane.append(code, codeStyle());
    }

    private AttributeSet codeStyle() {
        final SimpleAttributeSet codeStyle = new SimpleAttributeSet(style);
        StyleConstants.setFontFamily(codeStyle, Font.MONOSPACED);
        final Color background = pane.getBackground();
        final Color foreground = pane.getForeground();
        StyleConstants.setBackground(codeStyle, new Color(
                (background.getRed() * 15 + foreground.getRed()) / 16,
                (background.getGreen() * 15 + foreground.getGreen()) / 16,
                (background.getBlue() * 15 + foreground.getBlue()) / 16));
        return codeStyle;
    }
}
