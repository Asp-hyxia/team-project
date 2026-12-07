package data_access.local;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import entity.SavedResource;
import use_case.saved_resources.SaveResult;

class LocalSavedResourceGatewayTest {

    @TempDir
    Path temporaryDirectory;

    private Path file() {
        return temporaryDirectory.resolve("saved-resources.json");
    }

    @Test
    void savesResourceAndLoadsItAfterReopeningGateway() {
        final URI url = URI.create("https://canvas.example.edu/courses/7/pages/syllabus");
        final LocalSavedResourceGateway first = new LocalSavedResourceGateway(file());

        final SaveResult result = first.save("Course syllabus", url, 7L, "CSC207");

        assertTrue(result.isSuccessful());
        assertFalse(result.isAlreadySaved());
        assertNotNull(result.getResource());
        assertEquals("Course syllabus", result.getResource().getTitle());
        assertEquals(7L, result.getResource().getCourseId());
        assertEquals("CSC207", result.getResource().getCourseName());

        final List<SavedResource> resources = new LocalSavedResourceGateway(file()).findAll();

        assertEquals(1, resources.size());
        assertEquals("Course syllabus", resources.get(0).getTitle());
        assertEquals(url, resources.get(0).getSourceUrl());
        assertEquals(7L, resources.get(0).getCourseId());
        assertEquals("CSC207", resources.get(0).getCourseName());
    }

    @Test
    void doesNotSaveTheSameUrlTwice() {
        final URI url = URI.create("https://canvas.example.edu/courses/7/pages/syllabus");
        final LocalSavedResourceGateway gateway = new LocalSavedResourceGateway(file());

        final SaveResult first = gateway.save("First title", url, 7L, "CSC207");
        gateway.updateNote(first.getResource().getId(), "Keep this note.");

        final SaveResult duplicate = gateway.save("Different title", url, 7L, "CSC207");

        assertTrue(duplicate.isSuccessful());
        assertTrue(duplicate.isAlreadySaved());
        assertEquals(first.getResource().getId(), duplicate.getResource().getId());
        assertEquals(1, gateway.findAll().size());

        // The original resource, including its note, remains unchanged.
        final SavedResource saved = gateway.findAll().get(0);
        assertEquals("First title", saved.getTitle());
        assertEquals("Keep this note.", saved.getNote());
    }

    @Test
    void updatesAndClearsNote() {
        final URI url = URI.create("https://canvas.example.edu/courses/7/pages/week-1");
        final LocalSavedResourceGateway gateway = new LocalSavedResourceGateway(file());
        final SavedResource resource = gateway.save("Week 1", url, 7L, "CSC207").getResource();

        assertTrue(gateway.updateNote(resource.getId(), "Review this page."));
        assertEquals("Review this page.", gateway.findAll().get(0).getNote());

        assertTrue(gateway.updateNote(resource.getId(), ""));
        assertEquals("", gateway.findAll().get(0).getNote());

        assertFalse(gateway.updateNote("missing-id", "x"));
    }

    @Test
    void deletesResourceAndPersistsDeletion() {
        final URI url = URI.create("https://canvas.example.edu/pages/to-delete");
        final LocalSavedResourceGateway gateway = new LocalSavedResourceGateway(file());
        final SavedResource resource = gateway.save("Temporary page", url, null, "").getResource();

        assertTrue(gateway.delete(resource.getId()));
        assertTrue(gateway.findAll().isEmpty());

        final LocalSavedResourceGateway reopened = new LocalSavedResourceGateway(file());
        assertTrue(reopened.findAll().isEmpty());
        assertFalse(reopened.delete(resource.getId()));
    }

    @Test
    void separateGatewayInstancesDoNotOverwriteEachOther() {
        final LocalSavedResourceGateway first = new LocalSavedResourceGateway(file());
        final LocalSavedResourceGateway second = new LocalSavedResourceGateway(file());

        first.save("First resource", URI.create("https://canvas.example.edu/pages/first"), null, "");
        second.save("Second resource", URI.create("https://canvas.example.edu/pages/second"), null, "");

        final List<SavedResource> resources = new LocalSavedResourceGateway(file()).findAll();

        assertEquals(2, resources.size());
        assertTrue(resources.stream().anyMatch(r -> r.getTitle().equals("First resource")));
        assertTrue(resources.stream().anyMatch(r -> r.getTitle().equals("Second resource")));
        assertEquals(2, first.findAll().size());
    }

    @Test
    void missingCourseNameBecomesUnknownCourse() {
        final LocalSavedResourceGateway gateway = new LocalSavedResourceGateway(file());

        final SavedResource resource = gateway.save("Page without course",
                URI.create("https://canvas.example.edu/pages/orphan"), null, "").getResource();

        assertEquals(SavedResource.UNKNOWN_COURSE, resource.getCourseName());
    }

    @Test
    void damagedFileIsReportedInsteadOfShownAsEmpty() throws IOException {
        Files.writeString(file(), "not json");
        final LocalSavedResourceGateway gateway = new LocalSavedResourceGateway(file());

        assertThrows(IllegalStateException.class, gateway::findAll);
        assertThrows(IllegalStateException.class, () -> gateway.delete("x"));
        assertThrows(IllegalStateException.class, () -> gateway.updateNote("x", "note"));

        final SaveResult result = gateway.save("Page",
                URI.create("https://canvas.example.edu/pages/a"), null, "");
        assertFalse(result.isSuccessful());
        // The damaged file must not be overwritten.
        assertEquals("not json", Files.readString(file()));
    }

    @Test
    void duplicateLinksInFileAreCleanedOnLoad() throws IOException {
        final String entry = "{\"id\":\"%s\",\"title\":\"%s\","
                + "\"sourceUrl\":\"https://canvas.example.edu/pages/a\","
                + "\"courseId\":7,\"courseName\":\"CSC207\",\"note\":\"\"}";
        Files.writeString(file(), "[" + String.format(entry, "1", "First") + ","
                + String.format(entry, "2", "Copy") + "]");

        final List<SavedResource> resources = new LocalSavedResourceGateway(file()).findAll();

        assertEquals(1, resources.size());
        assertEquals("First", resources.get(0).getTitle());
        assertFalse(Files.readString(file()).contains("Copy"));
    }
}