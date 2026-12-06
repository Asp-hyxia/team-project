package use_case.deadline_briefing;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import entity.AcademicDeadline;
import entity.CalendarEntry;
import entity.Course;
import entity.Task;
import use_case.academic_analysis.AcademicAnalysisException;
import use_case.academic_analysis.CalendarGeneration;
import use_case.find_resources.DiscoveryException;
import use_case.find_resources.ResourceGateway;
import use_case.manage_task.TaskStorageException;

public class DeadlineBriefingInteractor
        implements DeadlineBriefingInputBoundary {

    private static final ZoneId ZONE =
            ZoneId.of("America/Toronto");

    private final DeadlineGateway gateway;
    private final ResourceGateway resourceGateway;
    private final DeadlineTaskGateway taskHandoff;
    private final DeadlineBriefingOutputBoundary presenter;

    private final CalendarSourceCollector collector;
    private final CalendarGeneration calendarGeneration;

    private final CalendarReconciler reconciler =
            new CalendarReconciler();

    private List<CalendarEntry> cachedAiEntries = List.of();

    private List<String> aiWarnings = List.of();

    private LocalDate cachedStartDate;
    private LocalDate cachedEndDate;

    // Original constructor for normal calendar and existing tests.
    public DeadlineBriefingInteractor(
            DeadlineGateway gateway,
            ResourceGateway resourceGateway,
            DeadlineTaskGateway taskHandoff,
            DeadlineBriefingOutputBoundary presenter) {

        this(gateway, resourceGateway, taskHandoff,
                presenter, null, null);
    }

    // New constructor supporting AI calendar generation.
    public DeadlineBriefingInteractor(
            DeadlineGateway gateway,
            ResourceGateway resourceGateway,
            DeadlineTaskGateway taskHandoff,
            DeadlineBriefingOutputBoundary presenter,
            CalendarSourceCollector collector,
            CalendarGeneration calendarGeneration) {

        this.gateway = gateway;
        this.resourceGateway = resourceGateway;
        this.taskHandoff = taskHandoff;
        this.presenter = presenter;
        this.collector = collector;
        this.calendarGeneration = calendarGeneration;
    }

    @Override
    public synchronized void execute(
            DeadlineBriefingInputData inputData) {

        final LocalDate startDate = inputData.getStartDate();
        final LocalDate endDate = inputData.getEndDate();

        if (startDate == null || endDate == null) {
            presenter.prepareFailView(
                    "Please select a date range.");
            return;
        }

        if (startDate.isAfter(endDate)) {
            presenter.prepareFailView("Invalid date range.");
            return;
        }

        final List<CalendarEntry> entries = new ArrayList<>();
        final List<String> loadWarnings = new ArrayList<>();

        final Map<Long, List<AcademicDeadline>> assignments =
                new LinkedHashMap<>();

        final Map<String, Task> importedTasks = new HashMap<>();
        final Set<String> matchedTaskIds = new HashSet<>();

        final List<Course> courses;
        final List<Task> tasks;

        try {
            tasks = taskHandoff.listPersonalTasks();

            for (Task task : tasks) {
                if (task.getDeadlineId() != null) {
                    importedTasks.put(
                            task.getDeadlineId(), task);
                }
            }

            courses = resourceGateway.listCourses();

            for (Course course : courses) {

                final List<AcademicDeadline> deadlines;

                try {
                    deadlines = gateway.listAssignmentDeadlines(
                            course.getId());
                }
                catch (DeadlineReadException exception) {
                    loadWarnings.add(
                            "Assignments unavailable: "
                                    + course.getCode());
                    continue;
                }

                assignments.put(course.getId(), deadlines);

                for (AcademicDeadline deadline : deadlines) {

                    final String deadlineId =
                            "canvas:assignment:"
                                    + deadline.getId();

                    final Task importedTask =
                            importedTasks.get(deadlineId);

                    final CalendarEntry entry =
                            CalendarEntryMapper.fromDeadline(
                                    deadline,
                                    course.getCode(),
                                    importedTask
                            );

                    if (isWithinRange(
                            entry, startDate, endDate)) {

                        entries.add(entry);

                        if (importedTask != null) {
                            matchedTaskIds.add(
                                    importedTask.getId());
                        }
                    }
                }
            }

        }
        catch (DiscoveryException
                 | TaskStorageException exception) {

            presenter.prepareFailView(
                    "Unable to load calendar items.");
            return;
        }

        // Generate AI entries only when explicitly requested.
        if (inputData.isGenerateWithAi()) {

            generateAiEntries(
                    courses,
                    assignments,
                    tasks,
                    startDate,
                    endDate
            );
        }

        // Reuse AI results during ordinary calendar refresh.
        if (startDate.equals(cachedStartDate)
                && endDate.equals(cachedEndDate)) {

            for (CalendarEntry cached : cachedAiEntries) {

                final Task imported =
                        importedTasks.get(
                                cached.getDeadlineId());

                final CalendarEntry entry =
                        updateTaskStatus(cached, imported);

                final CalendarEntry accepted =
                        mergeEntry(entries, entry);

                if (imported != null && accepted != null) {
                    matchedTaskIds.add(imported.getId());
                }
            }
        }

        // Add personal tasks not already represented.
        for (Task task : tasks) {

            if (matchedTaskIds.contains(task.getId())) {
                continue;
            }

            final CalendarEntry entry =
                    CalendarEntryMapper.fromTask(task);

            if (entry != null
                    && isWithinRange(
                    entry, startDate, endDate)) {

                entries.add(entry);
            }
        }

        entries.sort(
                Comparator
                        .comparing(
                                (CalendarEntry entry) -> {
                                    return entry.getCalendarDate(ZONE);
                                })
                        .thenComparing(
                                CalendarEntry::getDueAt,
                                Comparator.nullsFirst(
                                        Comparator.naturalOrder()))
                        .thenComparing(CalendarEntry::getTitle)
        );

        final List<DeadlineBriefingOutputData.CalendarEntryData> outputEntries =
                new ArrayList<>();

        for (CalendarEntry entry : entries) {
            outputEntries.add(
                    new DeadlineBriefingOutputData.CalendarEntryData(
                            entry.getId(),
                            entry.getTitle(),
                            entry.getCourseCode(),
                            entry.getDueDate(),
                            entry.getDueAt(),
                            entry.getSourceUrl(),
                            entry.getSource().name(),
                            entry.isCompleted(),
                            entry.getTaskId(),
                            entry.getDeadlineId(),
                            entry.isAddedToTodo(),
                            entry.isRequiresReview(),
                            entry.hasConflictingDates(),
                            entry.getSourceIds(),
                            entry.getSourceUrls()
                    )
            );
        }

        if (inputData.isGenerateWithAi()
                || (startDate.equals(cachedStartDate)
                && endDate.equals(cachedEndDate))) {
            loadWarnings.addAll(aiWarnings);
        }

        presenter.prepareSuccessView(
                new DeadlineBriefingOutputData(
                        outputEntries,
                        startDate,
                        endDate
                ).withWarnings(loadWarnings)
        );
    }

    private void generateAiEntries(
            List<Course> courses,
            Map<Long, List<AcademicDeadline>> assignments,
            List<Task> tasks,
            LocalDate startDate,
            LocalDate endDate) {

        if (collector == null || calendarGeneration == null) {
            aiWarnings = List.of("AI calendar generation is unavailable.");
            return;
        }

        try {
            final CalendarSourceCollector.Result collected =
                    collector.collect(
                            courses,
                            assignments,
                            tasks,
                            startDate,
                            endDate,
                            ZONE
                    );

            aiWarnings = collected.getWarnings();

            final List<CalendarEntry> knownEntries = new ArrayList<>();

            for (CalendarSourceGateway.SourceRecord sourceRecord
                    : collected.getRecords()) {

                final CalendarGeneration.Source source = sourceRecord.getSource();

                if (source.kind != CalendarGeneration.SourceKind.CANVAS_TODO
                        || source.due == null) {
                    continue;
                }

                final LocalDate date = source.due.dateIn(ZONE);

                if (date.isBefore(startDate) || date.isAfter(endDate)) {
                    continue;
                }

                final CalendarGeneration.Entry knownEntry =
                        new CalendarGeneration.Entry(
                                source.title,
                                source.courseId,
                                source.due,
                                List.of(source.id));

                final CalendarEntry converted = convertAiEntry(
                        knownEntry, collected.getRecords(), courses);

                if (converted != null) {
                    mergeEntry(knownEntries, converted);
                }
            }

            if (startDate.equals(cachedStartDate)
                    && endDate.equals(cachedEndDate)) {
                for (CalendarEntry cached : cachedAiEntries) {
                    if (cached.getSource()
                            == CalendarEntry.Source.AI_GENERATED) {
                        mergeEntry(knownEntries, cached);
                    }
                }
            }

            cachedAiEntries = List.copyOf(knownEntries);
            cachedStartDate = startDate;
            cachedEndDate = endDate;

            final List<Long> courseIds = new ArrayList<>();

            for (Course course : courses) {
                courseIds.add(course.getId());
            }

            final CalendarGeneration.Request request =
                    new CalendarGeneration.Request(
                            courseIds,
                            startDate,
                            endDate,
                            ZONE,
                            collected.getSources()
                    );

            final List<CalendarGeneration.Entry> generated =
                    calendarGeneration.generate(request);

            final List<CalendarGeneration.Entry> accepted =
                    reconciler.reconcile(
                            generated,
                            collected.getRecords(),
                            startDate,
                            endDate,
                            ZONE
                    );

            final List<CalendarEntry> newEntries = new ArrayList<>();

            for (CalendarEntry entry : knownEntries) {
                if (entry.getSource() == CalendarEntry.Source.CANVAS_TODO) {
                    newEntries.add(entry);
                }
            }

            for (CalendarGeneration.Entry entry : accepted) {

                final CalendarEntry converted =
                        convertAiEntry(
                                entry,
                                collected.getRecords(),
                                courses
                        );

                if (converted != null) {
                    mergeEntry(newEntries, converted);
                }
            }

            cachedAiEntries = List.copyOf(newEntries);
            cachedStartDate = startDate;
            cachedEndDate = endDate;

        }
        catch (AcademicAnalysisException
                 | RuntimeException exception) {

            // Keep existing calendar data and previous AI results.
            final List<String> warnings = new ArrayList<>(aiWarnings);
            warnings.add("AI generation failed. Existing calendar items were retained.");
            aiWarnings = List.copyOf(warnings);
        }
    }

    private CalendarEntry convertAiEntry(
            CalendarGeneration.Entry entry,
            List<CalendarSourceGateway.SourceRecord> records,
            List<Course> courses) {

        final List<URI> urls = new ArrayList<>();

        boolean inferred = false;
        boolean canvasTodo = false;

        String canvasTodoId = null;

        for (CalendarSourceGateway.SourceRecord sourceRecord : records) {

            final CalendarGeneration.Source source =
                    sourceRecord.getSource();

            if (!entry.sourceIds.contains(source.id)) {
                continue;
            }

            final URI url = sourceRecord.getSourceUrl();

            if (url != null && !urls.contains(url)) {
                urls.add(url);
            }

            switch (source.kind) {

                case ASSIGNMENT:
                case PERSONAL_TODO:
                    // Already represented by the normal calendar.
                    return null;

                case CANVAS_TODO:
                    canvasTodo = true;
                    canvasTodoId = source.id;

                    if (source.due == null) {
                        inferred = true;
                    }
                    break;

                default:
                    inferred = true;
                    break;
            }
        }

        String courseCode = null;

        for (Course course : courses) {

            if (Objects.equals(
                    course.getId(), entry.courseId)) {

                courseCode = course.getCode();
                break;
            }
        }

        LocalDate dueDate = null;
        Instant dueAt = null;

        if (entry.due.dateTime != null) {
            dueAt = entry.due.dateTime.toInstant();
        }
        else {
            dueDate = entry.due.date;
        }

        final CalendarEntry.Source sourceType =
                inferred
                        ? CalendarEntry.Source.AI_GENERATED
                        : CalendarEntry.Source.CANVAS_TODO;

        final String id;

        if (canvasTodo && !inferred
                && canvasTodoId != null) {

            id = canvasTodoId;

        }
        else {

            final String identity =
                    entry.courseId + "|"
                            + normalize(entry.title) + "|"
                            + (dueAt == null ? dueDate : dueAt);

            id = "ai:" + UUID.nameUUIDFromBytes(
                    identity.getBytes(StandardCharsets.UTF_8));
        }

        return new CalendarEntry(
                id,
                entry.title,
                courseCode,
                dueDate,
                dueAt,
                urls.isEmpty() ? null : urls.get(0),
                sourceType,
                false,
                null,
                id,
                entry.sourceIds,
                urls,
                inferred,
                false
        );
    }

    private CalendarEntry mergeEntry(
            List<CalendarEntry> entries,
            CalendarEntry candidate) {

        boolean conflict = false;

        for (int i = 0; i < entries.size(); i++) {

            final CalendarEntry existing = entries.get(i);

            if (Objects.equals(existing.getId(), candidate.getId())) {
                return null;
            }

            final boolean sameCourse =
                    Objects.equals(
                            existing.getCourseCode(),
                            candidate.getCourseCode());

            final boolean sameTitle =
                    normalize(existing.getTitle()).equals(
                            normalize(candidate.getTitle()));

            if (!sameCourse || !sameTitle) {
                continue;
            }

            final boolean sameDue =
                    Objects.equals(
                            existing.getDueDate(),
                            candidate.getDueDate())
                            && Objects.equals(
                            existing.getDueAt(),
                            candidate.getDueAt());

            if (sameDue) {
                return null;
            }

            entries.set(i, existing.withConflict());
            conflict = true;
        }

        final CalendarEntry result =
                conflict
                        ? candidate.withConflict()
                        : candidate;

        entries.add(result);

        return result;
    }

    private CalendarEntry updateTaskStatus(
            CalendarEntry entry,
            Task task) {

        return new CalendarEntry(
                entry.getId(),
                entry.getTitle(),
                entry.getCourseCode(),
                entry.getDueDate(),
                entry.getDueAt(),
                entry.getSourceUrl(),
                entry.getSource(),
                task != null && task.isCompleted(),
                task == null ? null : task.getId(),
                entry.getDeadlineId(),
                entry.getSourceIds(),
                entry.getSourceUrls(),
                entry.isRequiresReview(),
                entry.hasConflictingDates()
        );
    }

    private boolean isWithinRange(
            CalendarEntry entry,
            LocalDate startDate,
            LocalDate endDate) {

        final LocalDate date = entry.getCalendarDate(ZONE);

        return !date.isBefore(startDate)
                && !date.isAfter(endDate);
    }

    private String normalize(String title) {

        return title.strip()
                .replaceAll("\\s+", " ")
                .toLowerCase(Locale.ROOT);
    }
}
