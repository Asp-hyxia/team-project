package use_case.announcements;

/** Port for turning announcement HTML into plain text without a framework in the use case layer. */
@FunctionalInterface
public interface AnnouncementTextExtractor {
    String plainText(String html);
}
