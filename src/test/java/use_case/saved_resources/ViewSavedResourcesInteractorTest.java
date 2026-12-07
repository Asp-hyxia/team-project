package use_case.saved_resources;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

class ViewSavedResourcesInteractorTest {
    private final InMemorySavedResourceGateway gateway = new InMemorySavedResourceGateway();
    private final List<ViewSavedResourcesOutputData> outputs = new ArrayList<>();
    private final ViewSavedResourcesInteractor interactor = new ViewSavedResourcesInteractor(gateway, outputs::add);

    private List<String> titles() {
        return outputs.get(0).getResources().stream().map(SavedResourceItem::getTitle).collect(Collectors.toList());
    }

    @Test void emptyStorage() {
        interactor.execute(new ViewSavedResourcesInputData(""));
        assertTrue(outputs.get(0).isSuccessful());
        assertEquals("No saved resources yet.", outputs.get(0).getMessage());
    }

    @Test void ordersByCourseThenTitleWithUnknownCourseLast() {
        gateway.add("a", "Zeta", "CSC207");
        gateway.add("b", "Loose", null);
        gateway.add("c", "alpha", "csc207");
        gateway.add("d", "Lab", "MAT223");
        interactor.execute(null);
        assertEquals(List.of("alpha", "Zeta", "Lab", "Loose"), titles());
        assertEquals("Saved resources: 4.", outputs.get(0).getMessage());
    }

    @Test void filtersTitlesIgnoringCaseAndSpaces() {
        gateway.add("a", "Week 3 Slides", "CSC207");
        gateway.add("b", "Project Timeline", "CSC207");
        interactor.execute(new ViewSavedResourcesInputData("  WEEK "));
        assertEquals(List.of("Week 3 Slides"), titles());
        assertEquals("1 of 2 saved resources match \"WEEK\".", outputs.get(0).getMessage());
    }

    @Test void reportsNoMatches() {
        gateway.add("a", "Week 3 Slides", "CSC207");
        interactor.execute(new ViewSavedResourcesInputData("exam"));
        assertTrue(outputs.get(0).getResources().isEmpty());
        assertEquals("No saved titles match \"exam\".", outputs.get(0).getMessage());
    }

    @Test void reportsStorageFailureMessage() {
        gateway.failure = new IllegalStateException("The local storage file may be damaged.");
        interactor.execute(new ViewSavedResourcesInputData(""));
        assertFalse(outputs.get(0).isSuccessful());
        assertEquals("The local storage file may be damaged.", outputs.get(0).getMessage());
    }

    @Test void reportsUnexpectedFailureGenerically() {
        gateway.failure = new NullPointerException();
        interactor.execute(new ViewSavedResourcesInputData(""));
        assertEquals("Saved resources could not be loaded.", outputs.get(0).getMessage());
    }
}
