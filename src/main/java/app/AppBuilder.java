package app;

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
import use_case.question_answering.CourseContentGateway;
import use_case.question_answering.CourseQuestionInteractor;
import use_case.question_answering.QuestionModelGateway;
import view.AskPageView;
import view.BrowseCourseView;
import view.CourseQuestionView;
import view.ResourcesView;

/** Composition root joins existing UC2 resource discovery to UC3 selected-page Q&A. */
public final class AppBuilder {
    private AppBuilder() { }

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
        if (browse != null) {
            BrowseCourseViewModel model = new BrowseCourseViewModel();
            BrowseCoursePresenter presenter = new BrowseCoursePresenter(model);
            BrowseCourseController controller = new BrowseCourseController(browse, presenter, worker,
                    SwingUtilities::invokeLater);
            BrowseCourseView browser = new BrowseCourseView(controller, model);
            if (content == null || questionModel == null) {
                tabs.addTab("Browse course", browser);
            } else {
                tabs.addTab("Browse course", courseWorkspace(browser, model, worker, content, questionModel));
            }
            if (initialCourse != null) { browser.openCourse(initialCourse); }
            return tabs;
        }
        ResourcesViewModel resourceModel = new ResourcesViewModel();
        FindResourcesPresenter resourcePresenter = new FindResourcesPresenter(resourceModel);
        FindResourcesController resourceController = new FindResourcesController(
                new FindResourcesInteractor(resources, resourcePresenter), worker, resourcePresenter);
        ResourcesView resourceView = new ResourcesView(resourceController, resourceModel, "Canvas", row -> {
            AskPageViewModel model = new AskPageViewModel();
            AskPagePresenter presenter = new AskPagePresenter(model);
            AskPageController controller = new AskPageController(
                    new AskPageInteractor(pages, agent, presenter), worker, presenter);
            tabs.setComponentAt(1, new AskPageView(controller, model, row.courseId, row.resourceId));
            tabs.setSelectedIndex(1);
        });
        tabs.addTab("Resources", resourceView);
        JPanel empty = new JPanel();
        empty.add(new JLabel("Select a Canvas Page in Resources, then choose Ask about selected page."));
        tabs.addTab("Page questions", empty);
        resourceView.loadCourses();
        return tabs;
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
            if (courseId == 0 || Long.valueOf(courseId).equals(workspace.getClientProperty("courseId"))) {
                if (workspace.getRightComponent() instanceof CourseQuestionView) {
                    Object previous = workspace.getClientProperty("pageSource");
                    if (!java.util.Objects.equals(previous, state.pageSource)) {
                        workspace.putClientProperty("pageSource", state.pageSource);
                        ((CourseQuestionView) workspace.getRightComponent()).refreshCatalog();
                    }
                }
                return;
            }
            workspace.putClientProperty("courseId", courseId);
            workspace.putClientProperty("pageSource", state.pageSource);
            CourseQuestionViewModel model = new CourseQuestionViewModel();
            CourseQuestionPresenter presenter = new CourseQuestionPresenter(model);
            CourseQuestionInteractor interactor = new CourseQuestionInteractor(content, questionModel,
                    ignored -> List.of(), presenter);
            CourseQuestionController controller = new CourseQuestionController(interactor, worker, presenter);
            int divider = workspace.getDividerLocation();
            workspace.setRightComponent(new CourseQuestionView(controller, model, courseId, "Course questions"));
            workspace.setDividerLocation(divider);
        });
        return workspace;
    }
}
