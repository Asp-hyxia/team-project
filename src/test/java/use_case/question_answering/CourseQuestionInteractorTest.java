package use_case.question_answering;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;

import entity.CourseResource;
import use_case.find_resources.ResourceListing;
import use_case.question_answering.CourseQuestionException.Code;
import use_case.question_answering.SavedReferenceSelection.Issue;
import use_case.question_answering.SavedReferenceSelection.Source;

class CourseQuestionInteractorTest {
    private final FakeContent content = new FakeContent();
    private final CapturedOutput output = new CapturedOutput();

    @Test
    void loadsPageChoicesAndUsesTheReadPageForItsAnswerAndCitation() {
        final CourseResource timeline = resource(1, "timeline", CourseResource.Type.PAGE);
        content.pages.put("timeline", new CourseContentGateway.Page(timeline, "The demo is on Friday."));
        content.catalog = List.of(timeline, resource(1, "handout", CourseResource.Type.FILE), timeline);
        final CourseQuestionInteractor interactor = new CourseQuestionInteractor(content, prompt -> {
            assertEquals(List.of("Question\nWhen is the demo?",
                    "Reference material\ntimeline\nThe demo is on Friday."), prompt.getUserParts());
            return "Friday.";
        }, courseId -> List.of(), output);

        interactor.loadCatalog(1);
        interactor.ask(new CourseQuestionInputData(1, " When is the demo? ", List.of("timeline")));

        assertEquals(List.of("timeline"), content.requests);
        assertEquals(List.of("timeline"), ids(output.pages));
        assertEquals(List.of("Partial catalogue"), output.warnings);
        assertEquals("Friday.", output.answer);
        assertEquals(timeline.getSourceUrl().toString(), output.sources.get(0).url);
        assertNull(output.failure);
    }

    @Test
    void rejectsAnInvalidCourseBeforeRequestingItsCatalog() {
        final var interactor = new CourseQuestionInteractor(content,
                prompt -> fail("Catalog loading must not call the model"), course -> List.of(), output);

        interactor.loadCatalog(0);

        assertEquals(Code.INVALID_INPUT, output.failure);
        assertTrue(content.catalogRequests.isEmpty());
        assertTrue(output.pages.isEmpty());
    }

    @Test
    void rejectsTheEntireCatalogWhenItContainsAnotherCoursesPage() {
        content.catalog = List.of(resource(1, "local", CourseResource.Type.PAGE),
                resource(2, "foreign", CourseResource.Type.PAGE));
        final var interactor = new CourseQuestionInteractor(content,
                prompt -> fail("Catalog loading must not call the model"), course -> List.of(), output);

        interactor.loadCatalog(1);

        assertEquals(Code.INVALID_RESPONSE, output.failure);
        assertEquals(List.of(1L), content.catalogRequests);
        assertTrue(output.pages.isEmpty());
        assertTrue(output.warnings.isEmpty());
    }

    @Test
    void combinesDefaultsAndSelectionsWithoutReadingDuplicates() {
        content.pages.put("default", page(1, "default"));
        content.pages.put("selected", page(1, "selected"));
        final CourseQuestionInteractor interactor = new CourseQuestionInteractor(content, prompt -> {
            assertEquals(3, prompt.getUserParts().size());
            return "Answer";
        }, courseId -> List.of("default"), output);

        interactor.ask(new CourseQuestionInputData(1, "When?", List.of("default", "selected", "selected")));

        assertEquals(List.of("default", "selected"), content.requests);
        assertEquals(content.requests, ids(output.sources));
        assertNull(output.failure);
    }

