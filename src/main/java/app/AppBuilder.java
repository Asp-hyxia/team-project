package app;

import data_access.DemoCourseContentGateway;
import data_access.DemoQuestionModelGateway;
import data_access.deepseek.DeepSeekAcademicAnalysisGateway;
import data_access.local.LocalSavedResourceGateway;
import data_access.InMemoryAnnouncementCatalog;
import data_access.JsoupAnnouncementTextExtractor;
import data_access.mcp.McpCourseContentGateway;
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
import interface_adapter.saved_resources.SaveResourceController;
import interface_adapter.saved_resources.SaveResourcePresenter;
import interface_adapter.saved_resources.SaveResourceViewModel;
import interface_adapter.saved_resources.SavedResourcesController;
import interface_adapter.saved_resources.SavedResourcesPresenter;
import interface_adapter.saved_resources.SavedResourcesViewModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.HierarchyEvent;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.BiConsumer;
import java.util.function.LongFunction;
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
import use_case.saved_resources.RemoveSavedResourceInteractor;
import use_case.saved_resources.SaveResourceInteractor;
import use_case.saved_resources.SavedResourceGateway;
import use_case.saved_resources.ViewSavedResourcesInteractor;
import view.AskPageView;
import view.BrowseCourseView;
import view.CourseQuestionView;
import view.ResourcesView;
import view.SavedResourcesView;
import use_case.saved_resources.UpdateSavedNoteInteractor;
import data_access.JsonTaskRepository;
import interface_adapter.manage_task.ManageTaskController;
import interface_adapter.manage_task.ManageTaskPresenter;
import interface_adapter.manage_task.ManageTaskViewModel;
import interface_adapter.saved_resources.SavedReferenceHandoff;
import interface_adapter.saved_resources.SavedResourceViewData;
import use_case.manage_task.ManageTaskInteractor;
import use_case.manage_task.TaskHandoffInteractor;
import use_case.manage_task.TaskHandoffInputBoundary;
import view.ManageTaskView;
import interface_adapter.deadline_briefing.DeadlineBriefingController;
import interface_adapter.deadline_briefing.DeadlineBriefingPresenter;
import interface_adapter.deadline_briefing.DeadlineBriefingViewModel;
import interface_adapter.summarize_announcements.SummarizeAnnouncementsController;
import interface_adapter.summarize_announcements.SummarizeAnnouncementsPresenter;
import interface_adapter.summarize_announcements.SummarizeAnnouncementsViewModel;
import interface_adapter.import_tasks.AnnouncementTaskImportController;
import interface_adapter.import_tasks.ImportTasksPresenter;
import interface_adapter.import_tasks.ImportTasksViewModel;
import interface_adapter.announcements.AnnouncementsController;
import interface_adapter.announcements.AnnouncementsPresenter;
import interface_adapter.announcements.AnnouncementsViewModel;

import use_case.deadline_briefing.DeadlineGateway;
import use_case.deadline_briefing.DeadlineTaskGateway;
import use_case.deadline_briefing.CalendarSourceGateway;
import use_case.deadline_briefing.CalendarSourceCollector;
import use_case.academic_analysis.CalendarGeneration;
import use_case.deadline_briefing.DeadlineBriefingInteractor;
import use_case.announcements.AnnouncementCatalog;
import use_case.announcements.AnnouncementGateway;
import use_case.announcements.AnnouncementTextExtractor;
import use_case.announcements.AnnouncementsInteractor;
import use_case.import_tasks.ImportTasksInteractor;
import use_case.summarize_announcements.SummarizeAnnouncementsInteractor;
import use_case.academic_analysis.AcademicAnalysisException;
import use_case.academic_analysis.AnnouncementAnalysis;
import interface_adapter.deadline_briefing.DeadlineTaskImportController;
import interface_adapter.deadline_briefing.DeadlineTaskImportPresenter;
import use_case.deadline_briefing.DeadlineTaskImportInteractor;
import use_case.manage_task.TaskRepository;

import view.DeadlineBriefingView;
import view.AnnouncementsView;





/** Composes the course workspace, question panel, and saved resources. */
public final class AppBuilder {
    private AppBuilder() { }

    public static CourseQuestionView buildUc2Demo(Executor worker) {
        return buildUc2Demo(worker, new DemoQuestionModelGateway(), "UC2 demo: simulated course and AI");
    }

    public static CourseQuestionView buildUc2Demo(Executor worker, QuestionModelGateway model, String title) {
        return questionView(worker, new DemoCourseContentGateway(), model, DemoCourseContentGateway.COURSE_ID,
                title, ignored -> List.of(DemoCourseContentGateway.TIMELINE_ID), null);
    }

