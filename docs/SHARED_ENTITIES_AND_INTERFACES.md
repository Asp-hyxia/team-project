# Shared Entities and Interfaces

This reference describes the contracts wired into the UC1–UC6 Swing workspace on `main`. See the [Project Blueprint](../PROJECT_BLUEPRINT.md) for the MVP and [academic workflows](ACADEMIC_WORKFLOWS.md) for user-facing behavior.

## Shared data

| Java type | Fields and purpose | Consumers |
| --- | --- | --- |
| `Course` | Canvas ID, display name, and course code | UC2, UC3, UC5, UC6 |
| `CourseResource` | ID, course ID, title, type, canonical URL, locations, and media type | UC2, UC3, UC4 |
| `ResourceListing` | Catalog resources and warnings from partially available directories or modules | UC2, UC3 |
| `CourseContentGateway.Page` | Resource metadata and Page text for a question | UC2 |
| `PdfReferenceGateway.Pdf` | Resource metadata, extracted text, and a defensive copy of the PDF bytes | UC2 |
| `CourseQuestionOutputBoundary.Reference` | Resource ID, title, canonical URL, and locations for selectable references and citations | UC2, UC4 |
| `SavedResource` | Local ID, title, canonical URL, optional course ID, course display name, and personal note | UC4; selected links can feed UC2 |
| `Announcement` | ID, course metadata, posting time, title, body, and canonical source URL | UC5, UC6 |
| `AcademicDeadline` | Canvas assignment ID, course ID, title, precise due time, and source URL | UC6 |
| `AcademicDueDate` | A date-only value or an exact timestamp with an offset | UC5, UC6 and the shared AI adapter |
| `CalendarEntry` | Title, course, due value, source kind and links, review/conflict flags, and optional link to an existing To-Do item | UC6 |
| `Task` | Local ID, title, completion state, optional date or exact due time, source, course code, import key, and optional deadline ID | UC1, UC5, UC6 |

## Who calls whom

| Caller | Input or result shared with other use cases |
| --- | --- |
| UC1 · To-Do | Accepts selected UC5 and UC6 imports. Provides a read-only snapshot to UC6. |
| UC2 · Course questions | Consumes the UC3 catalog and authorized Page/PDF reads. Sends citation metadata to UC4 and accepts saved-reference selections from UC4. |
| UC3 · Browse course | Supplies Canvas course access, navigation, the UC2 content adapter, and source metadata for saving in UC4. UC5 and UC6 use the same authenticated Canvas connection through their own gateways. |
| UC4 · Saved | Stores links and notes. Passes checked saved links to UC2 for matching against the open course. |
| UC5 · Announcements | Reads authorized Canvas announcements, calls the shared AI analysis operation, and sends checked candidates to UC1. |
| UC6 · Upcoming Deadlines | Reads assignments and calendar source records from Canvas, reads UC1 tasks, calls the shared AI calendar operation, and sends a selected course deadline to UC1. |

## Java interface contracts

### Canvas content and saved references

| Contract | Request and result |
| --- | --- |
| `CourseBrowseGateway` | Look up course home metadata, read navigation sections and module items, and resolve a supported linked Page. |
| `CourseContentGateway` | `listContent(long courseId)` returns metadata and warnings. `readContent(long courseId, String contentId)` returns one authorized Page with its text. |
| `PdfReferenceGateway` | `readPdf(long courseId, String contentId)` returns one authorized PDF with extracted text and bytes. The catalog ID is `file/<id>`. |
| `McpToolGateway` / `McpCourseContentGateway` | The default workspace uses `list_content(course_id, parent_id?, cursor?)` and `read_content(course_id, content_id)` through its local MCP server. Lists return `items`, `warnings`, and an optional `next_cursor`. Reads return resource metadata and text, plus media type and base64 data for PDFs. |
| `SavedResourceGateway` | Saves canonical links, lists records, updates or clears notes, removes items, and reports local storage errors. The Saved interactor handles title filtering and grouping. |
| `SavedReferenceHandoff` | Passes checked `SavedResourceViewData` from Saved. `AppBuilder` maps the rows to `CourseQuestionViewModel.SavedReference` and sends them to the active question panel. Matching uses canonical URLs and course metadata. The result identifies matched rows and any unavailable, cross-course, or over-limit selections. |

The Canvas adapter checks course and item access at read time. The question interactor owns source selection and the combined three-item budget. Saved matches become checked references within that budget. Content is fetched when the student sends a question.

### Shared AI calls and streaming

Chris owns the shared AI module. The composition root injects typed Java operations into the UC2, UC5 and UC6 workflows. Each caller uses its own Presenter and view.

| Call | Contract |
| --- | --- |
| `QuestionModelGateway.answer(AnswerPrompt)` | Returns the complete model response or throws `CourseQuestionException`. |
| `QuestionModelGateway.answer(AnswerPrompt, Consumer<String>)` | Emits ordered text increments on the calling worker thread and returns the complete model response. Providers may emit zero increments. |
| `AnnouncementAnalysis.analyze(Announcement, ZoneId)` | Returns a summary and proposed deadline candidates with supporting wording. UC5 checks the due value and verifies the supporting wording against the source. |
| `CalendarGeneration.generate(Request)` | Accepts course IDs, an inclusive date range, time zone and source records. Returns dated proposals that cite source IDs. UC6 reconciles proposals with available records. |

A normal return completes a stream. The UC2 Presenter buffers increments and the view drains them about every 50 ms on the Swing event-dispatch thread. It replaces the temporary preview with the terminal result and its citations. On failure it restores the controls and displays the terminal error. A partial preview cannot become a task or calendar entry.

DeepSeek response framing stays in the model adapter. The composition root uses the configured credentials to create `DeepSeekQuestionModelGateway` and `DeepSeekAcademicAnalysisGateway`. The academic adapter implements both typed operations and reports `AcademicAnalysisException` on failure. The older Gemini `AgentGateway` remains available for the legacy Page flow.

### Announcements, deadlines, and local storage

| Contract | Request and result |
| --- | --- |
| `AnnouncementGateway` | `listAnnouncements(courseId, startDate, endDate)` returns authorized announcements for the inclusive range. UC5 loads and caches the active course's list for its analysis and import flow. UC6 reads its own date window. |
| `AnnouncementCatalog` | Replaces and finds UC5 announcement records in memory by canonical source URL. |
| `DeadlineGateway` | Reads Canvas assignment deadlines by course. |
| `CalendarSourceGateway` | `listSyllabusSources(courseId)` and `listCanvasTodoSources(courseId)` return source records containing a calendar source and its original link. `CalendarSourceCollector` adds announcements, assignments, and dated local tasks. |
| `DeadlineTaskGateway` | Gives UC6 a task snapshot and an import operation. `DeadlineTaskAdapter` delegates both to UC1's `TaskHandoffInputBoundary`. |
| `TaskHandoffInputBoundary` | `listPersonalTasks()` supplies the task snapshot. `importTask(TaskImportRequest)` returns `CREATED`, `ALREADY_EXISTS`, or `FAILED`. UC5 uses the `TaskImportGateway` port to reach the same handoff. |
| `TaskRepository` | Stores, lists and deletes local tasks, with lookup by task ID, import key or deadline ID. |

Live Canvas reads, selected UC5 and UC6 imports, and calendar reconciliation are implemented. A persisted shared UC5/UC6 evidence repository and automatic cross-workflow matching remain deferred. See [UC1 task handoff](UC1_TASK_HANDOFF.md) and [UC3 browsing](UC3_CANVAS_BROWSING.md).
