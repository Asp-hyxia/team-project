package data_access;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import entity.Announcement;
import use_case.announcements.AnnouncementCatalog;

/** In-memory catalog of the announcements loaded for the current course. */
public final class InMemoryAnnouncementCatalog implements AnnouncementCatalog {
    private final Map<String, Announcement> bySourceUrl = new HashMap<>();

    @Override
    public synchronized void replaceAll(List<Announcement> announcements) {
        bySourceUrl.clear();
        for (Announcement announcement : Objects.requireNonNull(announcements)) {
            bySourceUrl.put(announcement.getSourceUrl().toString(), announcement);
        }
    }

    @Override
    public synchronized Optional<Announcement> findBySourceUrl(String sourceUrl) {
        return Optional.ofNullable(sourceUrl == null ? null : bySourceUrl.get(sourceUrl));
    }
}
