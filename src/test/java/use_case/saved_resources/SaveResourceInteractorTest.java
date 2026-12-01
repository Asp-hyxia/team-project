package use_case.saved_resources;

import java.net.URI;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SaveResourceInteractorTest {

    private static final URI URL =
            URI.create("https://canvas.example.edu/courses/7/pages/syllabus");

    private static final class Output
            implements SaveResourceOutputBoundary {

        SaveResourceOutputData data;

        @Override
        public void present(SaveResourceOutputData output) {
            data = output;
        }
    }

    private static final class Gateway
            implements SavedResourceGateway {

        int saveCalls;
        String receivedTitle;
        URI receivedUrl;
        Long receivedCourseId;
        String receivedCourseName;
        SaveResult result = new SaveResult(null, false);

        @Override
        public SaveResult save(String title, URI sourceUrl) {
            saveCalls++;
            return result;
        }

        @Override
        public SaveResult save(
                String title,
                URI sourceUrl,
                Long courseId,
                String courseName) {
            saveCalls++;
            receivedTitle = title;
            receivedUrl = sourceUrl;
            receivedCourseId = courseId;
            receivedCourseName = courseName;
            return result;
        }

        @Override
        public List<entity.SavedResource> findAll() {
            return List.of();
        }

        @Override
        public boolean delete(String id) {
            return false;
        }
    }

    @Test
    void savesResourceAndPassesCourseInformationToGateway() {
        Gateway gateway = new Gateway();
        Output output = new Output();

        SaveResourceInteractor interactor =
                new SaveResourceInteractor(gateway, output);

        interactor.execute(
                new SaveResourceInputData(
                        "  Course syllabus  ",
                        URL,
                        7L,
                        "CSC207"
                )
        );

        assertEquals(1, gateway.saveCalls);
        assertEquals("Course syllabus", gateway.receivedTitle);
        assertEquals(URL, gateway.receivedUrl);
        assertEquals(7L, gateway.receivedCourseId);
        assertEquals("CSC207", gateway.receivedCourseName);

        assertTrue(output.data.successful);
        assertFalse(output.data.alreadySaved);
        assertEquals("Resource saved.", output.data.message);
    }

    @Test
    void presentsAlreadySavedResult() {
        Gateway gateway = new Gateway();
        gateway.result = new SaveResult(null, true);
        Output output = new Output();

        SaveResourceInteractor interactor =
                new SaveResourceInteractor(gateway, output);

        interactor.execute(
                new SaveResourceInputData("Syllabus", URL)
        );

        assertTrue(output.data.successful);
        assertTrue(output.data.alreadySaved);
        assertEquals(
                "This resource is already saved.",
                output.data.message
        );
    }

    @Test
    void rejectsInvalidInputWithoutCallingGateway() {
        Gateway gateway = new Gateway();
        Output output = new Output();

        SaveResourceInteractor interactor =
                new SaveResourceInteractor(gateway, output);

        interactor.execute(null);

        assertEquals(0, gateway.saveCalls);
        assertFalse(output.data.successful);
        assertEquals(
                "Title and source URL are required.",
                output.data.message
        );
    }

    @Test
    void rejectsBlankTitle() {
        Gateway gateway = new Gateway();
        Output output = new Output();

        SaveResourceInteractor interactor =
                new SaveResourceInteractor(gateway, output);

        interactor.execute(
                new SaveResourceInputData("   ", URL)
        );

        assertEquals(0, gateway.saveCalls);
        assertFalse(output.data.successful);
    }

    @Test
    void rejectsMissingUrl() {
        Gateway gateway = new Gateway();
        Output output = new Output();

        SaveResourceInteractor interactor =
                new SaveResourceInteractor(gateway, output);

        interactor.execute(
                new SaveResourceInputData("Syllabus", null)
        );

        assertEquals(0, gateway.saveCalls);
        assertFalse(output.data.successful);
    }

    @Test
    void rejectsInvalidCourseId() {
        Gateway gateway = new Gateway();
        Output output = new Output();

        SaveResourceInteractor interactor =
                new SaveResourceInteractor(gateway, output);

        interactor.execute(
                new SaveResourceInputData("Syllabus", URL, 0L, "CSC207")
        );

        assertEquals(0, gateway.saveCalls);
        assertFalse(output.data.successful);
    }
}
