package view;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CanvasPageHtmlTest {
    @Test void keepsLinksAndEscapesTextWhileRemovingAutomaticLoads() {
        String preview = CanvasPageHtml.preview(
                "<h2>Week &amp; notes</h2><a href=\"/courses/1/pages/timeline\">Timeline</a>"
                + "<img src=\"https://other.invalid/image\"><script>doSomething()</script>"
                + "<p style=\"background-image:url(https://other.invalid/asset)\">Notes</p>");
        assertTrue(preview.contains("<h2>Week &amp; notes</h2>"));
        assertTrue(preview.contains("href=\"/courses/1/pages/timeline\""));
        assertFalse(preview.contains("other.invalid"));
        assertFalse(preview.contains("doSomething"));
    }
}
