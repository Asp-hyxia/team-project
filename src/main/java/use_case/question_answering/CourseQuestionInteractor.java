package use_case.question_answering;

import java.net.URI;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.LongFunction;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import entity.CourseResource;
import use_case.find_resources.ResourceListing;
import use_case.question_answering.CourseQuestionException.Code;
import use_case.question_answering.CourseQuestionOutputBoundary.Reference;

public final class CourseQuestionInteractor implements CourseQuestionInputBoundary {
    private static final int MAX_HISTORY_TURNS = 6;
    private static final int MAX_CANDIDATES = 12;
    private static final Pattern SOURCE_REQUEST = Pattern.compile("\\[\\[READ_SOURCE:([0-9]{1,2})\\]\\]");
    private static final String SOURCE_PREFIX = "[[READ_SOURCE";

    private final CourseContentGateway content;
    private final PdfReferenceGateway pdfs;
    private final QuestionModelGateway model;
    private final LongFunction<List<String>> defaultReferences;
    private final CourseQuestionOutputBoundary output;
    private final Deque<AnswerPrompt.Turn> history = new ArrayDeque<>();
    private long conversationCourseId;
    private volatile Catalog currentCatalog;

    private static final class Catalog {
        private final long courseId;
        private final ResourceListing listing;

        Catalog(long courseId, ResourceListing listing) {
            this.courseId = courseId;
            this.listing = listing;
        }
    }

    public CourseQuestionInteractor(CourseContentGateway content, QuestionModelGateway model,
            LongFunction<List<String>> defaultReferences, CourseQuestionOutputBoundary output) {
        this.content = content;
        this.pdfs = content instanceof PdfReferenceGateway ? (PdfReferenceGateway) content : null;
        this.model = model;
        this.defaultReferences = defaultReferences;
        this.output = output;
    }

    @Override
    public void loadCatalog(long courseId) {
        if (courseId <= 0) {
            output.presentFailure(Code.INVALID_INPUT);
            return;
        }
        try {
            ResourceListing listing = content.listContent(courseId);
            List<Reference> pages = new ArrayList<>();
            Set<String> seen = new LinkedHashSet<>();
            for (CourseResource resource : listing.getResources()) {
                if (resource.getCourseId() != courseId) {
                    throw new CourseQuestionException(Code.INVALID_RESPONSE);
                }
                if (supports(resource) && seen.add(resource.getId())) {
                    pages.add(referenceOf(resource));
                }
            }
            currentCatalog = new Catalog(courseId, listing);
            output.presentCatalog(List.copyOf(pages), listing.getWarnings());
        }
        catch (CourseQuestionException failure) {
            output.presentFailure(failure.getCode());
        }
    }

    @Override
    public synchronized void ask(CourseQuestionInputData input) {
        if (input == null || input.courseId <= 0 || input.question == null || input.question.isBlank()) {
            output.presentFailure(Code.INVALID_INPUT);
            return;
        }

        if (conversationCourseId != input.courseId) {
            history.clear();
            conversationCourseId = input.courseId;
        }
        String question = input.question.strip();
        Set<String> ids = referenceIds(input.courseId, input.selectedContentIds);
        try {
            validateReferences(ids);
            List<CourseResource> candidates = candidates(input.courseId, question, ids);
            List<String> referenceText = new ArrayList<>();
            List<Reference> sources = new ArrayList<>();
            final int readCount = readInitialReferences(input.courseId, ids, candidates, referenceText, sources);
            String completedAnswer = answer(input.courseId, question, candidates, referenceText, sources, readCount);
            output.presentAnswer(completedAnswer, List.copyOf(sources));
            history.addLast(new AnswerPrompt.Turn(question, completedAnswer));
            if (history.size() > MAX_HISTORY_TURNS) {
                history.removeFirst();
            }
        }
        catch (CourseQuestionException failure) {
            output.presentFailure(failure.getCode());
        }
    }

    private int readInitialReferences(long courseId, Set<String> referenceIds, List<CourseResource> candidates,
            List<String> referenceText, List<Reference> sources) throws CourseQuestionException {
        for (String id : referenceIds) {
            readReference(courseId, id, referenceText, sources);
        }
        int readCount = referenceIds.size();
        while (sources.isEmpty() && !candidates.isEmpty() && readCount < MAX_REFERENCES) {
            readCount++;
            tryCandidate(courseId, candidates.remove(0), referenceText, sources);
        }
        if (sources.isEmpty()) {
            throw new CourseQuestionException(Code.NO_REFERENCES);
        }
        return readCount;
    }

