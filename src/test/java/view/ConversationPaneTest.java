package view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Font;
import java.awt.event.MouseEvent;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;

import javax.swing.SwingUtilities;
import javax.swing.event.HyperlinkEvent;
import javax.swing.text.BadLocationException;
import javax.swing.text.StyleConstants;

import org.junit.jupiter.api.Test;

class ConversationPaneTest {
    @Test
    void laysOutMarkdownTablesAndWrapsLongChineseCells() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            final ConversationPane pane = new ConversationPane();
            pane.setSize(700, 420);
            final String content = "考试分为个人与小组两部分，先完成个人答案，再与组员讨论。"
                    + "复习范围包括课程前三周的内容、课后练习和课堂里给出的例子。";
            pane.appendMarkdown("复习信息\n\n| 项目 | 内容 |\n| --- | --- |\n| 考试形式 | " + content + " |"
                    + "\n\n表格后还有说明。");
            final String text = documentText(pane);
            final int offset = text.indexOf("项目\t内容");
            assertTrue(offset >= 0, text);
            assertTrue(text.contains(content));
            assertFalse(text.contains("| --- |"));
            final var table = (MarkdownTablePane) StyleConstants.getComponent(pane.getStyledDocument()
                    .getCharacterElement(offset).getAttributes());
            final String html = table.getText();
            assertTrue(html.contains("<table"));
            assertTrue(html.contains("<th"));
            assertTrue(html.contains("<td"));
            final int wideHeight = table.getPreferredSize().height;
            pane.setSize(360, 420);
            assertTrue(table.getPreferredSize().height > wideHeight);

