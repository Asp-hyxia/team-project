package use_case.question_answering;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import entity.CourseResource;
import use_case.find_resources.ResourceListing;

class CatalogReferencesTest {
    @Test void streamsBothAnswerPathsWithoutLeakingTheSourceRequest() {
        for (boolean requestExtra : List.of(false, true)) {
            final Fixture fixture = new Fixture();
            final QuestionModelGateway model = new QuestionModelGateway() {
                @Override public String answer(AnswerPrompt prompt) {
                    throw new AssertionError("Expected the streaming entry point");
                }

                @Override public String answer(AnswerPrompt prompt, Consumer<String> delta) {
                    if (requestExtra && fixture.reads.size() == 1) {
                        delta.accept("  [[READ");
                        delta.accept("_SOURCE");
                        delta.accept(":3]]");
                        return "[[READ_SOURCE:3]]";
                    }
                    delta.accept("Answer");
                    delta.accept(" with details");
                    return "Answer with details";
                }
            };
            final var interactor = new CourseQuestionInteractor(fixture, model, course -> List.of(), fixture);
            interactor.ask(new CourseQuestionInputData(42, "What goes in the notes?", List.of("notes")));
            assertEquals(List.of("Answer", " with details"), fixture.deltas);
            assertEquals(requestExtra ? 2 : 1, fixture.citations.size());
            assertNull(fixture.failure);
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void malformedInternalRequestIsNeitherStreamedNorAcceptedAsAnAnswer(boolean offerCandidates) {
        final Fixture fixture = new Fixture();
        final QuestionModelGateway model = new QuestionModelGateway() {
            @Override
            public String answer(AnswerPrompt prompt) {
                return fail("Expected the streaming entry point");
            }

            @Override
            public String answer(AnswerPrompt prompt, Consumer<String> delta) {
                delta.accept("  [[READ");
                delta.accept("_SOURCE 1]]");
                return "  [[READ_SOURCE 1]]";
            }
        };
        final List<String> selected = offerCandidates ? List.of("notes") : List.of("notes", "extra", "file/7");
        final var interactor = new CourseQuestionInteractor(fixture, model, course -> List.of(), fixture);

        interactor.ask(new CourseQuestionInputData(42, "What should I bring?", selected));

        assertEquals(CourseQuestionException.Code.INVALID_RESPONSE, fixture.failure);
        assertTrue(fixture.deltas.isEmpty());
        assertTrue(fixture.citations.isEmpty());
        assertEquals(selected, fixture.reads);
    }

    @Test void automaticSelectionSkipsLockedItemsAndStopsAtTheReadBudget() {
        final Fixture fixture = new Fixture();
        final var interactor = new CourseQuestionInteractor(fixture, prompt -> {
            if (prompt.getSystemInstruction().contains("READ_SOURCE")) {
                return "[[READ_SOURCE:1]]";
            }
            assertEquals(3, prompt.getUserParts().size());
            return "Answer";
        }, course -> List.of(), fixture);

        interactor.ask(new CourseQuestionInputData(42, "Where are the lecture notes?", List.of()));

        assertEquals(List.of("locked", "notes", "file/7"), fixture.reads);
        assertEquals(List.of("notes", "file/7"), fixture.citations);
        assertNull(fixture.failure);
    }

    @Test void guessesOutsideTheCatalogCannotTriggerARead() {
        final Fixture fixture = new Fixture();
        final var interactor = new CourseQuestionInteractor(fixture, prompt -> "[[READ_SOURCE:99]]",
                course -> List.of("notes"), fixture);

        interactor.ask(new CourseQuestionInputData(42, "What should I bring?", List.of("notes")));

        assertEquals(List.of("notes"), fixture.reads);
        assertEquals(CourseQuestionException.Code.INVALID_RESPONSE, fixture.failure);
        assertTrue(fixture.citations.isEmpty());
    }

    @Test
    void usesThePdfExtensionWhenCanvasDoesNotReportAMediaType() {
        final CourseResource pdf = Fixture.resource("file/7", "Syllabus.PDF", CourseResource.Type.FILE, "");
        final Fixture fixture = new Fixture(pdf);
        final var interactor = new CourseQuestionInteractor(fixture, prompt -> {
            assertEquals(List.of("Question\nWhere is the syllabus?", "Reference material\nSyllabus.PDF\nPDF body"),
                    prompt.getUserParts());
            return "See the syllabus.";
        }, course -> List.of(), fixture);

        interactor.ask(new CourseQuestionInputData(42, "Where is the syllabus?", List.of()));

        assertEquals(List.of("file/7"), fixture.reads);
        assertEquals(List.of("file/7"), fixture.citations);
        assertNull(fixture.failure);
    }

    @Test
    void nullPdfResponseIsNotSentToTheModel() {
        final Fixture fixture = new Fixture();
        fixture.returnNullPdf = true;
        final CourseQuestionInteractor interactor = new CourseQuestionInteractor(fixture,
                prompt -> fail("Model must not run with a null PDF"), course -> List.of(), fixture);

        interactor.ask(new CourseQuestionInputData(42, "What does the syllabus say?", List.of("file/7")));

        assertEquals(CourseQuestionException.Code.INVALID_RESPONSE, fixture.failure);
        assertTrue(fixture.citations.isEmpty());
    }

    private static final class Fixture implements CourseContentGateway, PdfReferenceGateway,
            CourseQuestionOutputBoundary {
        private final CourseResource locked = resource("locked", "Lecture notes", CourseResource.Type.PAGE, "");
        private final CourseResource notes = resource("notes", "Notes", CourseResource.Type.PAGE, "");
        private final CourseResource pdf;
        private final CourseResource extra = resource("extra", "Other", CourseResource.Type.PAGE, "");
        private final List<String> reads = new ArrayList<>();
        private final List<String> deltas = new ArrayList<>();
        private List<String> citations = List.of();
        private CourseQuestionException.Code failure;
        private boolean returnNullPdf;

        private Fixture() {
            this(resource("file/7", "Syllabus", CourseResource.Type.FILE, "application/pdf"));
        }

        private Fixture(CourseResource pdf) {
            this.pdf = pdf;
        }

        @Override public ResourceListing listContent(long courseId) {
            return new ResourceListing(List.of(locked, notes, pdf, extra), List.of());
        }

        @Override public Page readContent(long courseId, String id) throws CourseQuestionException {
            reads.add(id);
            if (locked.getId().equals(id)) {
                throw new CourseQuestionException(CourseQuestionException.Code.PERMISSION_DENIED);
            }
            return new Page(notes.getId().equals(id) ? notes : extra, "Page body");
        }

        @Override public Pdf readPdf(long courseId, String id) {
            reads.add(id);
            if (returnNullPdf) {
                return null;
            }
            return new Pdf(pdf, "PDF body", new byte[]{1});
        }

        @Override public void presentCatalog(List<Reference> references, List<String> warnings) { }
        @Override public void presentAnswerDelta(String delta) {
            deltas.add(delta);
        }
        @Override public void presentAnswer(String answer, List<Reference> sources) {
            final List<String> ids = new ArrayList<>();
            sources.forEach(source -> ids.add(source.id));
            citations = ids;
        }

        @Override public void presentFailure(CourseQuestionException.Code code) {
            failure = code;
        }

        private static CourseResource resource(String id, String title, CourseResource.Type type, String mediaType) {
            return new CourseResource(id, 42, title, type, URI.create("https://canvas.example/courses/42/" + id),
                    List.of(), mediaType);
        }
    }
}
