package app;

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

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;

import data_access.DemoCourseContentGateway;
import data_access.DemoQuestionModelGateway;
import data_access.InMemoryAnnouncementCatalog;
import data_access.JsonTaskRepository;
import data_access.JsoupAnnouncementTextExtractor;
import data_access.deepseek.DeepSeekAcademicAnalysisGateway;
import data_access.local.LocalSavedResourceGateway;
import data_access.mcp.McpCourseContentGateway;
import interface_adapter.announcements.AnnouncementsController;
import interface_adapter.announcements.AnnouncementsPresenter;
import interface_adapter.announcements.AnnouncementsViewModel;
import interface_adapter.ask_page.AskPageController;
import interface_adapter.ask_page.AskPagePresenter;
import interface_adapter.ask_page.AskPageViewModel;
import interface_adapter.browse_course.BrowseCourseController;
import interface_adapter.browse_course.BrowseCoursePresenter;
import interface_adapter.browse_course.BrowseCourseViewModel;
import interface_adapter.course_question.CourseQuestionController;
import interface_adapter.course_question.CourseQuestionPresenter;
import interface_adapter.course_question.CourseQuestionViewModel;
import interface_adapter.deadline_briefing.DeadlineBriefingController;
import interface_adapter.deadline_briefing.DeadlineBriefingPresenter;
import interface_adapter.deadline_briefing.DeadlineBriefingViewModel;
import interface_adapter.deadline_briefing.DeadlineTaskImportController;
import interface_adapter.deadline_briefing.DeadlineTaskImportPresenter;
import interface_adapter.find_resources.FindResourcesController;
import interface_adapter.find_resources.FindResourcesPresenter;
import interface_adapter.find_resources.ResourcesViewModel;
import interface_adapter.import_tasks.AnnouncementTaskImportController;
import interface_adapter.import_tasks.ImportTasksPresenter;
import interface_adapter.import_tasks.ImportTasksViewModel;
import interface_adapter.manage_task.ManageTaskController;
import interface_adapter.manage_task.ManageTaskPresenter;
import interface_adapter.manage_task.ManageTaskViewModel;
import interface_adapter.saved_resources.SaveResourceController;
import interface_adapter.saved_resources.SaveResourcePresenter;
import interface_adapter.saved_resources.SaveResourceViewModel;
import interface_adapter.saved_resources.SavedReferenceHandoff;
import interface_adapter.saved_resources.SavedResourceViewData;
import interface_adapter.saved_resources.SavedResourcesController;
import interface_adapter.saved_resources.SavedResourcesPresenter;
import interface_adapter.saved_resources.SavedResourcesViewModel;
import interface_adapter.summarize_announcements.SummarizeAnnouncementsController;
import interface_adapter.summarize_announcements.SummarizeAnnouncementsPresenter;
import interface_adapter.summarize_announcements.SummarizeAnnouncementsViewModel;
import use_case.academic_analysis.AcademicAnalysisException;
import use_case.academic_analysis.AnnouncementAnalysis;
import use_case.academic_analysis.CalendarGeneration;
import use_case.announcements.AnnouncementCatalog;
import use_case.announcements.AnnouncementGateway;
import use_case.announcements.AnnouncementTextExtractor;
import use_case.announcements.AnnouncementsInteractor;
import use_case.ask_page.AgentGateway;
import use_case.ask_page.AskPageInteractor;
import use_case.ask_page.PageGateway;
import use_case.browse_course.BrowseCourseInputBoundary;
import use_case.deadline_briefing.CalendarSourceCollector;
import use_case.deadline_briefing.CalendarSourceGateway;
import use_case.deadline_briefing.DeadlineBriefingInteractor;
import use_case.deadline_briefing.DeadlineGateway;
import use_case.deadline_briefing.DeadlineTaskGateway;
import use_case.deadline_briefing.DeadlineTaskImportInteractor;
import use_case.find_resources.FindResourcesInteractor;
import use_case.find_resources.ResourceGateway;
import use_case.import_tasks.ImportTasksInteractor;
import use_case.manage_task.ManageTaskInteractor;
import use_case.manage_task.TaskHandoffInputBoundary;
import use_case.manage_task.TaskHandoffInteractor;
import use_case.manage_task.TaskRepository;
import use_case.mcp.McpToolGateway;
import use_case.question_answering.CourseContentGateway;
import use_case.question_answering.CourseQuestionInteractor;
import use_case.question_answering.QuestionModelGateway;
import use_case.saved_resources.RemoveSavedResourceInteractor;
import use_case.saved_resources.SaveResourceInteractor;
import use_case.saved_resources.SavedResourceGateway;
import use_case.saved_resources.UpdateSavedNoteInteractor;
import use_case.saved_resources.ViewSavedResourcesInteractor;
import use_case.summarize_announcements.SummarizeAnnouncementsInteractor;
import view.AnnouncementsView;
import view.AskPageView;
import view.BrowseCourseView;
import view.CourseQuestionView;
import view.DeadlineBriefingView;
import view.ManageTaskView;
import view.ResourcesView;
import view.SavedResourcesView;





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
        final JTabbedPane tabs = buildMcpWorkspace(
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

        final JTabbedPane tabs = buildMcpWorkspace(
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
        final TaskRepository taskRepository = new JsonTaskRepository();

        final TaskHandoffInputBoundary taskHandoff =
                new TaskHandoffInteractor(taskRepository);

        final DeadlineTaskGateway deadlineTaskGateway =
                new DeadlineTaskAdapter(taskHandoff);

        // UC1: Personal To Do
        final ManageTaskViewModel taskModel =
                new ManageTaskViewModel();

        final ManageTaskPresenter taskPresenter =
                new ManageTaskPresenter(taskModel);

        final ManageTaskInteractor taskInteractor =
                new ManageTaskInteractor(
                        taskRepository,
                        taskPresenter
                );

        final ManageTaskController taskController =
                new ManageTaskController(
                        taskInteractor,
                        worker,
                        taskPresenter::invalidInput, taskPresenter::storageFailure
                );

        final ManageTaskView taskView =
                new ManageTaskView(
                        taskController,
                        taskModel
                );

        tabs.addTab("To-Do", taskView);

        // UC6 ViewModel
        final DeadlineBriefingViewModel deadlineModel =
                new DeadlineBriefingViewModel();

        // UC6 Presenter
        final DeadlineBriefingPresenter deadlinePresenter =
                new DeadlineBriefingPresenter(deadlineModel);

        final CalendarGeneration calendarGeneration =
                academicGateway != null
                        ? academicGateway
                        : request -> {
                            throw new AcademicAnalysisException(
                                    AcademicAnalysisException.Code.MODEL_UNAVAILABLE);
                        };

        CalendarSourceGateway calendarSources = null;

        if (deadlines instanceof CalendarSourceGateway) {
            calendarSources = (CalendarSourceGateway) deadlines;
        }
        else if (resources instanceof CalendarSourceGateway) {
            calendarSources = (CalendarSourceGateway) resources;
        }

        final CalendarSourceCollector sourceCollector =
                new CalendarSourceCollector(
                        announcements,
                        calendarSources
                );

        // UC6 Interactor
        final DeadlineBriefingInteractor deadlineInteractor =
                new DeadlineBriefingInteractor(
                        deadlines,
                        resources,
                        deadlineTaskGateway,
                        deadlinePresenter,
                        academicGateway == null ? null : sourceCollector,
                        calendarGeneration
                );

        // UC6 Controller
        final DeadlineBriefingController deadlineController =
                new DeadlineBriefingController(
                        deadlineInteractor,
                        worker,
                        deadlinePresenter::prepareFailView
                );

        // UC6 View
        final DeadlineBriefingView deadlineView =
                new DeadlineBriefingView(
                        deadlineController,
                        deadlineModel
                );

        // UC6: Add to To Do
        final DeadlineTaskImportPresenter importPresenter =
                new DeadlineTaskImportPresenter(
                        deadlineView::handleImportMessage,
                        deadlineView::refreshCalendar,
                        taskController::refresh
                );

        final DeadlineTaskImportInteractor importInteractor =
                new DeadlineTaskImportInteractor(
                        deadlineTaskGateway,
                        importPresenter
                );

        final DeadlineTaskImportController importController =
                new DeadlineTaskImportController(
                        importInteractor,
                        worker,
                        importPresenter::prepareFailView,
                        importPresenter::prepareAlreadyExistsView
                );

        deadlineView.setImportController(importController);

        tabs.addTab("Upcoming Deadlines", deadlineView);

        if (announcements != null) {
            final ZoneId zone = ZoneId.of("America/Toronto");
            final AnnouncementCatalog catalog = new InMemoryAnnouncementCatalog();
            final AnnouncementTextExtractor textExtractor = new JsoupAnnouncementTextExtractor();

            final AnnouncementsViewModel announcementsModel = new AnnouncementsViewModel();
            final AnnouncementsPresenter announcementsPresenter =
                    new AnnouncementsPresenter(announcementsModel, zone);
            final AnnouncementsInteractor announcementsInteractor = new AnnouncementsInteractor(
                    announcements, catalog, textExtractor, announcementsPresenter, zone);
            final AnnouncementsController announcementsController = new AnnouncementsController(
                    announcementsInteractor, worker, announcementsPresenter::presentFailure);

            final SummarizeAnnouncementsViewModel analysisModel = new SummarizeAnnouncementsViewModel();
            final SummarizeAnnouncementsPresenter analysisPresenter =
                    new SummarizeAnnouncementsPresenter(analysisModel);
            final SummarizeAnnouncementsInteractor analysisInteractor = new SummarizeAnnouncementsInteractor(
                    announcementAnalysis(academicGateway), catalog, textExtractor, analysisPresenter, zone);
            final SummarizeAnnouncementsController analysisController = new SummarizeAnnouncementsController(
                    analysisInteractor, worker, analysisPresenter::presentFailure);

            final ImportTasksViewModel importModel = new ImportTasksViewModel();
            final ImportTasksPresenter announcementImportPresenter = new ImportTasksPresenter(importModel);
            final ImportTasksInteractor announcementImportInteractor =
                    new ImportTasksInteractor(catalog, taskHandoff::importTask, announcementImportPresenter);
            final AnnouncementTaskImportController taskImportController =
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
            }
            else if (tabs.getSelectedComponent() == deadlineView) {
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
        final JTabbedPane tabs = new JTabbedPane();
        final JPanel course = new JPanel(new BorderLayout());
        final JLabel saveStatus = new JLabel(" ");
        saveStatus.getAccessibleContext().setAccessibleName("Save status");

        final var saved = new SavedWorkspace(worker, gateway,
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
        final CourseQuestionView questions = find(course, CourseQuestionView.class);
        if (questions == null) {
            return new SavedReferenceHandoff.Outcome(false, "Open a course in Browse course first.");
        }
        final List<CourseQuestionViewModel.SavedReference> references = new ArrayList<>();
        for (SavedResourceViewData item : selected) {
            references.add(new CourseQuestionViewModel.SavedReference(
                    item.getTitle(), item.getSourceUrl(), item.getCourseId()));
        }
        final var selection = questions.selectSavedReferences(references);
        final boolean used = !selection.referenceIds.isEmpty();
        if (used) {
            status.setText(selection.message);   // visible after switching tabs
        }
        return new SavedReferenceHandoff.Outcome(used, selection.message);
    }

    private static <T> T find(Component root, Class<T> type) {
        if (type.isInstance(root)) {
            return type.cast(root);
        }
        if (root instanceof Container) {
            for (Component child : ((Container) root).getComponents()) {
                final T found = find(child, type);
                if (found != null) {
                    return found;
                }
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
        final JTabbedPane tabs = new JTabbedPane();
        final ResourcesViewModel resourceModel = new ResourcesViewModel();
        final FindResourcesPresenter resourcePresenter = new FindResourcesPresenter(resourceModel);
        final FindResourcesController resourceController = new FindResourcesController(
                new FindResourcesInteractor(resources, resourcePresenter), worker, resourcePresenter::presentFailure);
        final var saved = new SavedWorkspace(worker, new LocalSavedResourceGateway());

        final ResourcesView resourceView = new ResourcesView(resourceController, resourceModel, "Canvas", row -> {
            final AskPageViewModel model = new AskPageViewModel();
            final AskPagePresenter presenter = new AskPagePresenter(model);
            final AskPageController controller = new AskPageController(
                    new AskPageInteractor(pages, agent, presenter), worker, presenter::presentFailure);
            tabs.setComponentAt(1, new AskPageView(controller, model, row.courseId, row.resourceId));
            tabs.setSelectedIndex(1);
        }, saved.controller, saved.model);
        tabs.addTab("Resources", resourceView);
        final JPanel empty = new JPanel();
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
        final BrowseCourseViewModel model = new BrowseCourseViewModel();
        final BrowseCoursePresenter presenter = new BrowseCoursePresenter(model);
        final BrowseCourseController controller = new BrowseCourseController(browse, presenter, worker,
                SwingUtilities::invokeLater);
        final BrowseCourseView browser = new BrowseCourseView(
                controller, model, saveController, favorites, reloadFavorites);
        final JComponent workspace = content == null || questionModel == null ? browser
                : courseWorkspace(browser, model, worker, content, questionModel, saveController, defaults);
        if (initialCourse != null) {
            browser.openCourse(initialCourse);
        }
        return workspace;
    }

    private static JSplitPane courseWorkspace(BrowseCourseView browser, BrowseCourseViewModel browseModel,
                                              Executor worker, CourseContentGateway content,
                                              QuestionModelGateway questionModel, SaveResourceController saveController,
                                              LongFunction<List<String>> defaults) {
        final JPanel placeholder = new JPanel();
        placeholder.add(new JLabel("Open a course to ask questions."));
        final JSplitPane workspace = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, browser, placeholder);
        workspace.setResizeWeight(0.55);
        workspace.addHierarchyListener(event -> {
            if ((event.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0
                    && workspace.isShowing() && workspace.getDividerLocation() < 0) {
                SwingUtilities.invokeLater(() -> workspace.setDividerLocation(0.55));
            }
        });
        workspace.setOneTouchExpandable(true);
        browseModel.addListener(event -> {
            final var state = browseModel.state();
            final long courseId = state.courseId;
            if (state.loading) {
                return;
            }
            if (courseId == 0) {
                return;
            }
            if (Long.valueOf(courseId).equals(workspace.getClientProperty("courseId"))) {
                final boolean changed = !java.util.Objects.equals(state.pageSource, workspace.getClientProperty("pageSource"))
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
            final int divider = workspace.getDividerLocation();
            final BiConsumer<String, String> saveCitation = saveController == null ? null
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
        final CourseQuestionViewModel model = new CourseQuestionViewModel();
        final CourseQuestionPresenter presenter = new CourseQuestionPresenter(model);
        final CourseQuestionInteractor interactor = new CourseQuestionInteractor(content, questionModel, defaults, presenter);
        final CourseQuestionController controller = new CourseQuestionController(interactor, worker, presenter);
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
            final var savePresenter = new SaveResourcePresenter(model);
            controller = new SaveResourceController(new SaveResourceInteractor(gateway, savePresenter),
                    worker, savePresenter::presentFailure);
            final var savedModel = new SavedResourcesViewModel();
            final var savedPresenter = new SavedResourcesPresenter(savedModel);
            final var savedController = new SavedResourcesController(
                    new ViewSavedResourcesInteractor(gateway, savedPresenter),
                    new RemoveSavedResourceInteractor(gateway, savedPresenter),
                    new UpdateSavedNoteInteractor(gateway, savedPresenter),
                    worker, savedPresenter::searchRejected, savedPresenter::removeRejected, savedPresenter::noteRejected);
            view = new SavedResourcesView(savedController, savedModel, handoff);
            model.addListener(event -> {
                final var state = (SaveResourceViewModel.State) event.getNewValue();
                if (state.isSuccessful() && !state.isAlreadySaved()) {
                    SwingUtilities.invokeLater(view::refresh);   // reads the search field on the EDT
                }
            });
            view.refresh();
        }
    }

    private static JComponent taskView(Executor worker) {
        final ManageTaskViewModel model =
                new ManageTaskViewModel();

        final ManageTaskPresenter presenter =
                new ManageTaskPresenter(model);

        final ManageTaskController controller =
                new ManageTaskController(
                        new ManageTaskInteractor(
                                new JsonTaskRepository(), presenter),
                        worker,
                        presenter::invalidInput, presenter::storageFailure);

        final ManageTaskView view =
                new ManageTaskView(controller, model);

        controller.refresh();

        return view;
    }

    private static DeepSeekAcademicAnalysisGateway sharedAcademicGateway() {
        try {
            return DeepSeekAcademicAnalysisGateway.fromEnvironment();
        }
        catch (AcademicAnalysisException exception) {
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
