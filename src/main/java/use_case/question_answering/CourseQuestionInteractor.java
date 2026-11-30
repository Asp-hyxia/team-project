package use_case.question_answering;

import entity.CourseResource;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.LongFunction;
import java.util.stream.Collectors;
import use_case.find_resources.ResourceListing;
import use_case.question_answering.CourseQuestionException.Code;
import use_case.question_answering.CourseQuestionOutputBoundary.Reference;

public final class CourseQuestionInteractor implements CourseQuestionInputBoundary {
    private static final int MAX_REFERENCES = 3;
    private static final int MAX_HISTORY_TURNS = 6;

    private final CourseContentGateway content;
    private final QuestionModelGateway model;
    private final LongFunction<List<String>> defaultReferences;
    private final CourseQuestionOutputBoundary output;
    private final Deque<AnswerPrompt.Turn> history = new ArrayDeque<>();
    private long conversationCourseId;

    public CourseQuestionInteractor(CourseContentGateway content, QuestionModelGateway model,
            LongFunction<List<String>> defaultReferences, CourseQuestionOutputBoundary output) {
        this.content = content;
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
                if (isReference(resource) && seen.add(resource.getId())) {
                    pages.add(referenceOf(resource));
                }
            }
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
        Set<String> ids = new LinkedHashSet<>(defaultReferences.apply(input.courseId));
        ids.addAll(input.selectedContentIds);
        try {
            if (ids.isEmpty()) { ids.addAll(automaticReferences(input.courseId, question)); }
            validateReferences(ids);
            List<String> referenceText = new ArrayList<>();
            List<Reference> sources = new ArrayList<>();
            for (String id : ids) {
                CourseContentGateway.Page page = content.readContent(input.courseId, id);
                if (page == null || page.resource.getCourseId() != input.courseId
                        || !page.resource.getId().equals(id) || !isReference(page.resource)
                        || page.text.isBlank()) {
                    throw new CourseQuestionException(Code.INVALID_RESPONSE);
                }
                referenceText.add(page.resource.getTitle() + "\n" + page.text);
                sources.add(referenceOf(page.resource));
            }
            String answer = model.answer(new AnswerPrompt(question, referenceText, List.copyOf(history)),
                    output::presentAnswerDelta);
            if (answer == null || answer.isBlank()) {
                throw new CourseQuestionException(Code.INVALID_RESPONSE);
            }
            String completedAnswer = answer.strip();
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

    private List<String> automaticReferences(long courseId, String question) throws CourseQuestionException {
        Set<String> terms = words(question);
        List<CourseResource> resources = content.listContent(courseId).getResources().stream()
                .filter(resource -> resource.getCourseId() == courseId && isReference(resource))
                .sorted(Comparator.comparingLong((CourseResource resource) ->
                        words(resource.getTitle()).stream().filter(terms::contains).count()).reversed())
                .collect(Collectors.toList());
        if (resources.isEmpty()) { return List.of(); }
        List<String> ids = resources.stream().filter(resource -> words(resource.getTitle()).stream()
                .anyMatch(terms::contains)).map(CourseResource::getId).distinct().limit(MAX_REFERENCES)
                .collect(Collectors.toList());
        return ids.isEmpty() ? List.of(resources.get(0).getId()) : ids;
    }

    private static Set<String> words(String value) {
        return Arrays.stream(value.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+"))
                .filter(word -> word.length() >= 3).collect(Collectors.toSet());
    }

    private static boolean isReference(CourseResource resource) {
        return resource.getType() == CourseResource.Type.PAGE
                || (resource.getType() == CourseResource.Type.FILE
                && resource.getTitle().toLowerCase(Locale.ROOT).endsWith(".pdf"));
    }

    private static void validateReferences(Set<String> ids) throws CourseQuestionException {
        if (ids.isEmpty()) {
            throw new CourseQuestionException(Code.NO_REFERENCES);
        }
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
        return new Reference(resource.getId(), resource.getTitle(), resource.getSourceUrl().toString());
    }
}