    public static JTabbedPane buildMcpWorkspace(McpToolGateway tools, Executor worker,
            BrowseCourseInputBoundary browse, QuestionModelGateway questionModel, String initialCourse,
            LongFunction<List<String>> defaults) {
        JTabbedPane tabs = buildMcpWorkspace(
                tools, worker, browse, questionModel,
                initialCourse, defaults,
                new LocalSavedResourceGateway());

        tabs.addTab("To-Do", taskView(worker));
        return tabs;
    }

    public static JTabbedPane buildMcpWorkspace(
            McpToolGateway tools,
            Executor worker,
            BrowseCourseInputBoundary browse,
            QuestionModelGateway questionModel,
            String initialCourse,
            LongFunction<List<String>> defaults,
            ResourceGateway resources,
            DeadlineGateway deadlines) {

        return buildMcpWorkspace(tools, worker, browse, questionModel, initialCourse, defaults,
                resources, deadlines, null);
    }

    public static JTabbedPane buildMcpWorkspace(
            McpToolGateway tools,
            Executor worker,
            BrowseCourseInputBoundary browse,
            QuestionModelGateway questionModel,
            String initialCourse,
            LongFunction<List<String>> defaults,
            ResourceGateway resources,
            DeadlineGateway deadlines,
            AnnouncementGateway announcements) {

        return buildMcpWorkspace(tools, worker, browse, questionModel, initialCourse, defaults,
                resources, deadlines, announcements, sharedAcademicGateway());
    }

