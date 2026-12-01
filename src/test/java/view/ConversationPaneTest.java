package view;

import java.awt.event.MouseEvent;
import java.awt.Font;
import java.awt.geom.Rectangle2D;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import javax.swing.SwingUtilities;
import javax.swing.text.BadLocationException;
import javax.swing.text.StyleConstants;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConversationPaneTest {
    @Test
    void formatsMarkdownBlocksAndInlineStylesInTheTranscript() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            ConversationPane pane = new ConversationPane();
            pane.appendMarkdown("# Review\n\n**Important** and *optional*.\n\n"
                    + "3. First step\n   - Nested item\n4. Second step\n\n"
                    + "> Quoted note\n\n~~~java\n    int count = 1;\n~~~\n\n"
                    + "Use `https://example.edu/literal` literally.");

            String actual = pane.getText();
            assertEquals("Review\n\nImportant and optional.\n\n"
                    + "3. First step\n  • Nested item\n4. Second step\n\n"
                    + "│ Quoted note\n\n    int count = 1;\n\n"
                    + "Use https://example.edu/literal literally.", actual);
            var document = pane.getStyledDocument();
            var heading = document.getCharacterElement(0).getAttributes();
            assertTrue(StyleConstants.isBold(heading));
            assertTrue(StyleConstants.getFontSize(heading) > pane.getFont().getSize());
            assertTrue(StyleConstants.isBold(document.getCharacterElement(actual.indexOf("Important")).getAttributes()));
            assertTrue(StyleConstants.isItalic(document.getCharacterElement(actual.indexOf("optional")).getAttributes()));
            var code = document.getCharacterElement(actual.indexOf("int count")).getAttributes();
            assertEquals(Font.MONOSPACED, StyleConstants.getFontFamily(code));
            var literalUrl = document.getCharacterElement(actual.indexOf("https://")).getAttributes();
            assertEquals(Font.MONOSPACED, StyleConstants.getFontFamily(literalUrl));
            assertFalse(StyleConstants.isUnderline(literalUrl));
        });
    }

    @Test
    void opensTheMarkdownLinkDestinationAndKeepsOtherMarkupInert() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            List<URI> opened = new ArrayList<>();
            ConversationPane pane = new ConversationPane((parent, address) -> opened.add(address));
            pane.setSize(900, 230);
            String destination = "https://example.edu/wiki/Week_(1)";
            pane.appendMarkdown("## [**Course page**](" + destination + ")\n\n"
                    + "[Local file](file:///tmp/test)\n\n"
                    + "![Picture](https://example.edu/image.png)\n\n"
                    + "<img src=\"https://example.edu/pixel.png\">");

            String text = pane.getText();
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
            List<URI> opened = new ArrayList<>();
            ConversationPane pane = new ConversationPane((parent, address) -> opened.add(address));
            pane.setSize(900, 200);
            String address = "https://example.edu/Page_(course)?item=1#milestone";
            String text = "See [the Page](" + address + ").\nAlso shown: file:///tmp/test";
            pane.appendWithLinks(text);

            int start = text.indexOf(address);
            assertTrue(StyleConstants.isUnderline(pane.getStyledDocument()
                    .getCharacterElement(start).getAttributes()));
            assertFalse(StyleConstants.isUnderline(pane.getStyledDocument()
                    .getCharacterElement(start + address.length()).getAttributes()));
            int fileOffset = text.indexOf("file:");
            clickCharacter(pane, fileOffset);
            clickCharacter(pane, start + address.length());
            clickCharacter(pane, start + 7);

            assertEquals(List.of(URI.create(address)), opened);
            try {
                assertEquals(text, pane.getDocument().getText(0, pane.getDocument().getLength()));
            } catch (BadLocationException exception) {
                throw new AssertionError(exception);
            }
        });
    }

    private static void clickCharacter(ConversationPane pane, int offset) {
        try {
            Rectangle2D character = pane.modelToView2D(offset);
            pane.dispatchEvent(new MouseEvent(pane, MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(), 0,
                    (int) Math.ceil(character.getX()) + 1, (int) character.getCenterY(), 1, false, MouseEvent.BUTTON1));
        }
        catch (BadLocationException exception) {
            throw new AssertionError(exception);
        }
    }
}
