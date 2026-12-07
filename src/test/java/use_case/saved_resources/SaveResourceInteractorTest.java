package use_case.saved_resources;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.util.List;

import org.junit.jupiter.api.Test;

import entity.SavedResource;

class SaveResourceInteractorTest {

    private static final URI URL =
            URI.create("https://canvas.example.edu/courses/7/pages/syllabus");

    private static final class Output implements SaveResourceOutputBoundary {
        SaveResourceOutputData data;

        @Override
        public void present(SaveResourceOutputData output) {
            data = output;
        }
    }

    private static final class Gateway implements SavedResourceGateway {
        int saveCalls;
        String receivedTitle;
        URI receivedUrl;
        Long receivedCourseId;
        String receivedCourseName;
        SaveResult result = new SaveResult(null, false);
        RuntimeException failure;

        @Override
        public SaveResult save(String title, URI sourceUrl, Long courseId, String courseName) {
            saveCalls++;
            if (failure != null) {
                throw failure;
            }
            receivedTitle = title;
            receivedUrl = sourceUrl;
            receivedCourseId = courseId;
            receivedCourseName = courseName;
            return result;
        }

        @Override
        public List<SavedResource> findAll() {
            return List.of();
        }

        @Override
        public boolean updateNote(String id, String note) {
            return false;
        }

        @Override
        public boolean delete(String id) {
            return false;
        }
    }

    private final Gateway gateway = new Gateway();
    private final Output output = new Output();
    private final SaveResourceInteractor interactor = new SaveResourceInteractor(gateway, output);

    @Test
    void savesResourceAndPassesCourseInformationToGateway() {
        interactor.execute(new SaveResourceInputData("  Course syllabus  ", URL, 7L, "CSC207"));

        assertEquals(1, gateway.saveCalls);
        assertEquals("Course syllabus", gateway.receivedTitle);
        assertEquals(URL, gateway.receivedUrl);
        assertEquals(7L, gateway.receivedCourseId);
        assertEquals("CSC207", gateway.receivedCourseName);
        assertTrue(output.data.isSuccessful());
        assertFalse(output.data.isAlreadySaved());
        assertEquals("Resource saved.", output.data.getMessage());
    }

    @Test
    void presentsAlreadySavedResult() {
        gateway.result = new SaveResult(null, true);

        interactor.execute(new SaveResourceInputData("Syllabus", URL));

        assertTrue(output.data.isSuccessful());
        assertTrue(output.data.isAlreadySaved());
        assertEquals("This resource is already saved.", output.data.getMessage());
    }

    @Test
    void rejectsInvalidInputWithoutCallingGateway() {
        interactor.execute(null);

        assertEquals(0, gateway.saveCalls);
        assertFalse(output.data.isSuccessful());
        assertEquals("Title and source URL are required.", output.data.getMessage());
    }

    @Test
    void rejectsBlankTitle() {
        interactor.execute(new SaveResourceInputData("   ", URL));

        assertEquals(0, gateway.saveCalls);
        assertFalse(output.data.isSuccessful());
    }

    @Test
    void rejectsMissingUrl() {
        interactor.execute(new SaveResourceInputData("Syllabus", null));

        assertEquals(0, gateway.saveCalls);
        assertFalse(output.data.isSuccessful());
    }

    @Test
    void rejectsInvalidCourseId() {
        interactor.execute(new SaveResourceInputData("Syllabus", URL, 0L, "CSC207"));

        assertEquals(0, gateway.saveCalls);
        assertFalse(output.data.isSuccessful());
    }

    @Test
    void canonicalizesLinkBeforeSaving() {
        interactor.execute(new SaveResourceInputData("Syllabus",
                URI.create("https://Canvas.Example.edu/courses/7/pages/syllabus/?module_item_id=9#top"),
                7L, "CSC207"));

        assertTrue(output.data.isSuccessful());
        assertEquals(URL, gateway.receivedUrl);
    }

    @Test
    void savesCanonicalNonDefaultPortAndPresentsTheStoredResource() {
        final URI canonical = URI.create("https://canvas.example.edu:8443/courses/7/pages/syllabus");
        final SavedResource saved = new SavedResource("saved-7", "Syllabus", canonical);
        gateway.result = new SaveResult(saved, false);

        interactor.execute(new SaveResourceInputData("Syllabus", URI.create(canonical + "/?preview=1")));

        assertEquals(canonical, gateway.receivedUrl);
        assertEquals(saved, output.data.getResource());
    }

    @Test
    void missingFailureMessageUsesTheDefaultSaveError() {
        gateway.result = SaveResult.failure(" ");

        interactor.execute(new SaveResourceInputData("Syllabus", URL));

        assertFalse(output.data.isSuccessful());
        assertEquals("The resource could not be saved.", output.data.getMessage());
    }

    @Test
    void legacySavedItemDoesNotRequireACourseId() {
        final SavedResourceItem item = new SavedResourceItem("saved-7", "Syllabus", URL, "Unknown", "");

        assertNull(item.getCourseId());
        assertEquals(URL, item.getSourceUrl());
    }

    @Test
    void rejectsNonHttpsLink() {
        interactor.execute(new SaveResourceInputData("Syllabus",
                URI.create("http://canvas.example.edu/courses/7/pages/syllabus")));

        assertEquals(0, gateway.saveCalls);
        assertEquals("Only HTTPS Canvas links can be saved.", output.data.getMessage());
    }

    @Test
    void rejectsLinkWithUserInfo() {
        interactor.execute(new SaveResourceInputData("Syllabus",
                URI.create("https://someone@canvas.example.edu/courses/7/pages/syllabus")));

        assertEquals(0, gateway.saveCalls);
        assertFalse(output.data.isSuccessful());
    }

    @Test
    void presentsStorageFailureFromGateway() {
        gateway.result = SaveResult.failure("Saved resources could not be written locally.");

        interactor.execute(new SaveResourceInputData("Syllabus", URL));

        assertFalse(output.data.isSuccessful());
        assertEquals("Saved resources could not be written locally.", output.data.getMessage());
    }

    @Test
    void reportsUnexpectedGatewayException() {
        gateway.failure = new IllegalStateException("disk");

        interactor.execute(new SaveResourceInputData("Syllabus", URL));

        assertFalse(output.data.isSuccessful());
        assertEquals("The resource could not be saved.", output.data.getMessage());
    }
}
