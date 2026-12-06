package interface_adapter.announcements;

import use_case.announcements.AnnouncementsException;

/** Narrow callback for failures the Controller detects before the use case can run. */
@FunctionalInterface
public interface AnnouncementsErrorCallback {
    void present(AnnouncementsException.Code code);
}
