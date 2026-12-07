package use_case.saved_resources;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class RemoveSavedResourceInteractorTest {
    private final InMemorySavedResourceGateway gateway = new InMemorySavedResourceGateway();
    private final List<RemoveSavedResourceOutputData> outputs = new ArrayList<>();
    private final RemoveSavedResourceInteractor interactor = new RemoveSavedResourceInteractor(gateway, outputs::add);

    @Test void removesById() {
        gateway.add("a", "Timeline", "CSC207");
        interactor.execute("a");
        assertTrue(outputs.get(0).isSuccessful());
        assertEquals("a", outputs.get(0).getId());
        assertTrue(gateway.resources.isEmpty());
    }

    @Test void rejectsBlankId() {
        interactor.execute(" ");
        assertEquals("The saved resource ID is required.", outputs.get(0).getMessage());
    }

    @Test void reportsUnknownId() {
        interactor.execute("missing");
        assertEquals("The saved resource could not be found.", outputs.get(0).getMessage());
    }

    @Test void reportsStorageFailure() {
        gateway.failure = new IllegalStateException("disk");
        interactor.execute("a");
        assertEquals("The saved resource could not be removed.", outputs.get(0).getMessage());
    }
}
