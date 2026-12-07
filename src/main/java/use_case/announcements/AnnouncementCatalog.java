package use_case.announcements;

import java.util.List;
import java.util.Optional;

import entity.Announcement;

/**
 * Port for the announcements currently loaded for the selected course.
 * The listing use case fills it; analysis reads it so a selected row can be
 * analyzed without fetching the announcement from Canvas again.
 */
public interface AnnouncementCatalog {
    void replaceAll(List<Announcement> announcements);

    Optional<Announcement> findBySourceUrl(String sourceUrl);
}