    static JTabbedPane buildMcpWorkspace(McpToolGateway tools, Executor worker, BrowseCourseInputBoundary browse,
            QuestionModelGateway questionModel, String initialCourse, LongFunction<List<String>> defaults,
            ResourceGateway resources, DeadlineGateway deadlines, AnnouncementGateway announcements,
            DeepSeekAcademicAnalysisGateway academicGateway) {

        final ResourcesViewModel resourceModel = new ResourcesViewModel();
        final Runnable reloadFavorites = favoritesLoader(resources, worker, resourceModel);

        JTabbedPane tabs = buildMcpWorkspace(
                tools,
                worker,
                browse,
                questionModel,
                initialCourse,
                defaults,
                new LocalSavedResourceGateway(),
                resourceModel,
                reloadFavorites
        );

        // Shared task repository for UC1, UC5 and UC6
        TaskRepository taskRepository = new JsonTaskRepository();

        TaskHandoffInputBoundary taskHandoff =
                new TaskHandoffInteractor(taskRepository);

        final DeadlineTaskGateway deadlineTaskGateway =
                new DeadlineTaskAdapter(taskHandoff);

        // UC1: Personal To Do
        ManageTaskViewModel taskModel =
                new ManageTaskViewModel();

        ManageTaskPresenter taskPresenter =
                new ManageTaskPresenter(taskModel);

        ManageTaskInteractor taskInteractor =
                new ManageTaskInteractor(
                        taskRepository,
                        taskPresenter
                );

        ManageTaskController taskController =
                new ManageTaskController(
                        taskInteractor,
                        worker,
                        taskPresenter::invalidInput, taskPresenter::storageFailure
                );

        ManageTaskView taskView =
                new ManageTaskView(
                        taskController,
                        taskModel
                );

        tabs.addTab("To-Do", taskView);

        // UC6 ViewModel
        DeadlineBriefingViewModel deadlineModel =
                new DeadlineBriefingViewModel();

        // UC6 Presenter
        DeadlineBriefingPresenter deadlinePresenter =
                new DeadlineBriefingPresenter(deadlineModel);

        CalendarGeneration calendarGeneration =
                academicGateway != null
                        ? academicGateway
                        : request -> {
                            throw new AcademicAnalysisException(
                                    AcademicAnalysisException.Code.MODEL_UNAVAILABLE);
                        };

        CalendarSourceGateway calendarSources = null;

        if (deadlines instanceof CalendarSourceGateway) {
            calendarSources = (CalendarSourceGateway) deadlines;
        } else if (resources instanceof CalendarSourceGateway) {
            calendarSources = (CalendarSourceGateway) resources;
        }

        CalendarSourceCollector sourceCollector =
                new CalendarSourceCollector(
                        announcements,
                        calendarSources
                );

        // UC6 Interactor
        DeadlineBriefingInteractor deadlineInteractor =
                new DeadlineBriefingInteractor(
                        deadlines,
                        resources,
                        deadlineTaskGateway,
                        deadlinePresenter,
                        academicGateway == null ? null : sourceCollector,
                        calendarGeneration
                );

        // UC6 Controller
        DeadlineBriefingController deadlineController =
                new DeadlineBriefingController(
                        deadlineInteractor,
                        worker,
                        deadlinePresenter::prepareFailView
                );

        // UC6 View
        DeadlineBriefingView deadlineView =
                new DeadlineBriefingView(
                        deadlineController,
                        deadlineModel
                );

        // UC6: Add to To Do
        DeadlineTaskImportPresenter importPresenter =
                new DeadlineTaskImportPresenter(
                        deadlineView::handleImportMessage,
                        deadlineView::refreshCalendar,
                        taskController::refresh
                );

        DeadlineTaskImportInteractor importInteractor =
                new DeadlineTaskImportInteractor(
                        deadlineTaskGateway,
                        importPresenter
                );

        DeadlineTaskImportController importController =
                new DeadlineTaskImportController(
                        importInteractor,
                        worker,
                        importPresenter::prepareFailView,
                        importPresenter::prepareAlreadyExistsView
                );

        deadlineView.setImportController(importController);

        tabs.addTab("Upcoming Deadlines", deadlineView);

        if (announcements != null) {
            ZoneId zone = ZoneId.of("America/Toronto");
            AnnouncementCatalog catalog = new InMemoryAnnouncementCatalog();
            AnnouncementTextExtractor textExtractor = new JsoupAnnouncementTextExtractor();

            AnnouncementsViewModel announcementsModel = new AnnouncementsViewModel();
            AnnouncementsPresenter announcementsPresenter =
                    new AnnouncementsPresenter(announcementsModel, zone);
            AnnouncementsInteractor announcementsInteractor = new AnnouncementsInteractor(
                    announcements, catalog, textExtractor, announcementsPresenter, zone);
            AnnouncementsController announcementsController = new AnnouncementsController(
                    announcementsInteractor, worker, announcementsPresenter::presentFailure);

            SummarizeAnnouncementsViewModel analysisModel = new SummarizeAnnouncementsViewModel();
            SummarizeAnnouncementsPresenter analysisPresenter =
                    new SummarizeAnnouncementsPresenter(analysisModel);
            SummarizeAnnouncementsInteractor analysisInteractor = new SummarizeAnnouncementsInteractor(
                    announcementAnalysis(academicGateway), catalog, textExtractor, analysisPresenter, zone);
            SummarizeAnnouncementsController analysisController = new SummarizeAnnouncementsController(
                    analysisInteractor, worker, analysisPresenter::presentFailure);

            ImportTasksViewModel importModel = new ImportTasksViewModel();
            ImportTasksPresenter announcementImportPresenter = new ImportTasksPresenter(importModel);
            ImportTasksInteractor announcementImportInteractor =
                    new ImportTasksInteractor(catalog, taskHandoff::importTask, announcementImportPresenter);
            AnnouncementTaskImportController taskImportController =
                    new AnnouncementTaskImportController(
                            announcementImportInteractor, worker, announcementImportPresenter::schedulingRejected);

            tabs.addTab("Announcements", new AnnouncementsView(
                    announcementsController, announcementsModel, importModel, resourceModel,
                    analysisController, analysisModel, taskImportController));
        }

        // Refresh tasks when switching between tabs
        tabs.addChangeListener(event -> {
            if (tabs.getSelectedComponent() == taskView) {
                taskController.refresh();
            } else if (tabs.getSelectedComponent() == deadlineView) {
                deadlineView.refreshCalendar();
            }
        });

        // Load available courses
        reloadFavorites.run();
        taskController.refresh();

        return tabs;
    }


    private static Runnable favoritesLoader(ResourceGateway resources, Executor worker, ResourcesViewModel model) {
        final FindResourcesPresenter presenter = new FindResourcesPresenter(model);
        final FindResourcesInteractor interactor = new FindResourcesInteractor(resources, presenter);
        final FindResourcesController controller = new FindResourcesController(interactor, worker, presenter::presentFailure);
        return () -> controller.search(null, "");
    }

    static JTabbedPane buildMcpWorkspace(McpToolGateway tools, Executor worker, BrowseCourseInputBoundary browse,
                                         QuestionModelGateway questionModel, String initialCourse,
                                         LongFunction<List<String>> defaults,
                                         SavedResourceGateway gateway) {
        return buildMcpWorkspace(tools, worker, browse, questionModel, initialCourse, defaults, gateway, null, null);
    }