            final BufferedImage frame = new BufferedImage(360, 420, BufferedImage.TYPE_INT_RGB);
            final var graphics = frame.createGraphics();
            try {
                pane.paint(graphics);
            }
            finally {
                graphics.dispose();
            }
            assertTrue(table.getParent() != null);
            assertTrue(table.getWidth() <= pane.getWidth());
            assertTrue(table.getHeight() > 0);
            assertTrue(text.endsWith("表格后还有说明。"));
        });
    }

    @Test
    void keepsSafeTableLinksAndDisplaysRemoteImagesAsAltText() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            final List<URI> opened = new ArrayList<>();
            final ConversationPane pane = new ConversationPane((parent, address) -> opened.add(address));
            pane.appendMarkdown("| Source | Notes |\n| --- | --- |\n"
                    + "| [Canvas](https://example.edu/page) | ![Diagram](https://example.edu/image.png) |\n"
                    + "| [Local file](file:///tmp/example) | Normal **bold** text |");
            final var table = (MarkdownTablePane) StyleConstants.getComponent(pane.getStyledDocument()
                    .getCharacterElement(0).getAttributes());
            final String html = table.getText();
            assertTrue(html.contains("Diagram"));
            assertTrue(html.contains("https://example.edu/page"));
            assertFalse(html.contains("image.png"));
            assertFalse(html.contains("file:///tmp/example"));
            table.fireHyperlinkUpdate(new HyperlinkEvent(table, HyperlinkEvent.EventType.ACTIVATED,
                    null, "https://example.edu/page"));
            assertEquals(List.of(URI.create("https://example.edu/page")), opened);
        });
    }

    @Test
    void formatsMarkdownBlocksAndInlineStylesInTheTranscript() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            final ConversationPane pane = new ConversationPane();
            pane.appendMarkdown("# Review\n\n**Important** and *optional*.\n\n"
                    + "3. First step\n   - Nested item\n4. Second step\n\n"
                    + "> Quoted note\n\n~~~java\n    int count = 1;\n~~~\n\n"
                    + "Use `https://example.edu/literal` literally.");

            final String actual = documentText(pane);
            assertEquals("Review\n\nImportant and optional.\n\n"
                    + "3. First step\n  • Nested item\n4. Second step\n\n"
                    + "│ Quoted note\n\n    int count = 1;\n\n"
                    + "Use https://example.edu/literal literally.", actual);
            final var document = pane.getStyledDocument();
            final var heading = document.getCharacterElement(0).getAttributes();
            assertTrue(StyleConstants.isBold(heading));
            assertTrue(StyleConstants.getFontSize(heading) > pane.getFont().getSize());
            assertTrue(StyleConstants.isBold(document.getCharacterElement(actual.indexOf("Important")).getAttributes()));
            assertTrue(StyleConstants.isItalic(document.getCharacterElement(actual.indexOf("optional")).getAttributes()));
            final var code = document.getCharacterElement(actual.indexOf("int count")).getAttributes();
            assertEquals(Font.MONOSPACED, StyleConstants.getFontFamily(code));
            final var literalUrl = document.getCharacterElement(actual.indexOf("https://")).getAttributes();
            assertEquals(Font.MONOSPACED, StyleConstants.getFontFamily(literalUrl));
            assertFalse(StyleConstants.isUnderline(literalUrl));
        });
    }

    @Test
    void opensTheMarkdownLinkDestinationAndKeepsOtherMarkupInert() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            final List<URI> opened = new ArrayList<>();
            final ConversationPane pane = new ConversationPane((parent, address) -> opened.add(address));
            pane.setSize(900, 230);
            final String destination = "https://example.edu/wiki/Week_(1)";
            pane.appendMarkdown("## [**Course page**](" + destination + ")\n\n"
                    + "[Local file](file:///tmp/test)\n\n"
                    + "![Picture](https://example.edu/image.png)\n\n"
                    + "<img src=\"https://example.edu/pixel.png\">");

            final String text = documentText(pane);
            assertTrue(text.contains("Course page\n\nLocal file\n\nPicture"));
            assertTrue(text.contains("<img src=\"https://example.edu/pixel.png\">"));
            assertFalse(text.contains(destination));
            clickCharacter(pane, text.indexOf("Course page") + 2);
            clickCharacter(pane, text.indexOf("Local file") + 1);
            clickCharacter(pane, text.indexOf("Picture") + 1);
            clickCharacter(pane, text.indexOf("https://example.edu/pixel.png") + 1);
            assertEquals(List.of(URI.create(destination)), opened);
        });
    }

    @Test
    void sendsOnlyTheClickedWebAddressToTheBrowserOpener() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            final List<URI> opened = new ArrayList<>();
            final ConversationPane pane = new ConversationPane((parent, address) -> opened.add(address));
            pane.setSize(900, 200);
            final String address = "https://example.edu/Page_(course)?item=1#milestone";
            final String expected = "See [the Page](" + address + ").\nAlso shown: file:///tmp/test";
            pane.appendWithLinks(expected);
            final String text = documentText(pane);
            assertEquals(expected, text);

            final int start = text.indexOf(address);
            assertTrue(StyleConstants.isUnderline(pane.getStyledDocument()
                    .getCharacterElement(start).getAttributes()));
            assertFalse(StyleConstants.isUnderline(pane.getStyledDocument()
                    .getCharacterElement(start + address.length()).getAttributes()));
            final int fileOffset = text.indexOf("file:");
            clickCharacter(pane, fileOffset);
            clickCharacter(pane, start + address.length());
            clickCharacter(pane, start + 7);

            assertEquals(List.of(URI.create(address)), opened);
        });
    }

    private static String documentText(ConversationPane pane) {
        final var document = pane.getDocument();
        try {
            return document.getText(0, document.getLength());
        }
        catch (BadLocationException exception) {
            throw new AssertionError(exception);
        }
    }

    private static void clickCharacter(ConversationPane pane, int offset) {
        try {
            final Rectangle2D character = pane.modelToView2D(offset);
            pane.dispatchEvent(new MouseEvent(pane, MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(), 0,
                    (int) Math.ceil(character.getX()) + 1, (int) character.getCenterY(), 1, false, MouseEvent.BUTTON1));
        }
        catch (BadLocationException exception) {
            throw new AssertionError(exception);
        }
    }
}
