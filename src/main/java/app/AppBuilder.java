package app;

import data_access.DemoCourseContentGateway;
import data_access.DemoQuestionModelGateway;
import data_access.mcp.McpCourseContentGateway;
import data_access.mcp.McpPageGateway;
import data_access.mcp.McpResourceGateway;
import interface_adapter.ask_page.AskPageController;
import interface_adapter.ask_page.AskPagePresenter;
import interface_adapter.ask_page.AskPageViewModel;
import interface_adapter.browse_course.BrowseCourseController;
import interface_adapter.browse_course.BrowseCoursePresenter;
import interface_adapter.browse_course.BrowseCourseViewModel;
import interface_adapter.course_question.CourseQuestionController;
import interface_adapter.course_question.CourseQuestionPresenter;
import interface_adapter.course_question.CourseQuestionViewModel;
import interface_adapter.find_resources.FindResourcesController;
import interface_adapter.find_resources.FindResourcesPresenter;
import interface_adapter.find_resources.ResourcesViewModel;
import java.awt.event.HierarchyEvent;
import java.util.concurrent.Executor;
import java.util.List;
import javax.swing.JLabel;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import use_case.ask_page.AgentGateway;
import use_case.ask_page.AskPageInteractor;
import use_case.ask_page.PageGateway;
import use_case.browse_course.BrowseCourseInputBoundary;
import use_case.find_resources.FindResourcesInteractor;
import use_case.find_resources.ResourceGateway;
import use_case.mcp.McpToolGateway;
import use_case.question_answering.CourseContentGateway;
import use_case.question_answering.CourseQuestionInteractor;
import use_case.question_answering.QuestionModelGateway;
import view.AskPageView;
import view.BrowseCourseView;
import view.CourseQuestionView;
import view.ResourcesView;
import data_access.local.LocalSavedResourceGateway;
import interface_adapter.saved_resources.SaveResourceController;
import interface_adapter.saved_resources.SaveResourcePresenter;
import interface_adapter.saved_resources.SaveResourceViewModel;
import use_case.saved_resources.SaveResourceInteractor;
import interface_adapter.saved_resources.SavedResourcesController;
import interface_adapter.saved_resources.SavedResourcesPresenter;
import interface_adapter.saved_resources.SavedResourcesViewModel;
import use_case.saved_resources.RemoveSavedResourceInteractor;
import use_case.saved_resources.ViewSavedResourcesInteractor;
import view.SavedResourcesView;

/** Composition root joins existing UC2 resource discovery to UC3 selected-page Q&A. */
public final class AppBuilder {
    private AppBuilder() { }

    public static CourseQuestionView buildUc2Demo(Executor worker) {
        return buildUc2Demo(worker, new DemoQuestionModelGateway(), "UC2 demo: simulated course and AI");
    }

    public static CourseQuestionView buildUc2Demo(Executor worker, QuestionModelGateway model, String title) {
        return questionView(worker, new DemoCourseContentGateway(), model, DemoCourseContentGateway.COURSE_ID,
                title, List.of(DemoCourseContentGateway.TIMELINE_ID));
    }

    public static JTabbedPane buildMcpWorkspace(McpToolGateway tools, AgentGateway agent, Executor worker,
            BrowseCourseInputBoundary browse, QuestionModelGateway questionModel, String initialCourse) {
        return build(new McpResourceGateway(tools), new McpPageGateway(tools), agent, worker, browse,
                browse == null ? null : new McpCourseContentGateway(tools), questionModel, initialCourse);
    }

    public static JTabbedPane build(ResourceGateway resources, PageGateway pages, AgentGateway agent, Executor worker) {
        return build(resources, pages, agent, worker, null);
    }

    public static JTabbedPane build(ResourceGateway resources, PageGateway pages, AgentGateway agent,
                                    Executor worker, BrowseCourseInputBoundary browse) {
        return build(resources, pages, agent, worker, browse, null, null);
    }

    public static JTabbedPane build(ResourceGateway resources, PageGateway pages, AgentGateway agent,
                                    Executor worker, BrowseCourseInputBoundary browse,
                                    CourseContentGateway content, QuestionModelGateway questionModel) {
        return build(resources, pages, agent, worker, browse, content, questionModel, null);
    }

