package interface_adapter.course_question;

import java.util.ArrayList;
import java.util.List;

import use_case.question_answering.CourseQuestionException.Code;
import use_case.question_answering.CourseQuestionOutputBoundary;
import use_case.question_answering.SavedReferenceSelection;

public final class CourseQuestionPresenter implements CourseQuestionOutputBoundary {
    private final CourseQuestionViewModel viewModel;

    public CourseQuestionPresenter(CourseQuestionViewModel viewModel) {
        this.viewModel = viewModel;
    }

    @Override
    public void presentCatalog(List<Reference> pages, List<String> warnings) {
        final List<CourseQuestionViewModel.PageOption> options = new ArrayList<>();
        for (Reference page : pages) {
            options.add(new CourseQuestionViewModel.PageOption(page.id, page.title, page.locations));
        }
        String result = pages.isEmpty() ? "No Page or PDF references are available." : "Enter a question about the course.";
        if (!warnings.isEmpty()) {
            result += "\n\n" + String.join("\n", warnings);
        }
        viewModel.setState(new CourseQuestionViewModel.State(options, result));
    }

    @Override
    public void presentAnswerDelta(String delta) {
        viewModel.appendAnswerDelta(delta);
    }

    @Override
    public void presentAnswer(String answer, List<Reference> sources) {
        final List<CourseQuestionViewModel.Citation> citations = new ArrayList<>();
        for (Reference source : sources) {
            citations.add(new CourseQuestionViewModel.Citation(source.title, source.url));
        }
        viewModel.setState(new CourseQuestionViewModel.State(viewModel.getState().pages, answer, citations));
    }

    @Override
    public void presentFailure(Code code) {
        switch (code) {
            case INVALID_INPUT: showResult("Enter a valid question."); break;
            case NO_REFERENCES: showResult("No readable course references are available."); break;
            case TOO_MANY_REFERENCES: showResult("Use at most three references, including course defaults."); break;
            case PERMISSION_DENIED: showResult("This course or Page is not accessible."); break;
            case CONTENT_UNAVAILABLE: showResult("A requested Page is unavailable."); break;
            case MODEL_UNAVAILABLE: showResult("The model is unavailable. Please retry."); break;
            case INVALID_RESPONSE: showResult("Could not use the response from the content or model adapter."); break;
            default: showResult("The request could not be completed. Please retry.");
        }
    }

    private void showResult(String result) {
        viewModel.setState(new CourseQuestionViewModel.State(viewModel.getState().pages, result));
    }

    static CourseQuestionViewModel.SavedSelection presentSavedSelection(SavedReferenceSelection selection,
            List<CourseQuestionViewModel.SavedReference> resources) {
        final List<String> messages = new ArrayList<>();
        if (selection.overLimit) {
            messages.add("Use at most three references, including course defaults.");
        }
        else if (!selection.referenceIds.isEmpty()) {
            messages.add("Saved references selected in Course questions.");
        }
        for (var resource : resources) {
            final var issue = selection.rejected.get(resource.sourceUrl);
            if (issue == SavedReferenceSelection.Issue.DIFFERENT_COURSE) {
                messages.add("Open the course for “" + resource.title + "” to use it.");
            }
            else if (issue == SavedReferenceSelection.Issue.UNAVAILABLE) {
                messages.add("“" + resource.title + "” is unavailable as a reference in the open course.");
            }
        }
        return new CourseQuestionViewModel.SavedSelection(selection.referenceIds, String.join(" ", messages));
    }
}