    @Test
    void matchesSavedLinksByCourseAndKeepsUsableItemsFromAPartialSelection() {
        final CourseResource page = resource(1, "notes", CourseResource.Type.PAGE);
        final CourseResource file = resource(1, "slides", CourseResource.Type.FILE);
        final URI stale = URI.create("https://canvas.example.edu/courses/1/pages/removed");
        final URI foreign = URI.create("https://canvas.example.edu/courses/2/pages/notes");
        content.catalog = List.of(page, page, file);
        final var interactor = new CourseQuestionInteractor(content,
                prompt -> fail("Selecting saved references must not send a question"), course -> List.of(), output);
        interactor.loadCatalog(1);

        final var selection = interactor.selectSavedReferences(1, List.of("notes"), List.of(
                new Source(page.getSourceUrl(), null), new Source(page.getSourceUrl(), 1L),
                new Source(file.getSourceUrl(), 1L), new Source(stale, 1L), new Source(foreign, 2L)));

        assertEquals(List.of("notes"), selection.referenceIds);
        assertEquals(Map.of(file.getSourceUrl(), Issue.UNAVAILABLE, stale, Issue.UNAVAILABLE,
                foreign, Issue.DIFFERENT_COURSE), selection.rejected);
        assertFalse(selection.overLimit);
        assertTrue(content.requests.isEmpty());
    }

    @Test
    void checksSavedReferencesAgainstDefaultsAndExistingSelectionsAsOneBatch() {
        final CourseResource extra = resource(1, "extra", CourseResource.Type.PAGE);
        final CourseResource existing = resource(1, "existing", CourseResource.Type.PAGE);
        content.catalog = List.of(extra, existing);
        final var interactor = new CourseQuestionInteractor(content,
                prompt -> fail("Selecting saved references must not send a question"),
                course -> List.of("default"), output);
        interactor.loadCatalog(1);
        final var sources = List.of(new Source(extra.getSourceUrl(), 1L), new Source(existing.getSourceUrl(), 1L));

        final var atLimit = interactor.selectSavedReferences(1, List.of("existing"), sources);
        assertEquals(List.of("extra", "existing"), atLimit.referenceIds);
        assertFalse(atLimit.overLimit);

        final var overLimit = interactor.selectSavedReferences(1, List.of("existing", "manual"), sources);
        assertTrue(overLimit.overLimit);
        assertTrue(overLimit.referenceIds.isEmpty());
        assertTrue(content.requests.isEmpty());
    }

    @Test
    void rejectsTooManyReferencesBeforeReadingAnything() {
        final CourseQuestionInteractor interactor = new CourseQuestionInteractor(content,
                prompt -> fail("Model must not be called"), courseId -> List.of("default"), output);

        interactor.ask(new CourseQuestionInputData(1, "When?", List.of("two", "three", "four")));

        assertEquals(Code.TOO_MANY_REFERENCES, output.failure);
        assertEquals(List.of(), content.requests);
    }

    @Test
    void rejectsBlankQuestionAndMissingReferences() {
        final CourseQuestionInteractor interactor = new CourseQuestionInteractor(content,
                prompt -> fail("Model must not be called"), courseId -> List.of(), output);

        interactor.ask(new CourseQuestionInputData(1, " ", List.of()));
        assertEquals(Code.INVALID_INPUT, output.failure);
        interactor.ask(new CourseQuestionInputData(1, "When?", List.of()));
        assertEquals(Code.NO_REFERENCES, output.failure);
        assertEquals(List.of(), content.requests);
    }

    @Test
    void rejectsABlankSelectedReferenceBeforeReadingCanvas() {
        final var interactor = new CourseQuestionInteractor(content,
                prompt -> fail("Model must not be called with an invalid reference"), course -> List.of(), output);

        interactor.ask(new CourseQuestionInputData(1, "When is the demo?", List.of(" ")));

        assertEquals(Code.INVALID_INPUT, output.failure);
        assertTrue(content.catalogRequests.isEmpty());
        assertTrue(content.requests.isEmpty());
    }