    public static JTabbedPane build(ResourceGateway resources, PageGateway pages, AgentGateway agent,
                                    Executor worker, BrowseCourseInputBoundary browse, CourseContentGateway content,
                                    QuestionModelGateway questionModel, String initialCourse) {
        JTabbedPane tabs = new JTabbedPane();
        ResourcesViewModel resourceModel = new ResourcesViewModel();
        FindResourcesPresenter resourcePresenter = new FindResourcesPresenter(resourceModel);
        FindResourcesController resourceController = new FindResourcesController(
                new FindResourcesInteractor(resources, resourcePresenter), worker, resourcePresenter);
        SaveResourceViewModel saveModel = new SaveResourceViewModel();
        SaveResourcePresenter savePresenter = new SaveResourcePresenter(saveModel);
        LocalSavedResourceGateway savedResourceGateway =
                new LocalSavedResourceGateway();

        SaveResourceController saveController = new SaveResourceController(
                new SaveResourceInteractor(
                        savedResourceGateway,
                        savePresenter
                ),
                worker,
                savePresenter
        );

        SavedResourcesViewModel savedModel =
                new SavedResourcesViewModel();

        SavedResourcesPresenter savedPresenter =
                new SavedResourcesPresenter(savedModel);

        SavedResourcesController savedController =
                new SavedResourcesController(
                        new ViewSavedResourcesInteractor(
                                savedResourceGateway,
                                savedPresenter
                        ),
                        new RemoveSavedResourceInteractor(
                                savedResourceGateway,
                                savedPresenter
                        ),
                        worker,
                        savedPresenter,
                        savedPresenter
                );

        SavedResourcesView savedView =
                new SavedResourcesView(savedController, savedModel);

        ResourcesView resourceView = new ResourcesView(resourceController, resourceModel, "Canvas", row -> {
            AskPageViewModel model = new AskPageViewModel();
            AskPagePresenter presenter = new AskPagePresenter(model);
            AskPageController controller = new AskPageController(
                    new AskPageInteractor(pages, agent, presenter), worker, presenter);
            tabs.setComponentAt(1, new AskPageView(controller, model, row.courseId, row.resourceId));
            tabs.setSelectedIndex(1);
        }, saveController, saveModel);
        saveModel.addListener(event -> {
            SaveResourceViewModel.State state =
                    saveModel.getState();

            if (state.successful) {
                savedController.refresh();
            }
        });
        tabs.addTab("Resources", resourceView);
        JPanel empty = new JPanel();
        empty.add(new JLabel("Select a Canvas Page in Resources, then choose Ask about selected page."));
        tabs.addTab("Page questions", empty);
        if (browse != null) {
            tabs.addTab("Browse course", buildBrowseWorkspace(browse, worker, content, questionModel, initialCourse));
            if (initialCourse != null) {
                tabs.setSelectedIndex(tabs.indexOfTab("Browse course"));
            }
        }
        tabs.addTab("Saved", savedView);
        savedController.refresh();
        resourceView.loadCourses();
        return tabs;
    }

    public static JComponent buildBrowseWorkspace(BrowseCourseInputBoundary browse, Executor worker,
            CourseContentGateway content, QuestionModelGateway questionModel, String initialCourse) {
        BrowseCourseViewModel model = new BrowseCourseViewModel();
        BrowseCoursePresenter presenter = new BrowseCoursePresenter(model);
        BrowseCourseController controller = new BrowseCourseController(browse, presenter, worker,
                SwingUtilities::invokeLater);
        BrowseCourseView browser = new BrowseCourseView(controller, model);
        JComponent workspace = content == null || questionModel == null ? browser
                : courseWorkspace(browser, model, worker, content, questionModel);
        if (initialCourse != null) { browser.openCourse(initialCourse); }
        return workspace;
    }

    private static JSplitPane courseWorkspace(BrowseCourseView browser, BrowseCourseViewModel browseModel,
                                              Executor worker, CourseContentGateway content,
                                              QuestionModelGateway questionModel) {
        JPanel placeholder = new JPanel();
        placeholder.add(new JLabel("Open a course to ask questions."));
        JSplitPane workspace = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, browser, placeholder);
        workspace.setResizeWeight(0.55);
        workspace.addHierarchyListener(event -> {
            if ((event.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0
                    && workspace.isShowing() && workspace.getDividerLocation() < 0) {
                SwingUtilities.invokeLater(() -> workspace.setDividerLocation(0.55));
            }
        });
        workspace.setOneTouchExpandable(true);
        browseModel.addListener(event -> {
            var state = browseModel.state();
            long courseId = state.courseId;
            if (state.loading) { return; }
            if (courseId == 0) { return; }
            if (Long.valueOf(courseId).equals(workspace.getClientProperty("courseId"))) {
                boolean changed = !java.util.Objects.equals(state.pageSource, workspace.getClientProperty("pageSource"))
                        || !Long.valueOf(browseModel.courseRevision()).equals(workspace.getClientProperty("courseRevision"));
                if (changed || "catalog".equals(event.getPropertyName())) {
                    workspace.putClientProperty("pageSource", state.pageSource);
                    workspace.putClientProperty("courseRevision", browseModel.courseRevision());
                    ((CourseQuestionView) workspace.getRightComponent()).refreshCatalog();
                }
                return;
            }
            workspace.putClientProperty("courseId", courseId);
            workspace.putClientProperty("pageSource", state.pageSource);
            workspace.putClientProperty("courseRevision", browseModel.courseRevision());
            int divider = workspace.getDividerLocation();
            workspace.setRightComponent(questionView(worker, content, questionModel, courseId, "Course questions",
                    List.of()));
            workspace.setDividerLocation(divider);
        });
        return workspace;
    }

    private static CourseQuestionView questionView(Executor worker, CourseContentGateway content,
            QuestionModelGateway questionModel, long courseId, String title, List<String> defaultReferences) {
            CourseQuestionViewModel model = new CourseQuestionViewModel();
            CourseQuestionPresenter presenter = new CourseQuestionPresenter(model);
            CourseQuestionInteractor interactor = new CourseQuestionInteractor(content, questionModel,
                    ignored -> defaultReferences, presenter);
            CourseQuestionController controller = new CourseQuestionController(interactor, worker, presenter);
            return new CourseQuestionView(controller, model, courseId, title);
    }
}
