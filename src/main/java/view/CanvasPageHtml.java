package view;

import java.io.IOException;
import java.io.StringReader;
import java.util.Set;
import javax.swing.text.MutableAttributeSet;
import javax.swing.text.html.HTML;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.parser.ParserDelegator;

final class CanvasPageHtml {
    private static final Set<String> CONTAINERS = Set.of("p", "div", "blockquote", "pre", "code",
            "strong", "em", "b", "i", "u", "h1", "h2", "h3", "h4", "h5", "h6",
            "ul", "ol", "li", "table", "tr", "th", "td");
    private static final Set<String> HIDDEN = Set.of("script", "style", "head", "title");

    private CanvasPageHtml() { }

    static String preview(String source) {
        StringBuilder result = new StringBuilder("<html><body>");
        try {
            new ParserDelegator().parse(new StringReader(source), new HTMLEditorKit.ParserCallback() {
                private int hidden;

                @Override
                public void handleStartTag(HTML.Tag tag, MutableAttributeSet attributes, int offset) {
                    String name = tag.toString();
                    if (HIDDEN.contains(name)) { hidden++; }
                    if (hidden != 0) { return; }
                    if (CONTAINERS.contains(name)) {
                        result.append('<').append(name).append('>');
                    } else if (tag == HTML.Tag.A) {
                        Object href = attributes.getAttribute(HTML.Attribute.HREF);
                        result.append("<a");
                        if (href != null) {
                            result.append(" href=\"").append(escape(href.toString())).append('"');
                        }
                        result.append('>');
                    }
                }

                @Override
                public void handleEndTag(HTML.Tag tag, int offset) {
                    String name = tag.toString();
                    if (HIDDEN.contains(name) && hidden > 0) { hidden--; }
                    if (hidden == 0 && (CONTAINERS.contains(name) || tag == HTML.Tag.A)) {
                        result.append("</").append(name).append('>');
                    }
                }

                @Override
                public void handleSimpleTag(HTML.Tag tag, MutableAttributeSet attributes, int offset) {
                    if (hidden == 0 && (tag == HTML.Tag.BR || tag == HTML.Tag.HR)) {
                        result.append('<').append(tag).append('>');
                    }
                }

                @Override
                public void handleText(char[] value, int offset) {
                    if (hidden == 0) { result.append(escape(new String(value))); }
                }
            }, true);
        } catch (IOException exception) {
            return "<html><body>Preview unavailable. Open the original in Canvas.</body></html>";
        }
        return result.append("</body></html>").toString();
    }

    private static String escape(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