    @Test
    void usesAnExplicitReferenceWhenTheCourseCatalogIsUnavailable() {
        content.catalogError = Code.PERMISSION_DENIED;
        content.pages.put("timeline", page(1, "timeline"));
        final var interactor = new CourseQuestionInteractor(content, prompt -> {
            assertEquals(List.of("Question\nWhen is the demo?", "Reference material\ntimeline\nReference text"),
                    prompt.getUserParts());
            return "Demo details";
        }, course -> List.of(), output);

        interactor.ask(new CourseQuestionInputData(1, "When is the demo?", List.of("timeline")));

        assertEquals(List.of(1L), content.catalogRequests);
        assertEquals(List.of("timeline"), content.requests);
        assertEquals(List.of("timeline"), ids(output.sources));
        assertEquals("Demo details", output.answer);
        assertNull(output.failure);
    }

    @Test
    void reportsTheCatalogFailureWhenNoReferenceWasSelected() {
        content.catalogError = Code.PERMISSION_DENIED;
        final var interactor = new CourseQuestionInteractor(content,
                prompt -> fail("Model must not be called without a source"), course -> List.of(), output);

        interactor.ask(new CourseQuestionInputData(1, "When is the demo?", List.of()));

        assertEquals(Code.PERMISSION_DENIED, output.failure);
        assertEquals(List.of(1L), content.catalogRequests);
        assertTrue(content.requests.isEmpty());
        assertNull(output.answer);
    }

    @Test
    void stopsAutomaticSelectionWhenACandidateReturnsAnotherCoursesPage() {
        content.catalog = List.of(resource(1, "timeline", CourseResource.Type.PAGE),
                resource(1, "other", CourseResource.Type.PAGE));
        content.pages.put("timeline", page(2, "timeline"));
        content.pages.put("other", page(1, "other"));
        final var interactor = new CourseQuestionInteractor(content,
                prompt -> fail("Model must not receive an out-of-course Page"), course -> List.of(), output);

        interactor.ask(new CourseQuestionInputData(1, "Where is the timeline?", List.of()));

        assertEquals(Code.INVALID_RESPONSE, output.failure);
        assertEquals(List.of("timeline"), content.requests);
        assertTrue(output.sources.isEmpty());
    }

    @Test
    void blocksUnexpectedContentFromAnotherCourseBeforeCallingTheModel() {
        content.pages.put("timeline", page(2, "timeline"));
        final CourseQuestionInteractor interactor = new CourseQuestionInteractor(content,
                prompt -> fail("Model must not receive an out-of-course Page"), courseId -> List.of(), output);

        interactor.ask(new CourseQuestionInputData(1, "When?", List.of("timeline")));

        assertEquals(Code.INVALID_RESPONSE, output.failure);
        assertEquals(List.of(), output.sources);
    }

    @Test
    void unusableModelAnswerDoesNotPublishCitations() {
        content.pages.put("timeline", page(1, "timeline"));
        final CourseQuestionInteractor interactor =
                new CourseQuestionInteractor(content, prompt -> " ", course -> List.of(), output);

        interactor.ask(new CourseQuestionInputData(1, "When?", List.of("timeline")));

        assertEquals(Code.INVALID_RESPONSE, output.failure);
        assertNull(output.answer);
        assertTrue(output.sources.isEmpty());
    }

    @Test
    void uncachedCatalogRejectsForeignCandidatesBeforeAnyReads() {
        content.catalog = List.of(resource(2, "foreign", CourseResource.Type.PAGE));
        final CourseQuestionInteractor interactor = new CourseQuestionInteractor(content,
                prompt -> fail("Model must not receive an out-of-course Page"), course -> List.of(), output);

        interactor.ask(new CourseQuestionInputData(1, "What resources are available?", List.of()));

        assertEquals(Code.INVALID_RESPONSE, output.failure);
        assertTrue(content.requests.isEmpty());
    }

