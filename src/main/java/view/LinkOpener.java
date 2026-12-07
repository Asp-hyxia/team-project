package view;

import java.awt.Component;
import java.awt.Desktop;
import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;

import javax.swing.JOptionPane;

/** Opens web links in the system browser and reports failures without throwing. */
public final class LinkOpener {
    private LinkOpener() { }

    public static boolean open(Component parent, String link) {
        if (link == null || link.isBlank()) {
            return fail(parent, "This item does not have a link.");
        }
        try {
            return open(parent, new URI(link.strip()));
        }
        catch (URISyntaxException invalid) {
            return fail(parent, "This link is not a valid web address.");
        }
    }

    public static boolean open(Component parent, URI link) {
        if (link == null) {
            return fail(parent, "This item does not have a link.");
        }
        final String scheme = link.getScheme();
        if (link.getHost() == null
                || !("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme))) {
            return fail(parent, "This link is not a valid web address.");
        }
        try {
            if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                return fail(parent, "Opening links in a browser is not supported on this computer.");
            }
            Desktop.getDesktop().browse(link);
            return true;
        }
        catch (IOException | RuntimeException failure) {
            return fail(parent, "The link could not be opened in your browser.");
        }
    }

    private static boolean fail(Component parent, String message) {
        if (!GraphicsEnvironment.isHeadless()) {
            JOptionPane.showMessageDialog(parent, message, "Cannot open link", JOptionPane.WARNING_MESSAGE);
        }
        return false;
    }
}
