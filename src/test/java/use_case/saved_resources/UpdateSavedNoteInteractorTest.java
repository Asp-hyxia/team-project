package use_case.saved_resources;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class UpdateSavedNoteInteractorTest {
    private final InMemorySavedResourceGateway gateway = new InMemorySavedResourceGateway();
    private final List<UpdateSavedNoteOutputData> outputs = new ArrayList<>();
    private final UpdateSavedNoteInteractor interactor = new UpdateSavedNoteInteractor(gateway, outputs::add);

    @Test void savesStrippedNote() {
        gateway.add("a", "Timeline", "CSC207");
        interactor.execute(new UpdateSavedNoteInputData("a", "  check demo date \n"));
        assertTrue(outputs.get(0).isSuccessful());
        assertEquals("check demo date", outputs.get(0).getNote());
        assertEquals("a", outputs.get(0).getId());
        assertEquals("Note saved.", outputs.get(0).getMessage());
        assertEquals("check demo date", gateway.resources.get(0).getNote());
    }

    @Test void nullNoteClears() {
        gateway.add("a", "Timeline", "CSC207");
        interactor.execute(new UpdateSavedNoteInputData("a", null));
        assertEquals("Note cleared.", outputs.get(0).getMessage());
    }

    @Test void rejectsMissingId() {
        interactor.execute(null);
        interactor.execute(new UpdateSavedNoteInputData(null, "x"));
        interactor.execute(new UpdateSavedNoteInputData(" ", "x"));
        assertEquals(3, outputs.size());
        outputs.forEach(output -> assertFalse(output.isSuccessful()));
    }

    @Test void rejectsTooLongNote() {
        gateway.add("a", "Timeline", "CSC207");
        interactor.execute(new UpdateSavedNoteInputData("a", "x".repeat(UpdateSavedNoteInteractor.MAX_NOTE_LENGTH + 1)));
        assertFalse(outputs.get(0).isSuccessful());
        assertEquals("", gateway.resources.get(0).getNote());
    }

    @Test void reportsUnknownId() {
        interactor.execute(new UpdateSavedNoteInputData("missing", "x"));
        assertEquals("The saved resource could not be found.", outputs.get(0).getMessage());
    }

    @Test void reportsStorageFailure() {
        gateway.failure = new IllegalStateException("disk");
        interactor.execute(new UpdateSavedNoteInputData("a", "x"));
        assertEquals("The note could not be saved.", outputs.get(0).getMessage());
    }
}