    @Test
    void explicitPdfIsUnavailableWithoutAPdfReader() {
        final CourseQuestionInteractor interactor = new CourseQuestionInteractor(content,
                prompt -> fail("Model must not run without an available reference"), course -> List.of(), output);

        interactor.ask(new CourseQuestionInputData(1, "What does the handout cover?", List.of("file/7")));

        assertEquals(Code.CONTENT_UNAVAILABLE, output.failure);
        assertTrue(content.requests.isEmpty());
    }

    @Test
    void nullPageResponseStopsTheQuestionBeforeInvokingTheModel() {
        content.pages.put("notes", null);
        final CourseQuestionInteractor interactor = new CourseQuestionInteractor(content,
                prompt -> fail("Model must not run with a null Page"), course -> List.of(), output);

        interactor.ask(new CourseQuestionInputData(1, "What do the notes say?", List.of("notes")));

        assertEquals(Code.INVALID_RESPONSE, output.failure);
        assertEquals(List.of("notes"), content.requests);
        assertTrue(output.sources.isEmpty());
    }

    @Test
    void blankPageTextIsReportedAsUnavailable() {
        content.pages.put("notes", new CourseContentGateway.Page(resource(1, "notes", CourseResource.Type.PAGE), " "));
        final CourseQuestionInteractor interactor = new CourseQuestionInteractor(content,
                prompt -> fail("Model must not run with blank reference text"), course -> List.of(), output);

        interactor.ask(new CourseQuestionInputData(1, "What do the notes say?", List.of("notes")));

        assertEquals(Code.CONTENT_UNAVAILABLE, output.failure);
        assertTrue(output.sources.isEmpty());
    }

    @Test
    void presentsTheModelFailureWithoutPartialCitations() {
        content.pages.put("timeline", page(1, "timeline"));
        final QuestionModelGateway model = new QuestionModelGateway() {
            @Override
            public String answer(AnswerPrompt prompt) {
                return fail("Use the streaming overload");
            }

            @Override
            public String answer(AnswerPrompt prompt, Consumer<String> onAnswerDelta) throws CourseQuestionException {
                onAnswerDelta.accept("Partial answer");
                throw new CourseQuestionException(Code.MODEL_UNAVAILABLE);
            }
        };
        final CourseQuestionInteractor interactor = new CourseQuestionInteractor(content, model,
                courseId -> List.of("timeline"), output);

        interactor.ask(new CourseQuestionInputData(1, "When?", List.of()));

        assertEquals(Code.MODEL_UNAVAILABLE, output.failure);
        assertEquals(List.of("Partial answer"), output.deltas);
        assertNull(output.answer);
        assertEquals(List.of(), output.sources);
    }

    @Test
    void keepsCompletedTurnsForFollowUpsAndUsesOnlyCurrentSourcesForCitations() {
        content.pages.put("timeline", page(1, "timeline"));
        content.pages.put("arrival", page(1, "arrival"));
        final CourseQuestionInteractor interactor = new CourseQuestionInteractor(content, prompt -> {
            switch (prompt.getUserParts().get(0)) {
                case "Question\nWhen is the demo?":
                    assertEquals(List.of(), prompt.getHistory());
                    return "Friday at 2 p.m.";
                case "Question\nTry a question that fails":
                    throw new CourseQuestionException(Code.MODEL_UNAVAILABLE);
                default:
                    assertEquals(1, prompt.getHistory().size());
                    final AnswerPrompt.Turn previous = prompt.getHistory().get(0);
                    assertEquals("When is the demo?", previous.question);
                    assertEquals("Friday at 2 p.m.", previous.answer);
                    assertEquals(List.of("Question\nWhen should I arrive for that?",
                            "Reference material\narrival\nReference text"), prompt.getUserParts());
                    return "Ten minutes before the demo.";
            }
        }, courseId -> List.of(), output);

        interactor.ask(new CourseQuestionInputData(1, "When is the demo?", List.of("timeline")));
        interactor.ask(new CourseQuestionInputData(1, "Try a question that fails", List.of("timeline")));
        interactor.ask(new CourseQuestionInputData(1, "When should I arrive for that?", List.of("arrival")));

        assertEquals("Ten minutes before the demo.", output.answer);
        assertEquals(List.of("arrival"), ids(output.sources));
    }

