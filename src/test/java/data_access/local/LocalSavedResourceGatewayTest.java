package data_access.local;

import entity.SavedResource;
import java.net.URI;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import use_case.saved_resources.SaveResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LocalSavedResourceGatewayTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void savesResourceAndLoadsItAfterReopeningGateway() {
        Path file = temporaryDirectory.resolve("saved-resources.json");
        URI url = URI.create("https://canvas.example.edu/courses/7/pages/syllabus");

        LocalSavedResourceGateway first =
                new LocalSavedResourceGateway(file);

        SaveResult result = first.save(
                "Course syllabus",
                url,
                7L,
                "CSC207"
        );

        assertTrue(result.isSuccessful());
        assertFalse(result.isAlreadySaved());
        assertNotNull(result.getResource());
        assertEquals("Course syllabus", result.getResource().getTitle());
        assertEquals(7L, result.getResource().getCourseId());
        assertEquals("CSC207", result.getResource().getCourseName());

        LocalSavedResourceGateway reopened =
                new LocalSavedResourceGateway(file);

        List<SavedResource> resources = reopened.findAll();

        assertEquals(1, resources.size());
        assertEquals("Course syllabus", resources.get(0).getTitle());
        assertEquals(url, resources.get(0).getSourceUrl());
        assertEquals(7L, resources.get(0).getCourseId());
        assertEquals("CSC207", resources.get(0).getCourseName());
    }

    @Test
    void doesNotSaveTheSameUrlTwice() {
        Path file = temporaryDirectory.resolve("saved-resources.json");
        URI url = URI.create("https://canvas.example.edu/courses/7/pages/syllabus");

        LocalSavedResourceGateway gateway =
                new LocalSavedResourceGateway(file);

        SaveResult first = gateway.save("First title", url);
        gateway.updateNote(first.getResource().getId(), "Keep this note.");

        SaveResult duplicate = gateway.save("Different title", url);

        assertTrue(duplicate.isSuccessful());
        assertTrue(duplicate.isAlreadySaved());
        assertEquals(first.getResource().getId(),
                duplicate.getResource().getId());
        assertEquals(1, gateway.findAll().size());

        // The original resource, including its note, remains unchanged.
        SavedResource saved = gateway.findAll().get(0);
        assertEquals("First title", saved.getTitle());
        assertEquals("Keep this note.", saved.getNote());
    }

    @Test
    void updatesAndClearsNote() {
        Path file = temporaryDirectory.resolve("saved-resources.json");
        URI url = URI.create("https://canvas.example.edu/courses/7/pages/week-1");

        LocalSavedResourceGateway gateway =
                new LocalSavedResourceGateway(file);

        SavedResource resource = gateway.save("Week 1", url)
                .getResource();

        assertTrue(gateway.updateNote(resource.getId(), "Review this page."));
        assertEquals(
                "Review this page.",
                gateway.findAll().get(0).getNote()
        );

        assertTrue(gateway.clearNote(resource.getId()));
        assertEquals("", gateway.findAll().get(0).getNote());
    }

    @Test
    void searchesTitlesWithoutCaseSensitivity() {
        Path file = temporaryDirectory.resolve("saved-resources.json");

        LocalSavedResourceGateway gateway =
                new LocalSavedResourceGateway(file);

        gateway.save(
                "Introduction to Arrays",
                URI.create("https://canvas.example.edu/pages/arrays")
        );
        gateway.save(
                "Binary Search Trees",
                URI.create("https://canvas.example.edu/pages/trees")
        );

        assertEquals(
                1,
                gateway.findByTitle("ARRAYS").size()
        );
        assertEquals(
                1,
                gateway.findByTitle("trees").size()
        );
        assertEquals(
                2,
                gateway.findByTitle("").size()
        );
    }

    @Test
    void deletesResourceAndPersistsDeletion() {
        Path file = temporaryDirectory.resolve("saved-resources.json");
        URI url = URI.create("https://canvas.example.edu/pages/to-delete");

        LocalSavedResourceGateway gateway =
                new LocalSavedResourceGateway(file);

        SavedResource resource = gateway.save("Temporary page", url)
                .getResource();

        assertTrue(gateway.delete(resource.getId()));
        assertTrue(gateway.findAll().isEmpty());

        LocalSavedResourceGateway reopened =
                new LocalSavedResourceGateway(file);

        assertTrue(reopened.findAll().isEmpty());
        assertFalse(reopened.delete(resource.getId()));
    }

    @Test
    void separateGatewayInstancesDoNotOverwriteEachOther() {
        Path file = temporaryDirectory.resolve("saved-resources.json");

        LocalSavedResourceGateway first =
                new LocalSavedResourceGateway(file);
        LocalSavedResourceGateway second =
                new LocalSavedResourceGateway(file);

        first.save(
                "First resource",
                URI.create("https://canvas.example.edu/pages/first")
        );

        second.save(
                "Second resource",
                URI.create("https://canvas.example.edu/pages/second")
        );

        LocalSavedResourceGateway reopened =
                new LocalSavedResourceGateway(file);

        List<SavedResource> resources = reopened.findAll();

        assertEquals(2, resources.size());
        assertTrue(resources.stream().anyMatch(
                resource -> resource.getTitle().equals("First resource")
        ));
        assertTrue(resources.stream().anyMatch(
                resource -> resource.getTitle().equals("Second resource")
        ));
    }

    @Test
    void missingCourseNameBecomesUnknownCourse() {
        Path file = temporaryDirectory.resolve("saved-resources.json");

        LocalSavedResourceGateway gateway =
                new LocalSavedResourceGateway(file);

        SavedResource resource = gateway.save(
                "Page without course",
                URI.create("https://canvas.example.edu/pages/orphan"),
                null,
                ""
        ).getResource();

        assertEquals(
                SavedResource.UNKNOWN_COURSE,
                resource.getCourseName()
        );
    }
}