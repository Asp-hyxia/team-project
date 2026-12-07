package use_case.announcements;

import java.time.LocalDate;
import java.util.List;

import entity.Announcement;

/** Loads announcements for one course and inclusive date range. */
public interface AnnouncementGateway {
    List<Announcement> listAnnouncements(long courseId, LocalDate startDate, LocalDate endDate)
            throws AnnouncementsException;
}