    static JTabbedPane buildMcpWorkspace(McpToolGateway tools, Executor worker, BrowseCourseInputBoundary browse,
                                         QuestionModelGateway questionModel, String initialCourse,
                                         LongFunction<List<String>> defaults,
                                         SavedResourceGateway gateway, ResourcesViewModel favorites,
                                         Runnable reloadFavorites) {
        JTabbedPane tabs = new JTabbedPane();
        JPanel course = new JPanel(new BorderLayout());
        JLabel saveStatus = new JLabel(" ");
        saveStatus.getAccessibleContext().setAccessibleName("Save status");

        var saved = new SavedWorkspace(worker, gateway,
                selected -> useSavedReferences(selected, course, tabs, saveStatus));
        course.add(buildBrowseWorkspace(browse, worker, new McpCourseContentGateway(tools), questionModel,
                initialCourse, saved.controller, defaults, favorites, reloadFavorites), BorderLayout.CENTER);
        saved.model.addListener(event -> SwingUtilities.invokeLater(
                () -> saveStatus.setText(saved.model.getState().getMessage())));
        course.add(saveStatus, BorderLayout.SOUTH);

        tabs.addTab("Browse course", course);
        tabs.addTab("Saved", saved.view);
        return tabs;
    }

    /** Applies checked saved items to the open course's question panel and shows it when any are used. */
    static SavedReferenceHandoff.Outcome useSavedReferences(List<SavedResourceViewData> selected,
                                                            JComponent course, JTabbedPane tabs, JLabel status) {
        CourseQuestionView questions = find(course, CourseQuestionView.class);
        if (questions == null) {
            return new SavedReferenceHandoff.Outcome(false, "Open a course in Browse course first.");
        }
        List<CourseQuestionViewModel.SavedReference> references = new ArrayList<>();
        for (SavedResourceViewData item : selected) {
            references.add(new CourseQuestionViewModel.SavedReference(
                    item.getTitle(), item.getSourceUrl(), item.getCourseId()));
        }
        var selection = questions.selectSavedReferences(references);
        boolean used = !selection.referenceIds.isEmpty();
        if (used) {
            status.setText(selection.message);   // visible after switching tabs
        }
        return new SavedReferenceHandoff.Outcome(used, selection.message);
    }

    private static <T> T find(Component root, Class<T> type) {
        if (type.isInstance(root)) { return type.cast(root); }
        if (root instanceof Container) {
            for (Component child : ((Container) root).getComponents()) {
                T found = find(child, type);
                if (found != null) { return found; }
            }
        }
        return null;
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
                new FindResourcesInteractor(resources, resourcePresenter), worker, resourcePresenter::presentFailure);
        var saved = new SavedWorkspace(worker, new LocalSavedResourceGateway());

