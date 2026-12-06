package use_case.deadline_briefing;

import use_case.academic_analysis.CalendarGeneration;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class CalendarReconciler {

    public List<CalendarGeneration.Entry> reconcile(
            List<CalendarGeneration.Entry> generatedEntries,
            List<CalendarSourceGateway.SourceRecord> records,
            LocalDate startDate,
            LocalDate endDate,
            ZoneId zone) {

        Map<String, CalendarGeneration.Source> sources =
                new HashMap<>();

        for (CalendarSourceGateway.SourceRecord record : records) {
            CalendarGeneration.Source source = record.getSource();
            sources.put(source.id, source);
        }

        List<CalendarGeneration.Entry> accepted =
                new ArrayList<>();

        for (CalendarGeneration.Entry entry : generatedEntries) {

            if (!isValid(entry, sources,
                    startDate, endDate, zone)) {
                continue;
            }

            if (!isDuplicate(entry, accepted)) {
                accepted.add(entry);
            }
        }

        return List.copyOf(accepted);
    }

    private boolean isValid(
            CalendarGeneration.Entry entry,
            Map<String, CalendarGeneration.Source> sources,
            LocalDate startDate,
            LocalDate endDate,
            ZoneId zone) {

        if (entry == null
                || entry.title == null
                || entry.title.isBlank()
                || entry.due == null
                || entry.sourceIds == null
                || entry.sourceIds.isEmpty()) {
            return false;
        }

        LocalDate date = entry.due.dateIn(zone);

        if (date.isBefore(startDate)
                || date.isAfter(endDate)) {
            return false;
        }

        Set<String> seen = new HashSet<>();

        Long courseId = null;
        boolean personalSource = false;

        for (String sourceId : entry.sourceIds) {

            CalendarGeneration.Source source =
                    sources.get(sourceId);

            if (source == null || !seen.add(sourceId)) {
                return false;
            }

            if (source.courseId != null) {

                if (courseId != null
                        && !courseId.equals(source.courseId)) {
                    return false;
                }

                courseId = source.courseId;

            } else {
                personalSource = true;
            }

            if (source.due != null
                    && !source.due.equals(entry.due)) {
                return false;
            }
        }

        if (personalSource && courseId != null) {
            return false;
        }

        return java.util.Objects.equals(
                courseId, entry.courseId);
    }

    private boolean isDuplicate(
            CalendarGeneration.Entry candidate,
            List<CalendarGeneration.Entry> accepted) {

        for (CalendarGeneration.Entry existing : accepted) {

            boolean sameCourse =
                    java.util.Objects.equals(
                            candidate.courseId,
                            existing.courseId
                    );

            boolean sameTitle =
                    normalize(candidate.title).equals(
                            normalize(existing.title)
                    );

            boolean sameDue =
                    candidate.due.equals(existing.due);

            boolean sameSources =
                    new HashSet<>(candidate.sourceIds).equals(
                            new HashSet<>(existing.sourceIds)
                    );

            if (sameCourse && sameTitle
                    && sameDue && sameSources) {
                return true;
            }
        }

        return false;
    }

    private String normalize(String title) {
        return title.strip()
                .replaceAll("\\s+", " ")
                .toLowerCase(java.util.Locale.ROOT);
    }
}