    @Override
    public int referenceCount(long courseId, List<String> selectedContentIds) {
        return referenceIds(courseId, selectedContentIds).size();
    }

    @Override
    public SavedReferenceSelection selectSavedReferences(long courseId, List<String> selectedContentIds,
            List<SavedReferenceSelection.Source> savedReferences) {
        Catalog catalog = currentCatalog;
        Map<URI, Set<String>> eligible = new LinkedHashMap<>();
        if (catalog != null && catalog.courseId == courseId) {
            for (CourseResource resource : catalog.listing.getResources()) {
                if (supports(resource) && resource.getCourseId() == courseId) {
                    eligible.computeIfAbsent(resource.getSourceUrl().normalize(), url -> new LinkedHashSet<>())
                            .add(resource.getId());
                }
            }
        }

        Set<String> matched = new LinkedHashSet<>();
        Map<URI, SavedReferenceSelection.Issue> rejected = new LinkedHashMap<>();
        for (var saved : savedReferences) {
            Set<String> ids = eligible.getOrDefault(saved.url.normalize(), Set.of());
            if (saved.courseId != null && saved.courseId != courseId) {
                rejected.put(saved.url, SavedReferenceSelection.Issue.DIFFERENT_COURSE);
            } else if (ids.size() != 1) {
                rejected.put(saved.url, SavedReferenceSelection.Issue.UNAVAILABLE);
            } else {
                matched.add(ids.iterator().next());
            }
        }

        Set<String> proposed = referenceIds(courseId, selectedContentIds);
        proposed.addAll(matched);
        boolean overLimit = !matched.isEmpty() && proposed.size() > MAX_REFERENCES;
        return new SavedReferenceSelection(overLimit ? List.of() : List.copyOf(matched), rejected, overLimit);
    }

    private Set<String> referenceIds(long courseId, List<String> selectedContentIds) {
        Set<String> ids = new LinkedHashSet<>(defaultReferences.apply(courseId));
        ids.addAll(selectedContentIds);
        return ids;
    }

    private String answer(long courseId, String question, List<CourseResource> candidates,
                          List<String> referenceText, List<Reference> sources, int readCount)
            throws CourseQuestionException {
        List<AnswerPrompt.Turn> turns = List.copyOf(history);
        while (!candidates.isEmpty() && readCount < MAX_REFERENCES) {
            List<String> labels = candidates.stream().map(CourseResource::getTitle).collect(Collectors.toList());
            String answer = checkedAnswer(model.answer(new AnswerPrompt(question, referenceText, turns, labels),
                    new VisibleAnswer(output)::accept));
            var request = SOURCE_REQUEST.matcher(answer);
            if (!request.matches()) {
                if (answer.startsWith(SOURCE_PREFIX)) { throw new CourseQuestionException(Code.INVALID_RESPONSE); }
                return answer;
            }
            int index = Integer.parseInt(request.group(1)) - 1;
            if (index < 0 || index >= candidates.size()) { throw new CourseQuestionException(Code.INVALID_RESPONSE); }
            readCount++;
            tryCandidate(courseId, candidates.remove(index), referenceText, sources);
        }
        String answer = checkedAnswer(model.answer(new AnswerPrompt(question, referenceText, turns),
                new VisibleAnswer(output)::accept));
        if (answer.startsWith(SOURCE_PREFIX)) { throw new CourseQuestionException(Code.INVALID_RESPONSE); }
        return answer;
    }

    private static final class VisibleAnswer {
        private final CourseQuestionOutputBoundary output;
        private final StringBuilder pending = new StringBuilder();
        private boolean visible;
        private boolean hidden;

        VisibleAnswer(CourseQuestionOutputBoundary output) { this.output = output; }

        void accept(String delta) {
            if (hidden) { return; }
            if (visible) {
                output.presentAnswerDelta(delta);
                return;
            }
            pending.append(delta);
            String start = pending.toString().stripLeading();
            if (start.startsWith(SOURCE_PREFIX)) {
                hidden = true;
                pending.setLength(0);
            } else if (!SOURCE_PREFIX.startsWith(start)) {
                visible = true;
                output.presentAnswerDelta(pending.toString());
                pending.setLength(0);
            }
        }
    }