    @Test
    void limitsHistoryAndStartsFreshForAnotherCourseOrInteractor() {
        content.pages.put("one", page(1, "one"));
        content.pages.put("two", page(2, "two"));
        final List<AnswerPrompt> requests = new ArrayList<>();
        final QuestionModelGateway model = prompt -> {
            requests.add(prompt);
            return "Answer";
        };
        final CourseQuestionInteractor interactor = new CourseQuestionInteractor(content, model,
                courseId -> List.of(), output);
        for (int turn = 1; turn <= 8; turn++) {
            interactor.ask(new CourseQuestionInputData(1, "Question " + turn, List.of("one")));
        }
        final List<AnswerPrompt.Turn> recent = requests.get(7).getHistory();
        assertEquals(6, recent.size());
        assertEquals("Question 2", recent.get(0).question);
        assertEquals("Question 7", recent.get(5).question);

        interactor.ask(new CourseQuestionInputData(2, "First in course two", List.of("two")));
        assertEquals(List.of(), requests.get(8).getHistory());
        final CourseQuestionInteractor reopened = new CourseQuestionInteractor(content, model,
                courseId -> List.of(), output);
        reopened.ask(new CourseQuestionInputData(1, "First in a new window", List.of("one")));
        assertEquals(List.of(), requests.get(9).getHistory());
    }

    private static CourseContentGateway.Page page(long courseId, String id) {
        return new CourseContentGateway.Page(resource(courseId, id, CourseResource.Type.PAGE), "Reference text");
    }

    private static CourseResource resource(long courseId, String id, CourseResource.Type type) {
        return new CourseResource(id, courseId, id, type,
                URI.create("https://canvas.example.edu/courses/" + courseId + "/resources/" + id));
    }

    private static List<String> ids(List<CourseQuestionOutputBoundary.Reference> sources) {
        final List<String> ids = new ArrayList<>();
        for (CourseQuestionOutputBoundary.Reference source : sources) {
            ids.add(source.id);
        }
        return ids;
    }

    private static final class FakeContent implements CourseContentGateway {
        private final Map<String, Page> pages = new LinkedHashMap<>();
        private final List<String> requests = new ArrayList<>();
        private final List<Long> catalogRequests = new ArrayList<>();
        private List<CourseResource> catalog = List.of();
        private Code catalogError;

        @Override
        public ResourceListing listContent(long courseId) throws CourseQuestionException {
            catalogRequests.add(courseId);
            if (catalogError != null) {
                throw new CourseQuestionException(catalogError);
            }
            return new ResourceListing(catalog, List.of("Partial catalogue"));
        }

        @Override
        public Page readContent(long courseId, String contentId) throws CourseQuestionException {
            requests.add(contentId);
            final Page page = pages.get(contentId);
            if (page == null && !pages.containsKey(contentId)) {
                throw new CourseQuestionException(Code.CONTENT_UNAVAILABLE);
            }
            return page;
        }
    }

    private static final class CapturedOutput implements CourseQuestionOutputBoundary {
        private List<Reference> pages = List.of();
        private List<String> warnings = List.of();
        private List<Reference> sources = List.of();
        private final List<String> deltas = new ArrayList<>();
        private String answer;
        private Code failure;

        @Override
        public void presentCatalog(List<Reference> pages, List<String> warnings) {
            this.pages = pages;
            this.warnings = warnings;
        }

        @Override
        public void presentAnswerDelta(String delta) {
            deltas.add(delta);
        }

        @Override
        public void presentAnswer(String answer, List<Reference> sources) {
            this.answer = answer;
            this.sources = sources;
        }

        @Override
        public void presentFailure(Code code) {
            failure = code;
        }
    }
}
