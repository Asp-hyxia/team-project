package data_access;

import java.util.Objects;

import org.jsoup.Jsoup;

import use_case.announcements.AnnouncementTextExtractor;

/** Jsoup-backed plain-text extraction for announcement HTML. */
public final class JsoupAnnouncementTextExtractor implements AnnouncementTextExtractor {
    @Override
    public String plainText(String html) {
        return Jsoup.parseBodyFragment(Objects.requireNonNull(html)).text();
    }
}