    private static String checkedAnswer(String answer) throws CourseQuestionException {
        if (answer == null || answer.isBlank()) { throw new CourseQuestionException(Code.INVALID_RESPONSE); }
        return answer.strip();
    }

    private List<CourseResource> candidates(long courseId, String question, Set<String> selected)
            throws CourseQuestionException {
        if (selected.size() >= MAX_REFERENCES) { return List.of(); }
        ResourceListing listing;
        try {
            Catalog catalog = currentCatalog;
            listing = catalog != null && catalog.courseId == courseId ? catalog.listing : content.listContent(courseId);
        } catch (CourseQuestionException failure) {
            if (!selected.isEmpty()) { return List.of(); }
            throw failure;
        }
        Map<String, CourseResource> available = new LinkedHashMap<>();
        for (CourseResource resource : listing.getResources()) {
            if (resource.getCourseId() != courseId) { throw new CourseQuestionException(Code.INVALID_RESPONSE); }
            if (supports(resource) && !selected.contains(resource.getId())) {
                available.putIfAbsent(resource.getId(), resource);
            }
        }
        Set<String> questionWords = words(question);
        return available.values().stream().sorted(Comparator.comparingLong((CourseResource resource) ->
                        words(resource.getTitle()).stream().filter(questionWords::contains).count()).reversed())
                .limit(MAX_CANDIDATES).collect(Collectors.toCollection(ArrayList::new));
    }

    private static Set<String> words(String text) {
        return Arrays.stream(text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+"))
                .filter(word -> word.length() > 2).collect(Collectors.toSet());
    }

    private boolean supports(CourseResource resource) {
        return resource.getType() == CourseResource.Type.PAGE
                || (pdfs != null && resource.getType() == CourseResource.Type.FILE
                && ("application/pdf".equalsIgnoreCase(resource.getMediaType())
                || (resource.getMediaType().isBlank()
                && resource.getTitle().toLowerCase(Locale.ROOT).endsWith(".pdf"))));
    }

    private void tryCandidate(long courseId, CourseResource candidate, List<String> referenceText,
                              List<Reference> sources) throws CourseQuestionException {
        try {
            readReference(courseId, candidate.getId(), referenceText, sources);
        } catch (CourseQuestionException failure) {
            if (failure.getCode() != Code.PERMISSION_DENIED && failure.getCode() != Code.CONTENT_UNAVAILABLE) {
                throw failure;
            }
        }
    }

    private void readReference(long courseId, String id, List<String> referenceText, List<Reference> sources)
            throws CourseQuestionException {
        CourseResource resource;
        String text;
        boolean pdf = id.startsWith("file/");
        if (pdf) {
            if (pdfs == null) { throw new CourseQuestionException(Code.CONTENT_UNAVAILABLE); }
            PdfReferenceGateway.Pdf document = pdfs.readPdf(courseId, id);
            if (document == null) { throw new CourseQuestionException(Code.INVALID_RESPONSE); }
            resource = document.resource;
            text = document.text;
        } else {
            CourseContentGateway.Page page = content.readContent(courseId, id);
            if (page == null) { throw new CourseQuestionException(Code.INVALID_RESPONSE); }
            resource = page.resource;
            text = page.text;
        }
        if (resource == null || resource.getCourseId() != courseId || !id.equals(resource.getId())
                || resource.getType() != (pdf ? CourseResource.Type.FILE : CourseResource.Type.PAGE)
                || text == null) { throw new CourseQuestionException(Code.INVALID_RESPONSE); }
        if (text.isBlank()) { throw new CourseQuestionException(Code.CONTENT_UNAVAILABLE); }
        referenceText.add(resource.getTitle() + "\n" + text);
        sources.add(referenceOf(resource));
    }

    private static void validateReferences(Set<String> ids) throws CourseQuestionException {
        if (ids.size() > MAX_REFERENCES) {
            throw new CourseQuestionException(Code.TOO_MANY_REFERENCES);
        }
        for (String id : ids) {
            if (id == null || id.isBlank()) {
                throw new CourseQuestionException(Code.INVALID_INPUT);
            }
        }
    }

    private static Reference referenceOf(CourseResource resource) {
        return new Reference(resource.getId(), resource.getTitle(), resource.getSourceUrl().toString(),
                resource.getLocations());
    }
}