        ResourcesView resourceView = new ResourcesView(resourceController, resourceModel, "Canvas", row -> {
            AskPageViewModel model = new AskPageViewModel();
            AskPagePresenter presenter = new AskPagePresenter(model);
            AskPageController controller = new AskPageController(
                    new AskPageInteractor(pages, agent, presenter), worker, presenter::presentFailure);
            tabs.setComponentAt(1, new AskPageView(controller, model, row.courseId, row.resourceId));
            tabs.setSelectedIndex(1);
        }, saved.controller, saved.model);
        tabs.addTab("Resources", resourceView);
        JPanel empty = new JPanel();
        empty.add(new JLabel("Select a Canvas Page in Resources, then choose Ask about selected page."));
        tabs.addTab("Page questions", empty);
        if (browse != null) {
            tabs.addTab("Browse course", buildBrowseWorkspace(browse, worker, content, questionModel, initialCourse));
            tabs.setSelectedIndex(tabs.indexOfTab("Browse course"));
        }
        tabs.addTab("Saved", saved.view);
        resourceView.loadCourses();
        return tabs;
    }

    public static JComponent buildBrowseWorkspace(BrowseCourseInputBoundary browse, Executor worker,
            CourseContentGateway content, QuestionModelGateway questionModel, String initialCourse) {
        return buildBrowseWorkspace(browse, worker, content, questionModel, initialCourse,
                null, ignored -> List.of(), null, null);
    }

    private static JComponent buildBrowseWorkspace(BrowseCourseInputBoundary browse, Executor worker,
            CourseContentGateway content, QuestionModelGateway questionModel, String initialCourse,
            SaveResourceController saveController, LongFunction<List<String>> defaults,
            ResourcesViewModel favorites, Runnable reloadFavorites) {
        BrowseCourseViewModel model = new BrowseCourseViewModel();
        BrowseCoursePresenter presenter = new BrowseCoursePresenter(model);
        BrowseCourseController controller = new BrowseCourseController(browse, presenter, worker,
                SwingUtilities::invokeLater);
        final BrowseCourseView browser = new BrowseCourseView(
                controller, model, saveController, favorites, reloadFavorites);
        JComponent workspace = content == null || questionModel == null ? browser
                : courseWorkspace(browser, model, worker, content, questionModel, saveController, defaults);
        if (initialCourse != null) { browser.openCourse(initialCourse); }
        return workspace;
    }

    private static JSplitPane courseWorkspace(BrowseCourseView browser, BrowseCourseViewModel browseModel,
                                              Executor worker, CourseContentGateway content,
                                              QuestionModelGateway questionModel, SaveResourceController saveController,
                                              LongFunction<List<String>> defaults) {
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
            BiConsumer<String, String> saveCitation = saveController == null ? null
                    : (title, url) -> saveController.save(title, url, courseId, state.courseName);
            workspace.setRightComponent(questionView(worker, content, questionModel, courseId, "Course questions",
                    defaults, saveCitation));
            workspace.setDividerLocation(divider);
        });
        return workspace;
    }

    private static CourseQuestionView questionView(Executor worker, CourseContentGateway content,
            QuestionModelGateway questionModel, long courseId, String title, LongFunction<List<String>> defaults,
            BiConsumer<String, String> saveCitation) {
        CourseQuestionViewModel model = new CourseQuestionViewModel();
        CourseQuestionPresenter presenter = new CourseQuestionPresenter(model);
        CourseQuestionInteractor interactor = new CourseQuestionInteractor(content, questionModel, defaults, presenter);
        CourseQuestionController controller = new CourseQuestionController(interactor, worker, presenter);
        return new CourseQuestionView(controller, model, courseId, title, saveCitation);
    }

    private static final class SavedWorkspace {
        final SaveResourceViewModel model = new SaveResourceViewModel();
        final SaveResourceController controller;
        final SavedResourcesView view;

        SavedWorkspace(Executor worker, SavedResourceGateway gateway) {
            this(worker, gateway, null);
        }

        SavedWorkspace(Executor worker, SavedResourceGateway gateway, SavedReferenceHandoff handoff){
            var savePresenter = new SaveResourcePresenter(model);
            controller = new SaveResourceController(new SaveResourceInteractor(gateway, savePresenter),
                    worker, savePresenter::presentFailure);
            var savedModel = new SavedResourcesViewModel();
            var savedPresenter = new SavedResourcesPresenter(savedModel);
            var savedController = new SavedResourcesController(
                    new ViewSavedResourcesInteractor(gateway, savedPresenter),
                    new RemoveSavedResourceInteractor(gateway, savedPresenter),
                    new UpdateSavedNoteInteractor(gateway, savedPresenter),
                    worker, savedPresenter::searchRejected, savedPresenter::removeRejected, savedPresenter::noteRejected);
            view = new SavedResourcesView(savedController, savedModel, handoff);
            model.addListener(event -> {
                var state = (SaveResourceViewModel.State) event.getNewValue();
                if (state.isSuccessful() && !state.isAlreadySaved()) {
                    SwingUtilities.invokeLater(view::refresh);   // reads the search field on the EDT
                }
            });
            view.refresh();
        }
    }

    private static JComponent taskView(Executor worker) {
        ManageTaskViewModel model =
                new ManageTaskViewModel();

        ManageTaskPresenter presenter =
                new ManageTaskPresenter(model);

        ManageTaskController controller =
                new ManageTaskController(
                        new ManageTaskInteractor(
                                new JsonTaskRepository(), presenter),
                        worker,
                        presenter::invalidInput, presenter::storageFailure);

        ManageTaskView view =
                new ManageTaskView(controller, model);

        controller.refresh();

        return view;
    }

    private static DeepSeekAcademicAnalysisGateway sharedAcademicGateway() {
        try {
            return DeepSeekAcademicAnalysisGateway.fromEnvironment();
        } catch (AcademicAnalysisException exception) {
            return null;
        }
    }

    private static AnnouncementAnalysis announcementAnalysis(
            DeepSeekAcademicAnalysisGateway gateway) {

        if (gateway != null) {
            return gateway;
        }

        return (announcement, zone) -> {
            throw new AcademicAnalysisException(
                    AcademicAnalysisException.Code.MODEL_UNAVAILABLE);
        };
    }
}
