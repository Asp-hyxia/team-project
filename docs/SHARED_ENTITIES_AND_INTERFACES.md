# Shared Entities and Interfaces

This reference covers UC1–UC6. **Implemented** identifies behavior available in the current application. **Planned** identifies designs that still need implementation or integration.

## Shared data

Entities and value objects describe application data. The ports below exchange these objects or small request and response DTOs. Swing components, Canvas JSON, model payloads, and credentials stay in the adapters that handle them.

| Data | Fields and rules | Used by | Status |
| --- | --- | --- | --- |
| `Course` | `id`, `name`, `code`. The Canvas course ID is positive and scoped to the configured connection. | UC2, UC3, UC5, UC6 | Main |
| `CourseResource` | `id`, `courseId`, `title`, `type`, `sourceUrl`. Current types are `PAGE` and `FILE`. Module and homepage locations are planned catalog metadata. | UC2, UC3, UC4 | Main |
| `ResourceListing` | Resource metadata and warnings about partial coverage. | UC2, UC3 | Main, use-case output data |
| `PageContent` / `CourseContentGateway.Page` | An authorized Page and its text. The former carries course ID, page slug, title, text, and source. The latter pairs a `CourseResource` with text. | UC2, UC3 | `PageContent` in main, `Page` in UC2 branch |
| Authorized PDF content | Whole document payload with resource ID, media type, title, and canonical source. Confirm payload representation and limits before implementing the MCP or model adapters. | UC2, UC3 | Planned |
| `SourceReference` | Title and canonical Canvas URL. Reuse for answer citations and the save action. | UC2, UC3, UC4 | Planned shared value object. UC2 branch already presents equivalent citation fields. |
| `SavedResource` | Local ID, title, canonical source URL, course ID and display name when available, and one optional personal note. Saving an existing URL keeps its record and note. | UC4 | Planned |
| `Announcement` | `id`, `courseId`, `courseName`, optional `courseCode`, `time`, `title`, `content`, `sourceUrl`. `time` is the posting timestamp. | UC5 and shared AI analysis | Implemented in main |
| `AcademicDeadline` | Current fields are `id`, `courseId`, `title`, `dueAt`, `sourceUrl`. The current class requires a precise `Instant` and one URL. The merged timeline design needs date-only values, review states, and evidence from multiple sources. | UC5, UC6 | Main for the current entity. Multi-source representation is planned. |
| `DeadlineEvidence` | Source kind, source ID and URL, reported due value, and supporting wording for an announcement or syllabus. Retain each source when dates conflict. | UC5, UC6 | Planned |
| `Task` | Local ID, title, completion state, optional due date or time, optional course code, and import source. Imports carry a stable import key and can carry a shared `deadlineId`. | UC1, UC5, UC6 | Implemented in main; shared deadline integration is planned |
| UC5 deadline candidate | Candidate title, parsed due date or time, and supporting announcement wording. UC5 only presents and imports candidates with an explicit due value and wording supported by the source. | UC2 announcement analysis and UC5 | Implemented in main |
| Calendar entry | Title, optional course, due date or time, supporting source IDs, and review state. A personal item can reference its UC1 task ID. | UC6 and the shared AI calendar operation | Planned |

Use a stable resource ID within each course. When Pages and files can share a raw Canvas identifier, the catalog resolves them by type and ID. Retain multiple navigation locations on one catalog entry. Source links identify the original Canvas item and omit tokens and temporary download URLs.

## Who calls whom

| Use case | Inputs from other use cases or shared services | Output or handoff |
| --- | --- | --- |
| **UC1 · Local To-Do** | Direct task entry and selected, explicitly dated UC5 candidates. | Read-only task snapshot for UC6 and an outcome for each import. UC6 deadline imports are planned. |
| **UC2 · Search and question answering** | Course catalog and whole resources from UC3. The model port receives the question and references. | Streams answer text and attaches citations at completion. UC5 announcement analysis is implemented; UC6 calendar generation is planned. |
| **UC3 · Canvas browsing** | Authenticated Canvas reads through its adapter. | Course catalog and item reads for UC2, source links for UC4, and authorized announcements, Syllabus, and Canvas To Do reads for the Dashboard. |
| **UC4 · Saved resources** | Title, original link, and available course metadata from UC3 browsing or a UC2 citation. | Course-grouped saved items, title search results, and locally persisted notes for its Presenter. |
| **UC5 · Announcement summaries** | Authorized announcements for the selected course and shared AI analysis. | Summary and source-supported, explicitly dated candidates; selected imports to UC1 with due value, source link, stable import key, and course code. Publishing evidence to UC6 is planned. |
| **UC6 · Deadline briefing and calendar** | Canvas assignment deadlines currently; other course sources, UC1 tasks, and UC5 evidence are planned calendar inputs. | Assignment deadline briefing is implemented. Shared reconciliation, calendar generation, and selected deadline imports are planned. |

## Java interface contracts

### Canvas content and AI

| Contract | Request → result | Status and ownership |
| --- | --- | --- |
| `ResourceGateway` | `listCourses()` → `List<Course>`. `listResources(courseId)` → `ResourceListing`. | Main. Existing metadata discovery. |
| `PageGateway` | `readPage(courseId, pageSlug)` → authorized `PageContent`. | Main. Existing Page reader. |
| `McpToolGateway` | `listTools()` and `callTool(name, arguments)` exchange tool metadata and payloads. | Main. M2 integrates the Java client. The Canvas server currently exposes `list_courses`, `list_resources`, and `read_page`. |
| `CourseContentGateway` | `listContent(courseId)` → `ResourceListing`. `readContent(courseId, contentId)` → `Page`. | UC2 branch. Offline adapter currently implements the Page path. UC3 and M2 still need to agree on the live catalog and PDF payload. |
| Shared live content contract | `listContent(courseId, parentId?, cursor?)` returns resource metadata, coverage warnings, and any continuation information. `readContent(courseId, contentId)` reads one authorized whole Page or PDF. | Planned. UC3 supplies the server-side reads and M2 maps them to the client port. |
| `AgentGateway` | `answer(question, PageContent)` → answer text. | Main. Existing single-Page Gemini path. Rosalind leads M1. |
| `QuestionModelGateway` | `answer(AnswerPrompt)` → final text. `answer(AnswerPrompt, Consumer<String>)` → optional text increments and the same final text. Both forms throw `CourseQuestionException` on failure. | UC2 branch. Chris owns this port and its DeepSeek adapter. The offline model implements the final-text path. |

Host-specific request and response formats stay in their adapters. The UC2 Interactor owns input validation, selection, read budget, and citation assembly. The Canvas adapter verifies course scope and access for each content read.

### Shared AI calls and streaming

Chris owns the shared AI module in UC2. Any use case that needs AI calls the appropriate Java operation through its own Interactor or adapter. The composition root injects the implementation. Each consumer owns its Controller, Presenter, and UI. The current text operation is grounded question answering through `QuestionModelGateway` and `AnswerPrompt`. Task-specific operations such as announcement analysis use typed inputs and results.

| Call mode | Contract | Use it when |
| --- | --- | --- |
| Final result | Call `answer(prompt)` on a worker. It returns the complete answer or throws a typed failure. The adapter chooses the provider transport. | A caller needs only the finished result or shows a loading state until validation completes. |
| Progressive text | Call `answer(prompt, onAnswerDelta)` on a worker. The callback receives new text only, in order and on the calling worker thread. Preserve spaces and line breaks. The method still returns the complete answer on success. An adapter can return the final result with zero callbacks. | A caller can show incremental text, such as the UC2 question panel. |

The callback has no completion signal. A normal return is the terminal result. A thrown failure ends the request even if some increments were already emitted. Use the returned text to reconcile the displayed preview and avoid appending the full answer twice. UC2 attaches its source links on successful completion. If generation fails after a preview, UC2 replaces it with a retryable error or an invalid-response message. Only a validated final result may be used for downstream handoffs or persistence.

Keep external calls and streaming callbacks off Swing's Event Dispatch Thread (EDT). Keep callbacks quick so they do not delay stream reads. In UC2, the Presenter buffers increments and a Swing timer appends the accumulated text about every 50 ms. Keep each EDT update limited to the new text. On success or failure, stop periodic updates, apply the terminal state, and restore the request controls. Other Swing views can use the same batching pattern.

DeepSeek stream framing and parsing stay in the adapter. It emits visible answer text, checks the provider's finish signal, and maps HTTP errors and timeouts to `MODEL_UNAVAILABLE` and malformed or truncated responses to `INVALID_RESPONSE`. Callers handle Java results and errors through their own boundaries. The legacy `AgentGateway` on main still provides final Gemini answers.

**UC5 integration.** Call `AnnouncementAnalysis.analyze(announcement, zone)` once on a worker. Its `Result` contains a summary and deadline candidates. Each candidate carries a title, supporting wording, and an optional `AcademicDueDate`. UC5 presents and imports the same verified deadline candidates; candidates without a due value or matching source wording are discarded.

**UC6 integration.** Call `CalendarGeneration.generate(request)` on a worker. The request contains selected courses, an inclusive date range and time zone, and source records for announcements, Syllabus, Canvas To Do, and personal To-Do. Assignment and previously verified deadline evidence are also supported. Use distinct, prefixed source IDs across kinds, such as `announcement:42` and `personal:42`. Each record carries its title, available text, an optional explicit due value, and posting time when relevant. Use an empty string for absent text. Each returned entry contains a title, supporting source IDs, an inferred course ID when applicable, and an optional due value for review.

`AcademicDueDate.on(LocalDate)` represents a date without a time. `AcademicDueDate.at(OffsetDateTime)` represents an exact time. The adapter checks the date window and source IDs, preserves exact due values, and restores any in-range explicit due date omitted from an otherwise valid response. UC6 reconciles conflicts, keeps trusted dates available when generation fails, and resolves source IDs to the original links in its own Presenter.

Build one `DeepSeekAcademicAnalysisGateway.fromEnvironment()` in the composition root and inject it through these two interfaces. It uses `DEEPSEEK_API_KEY` and the optional `DEEPSEEK_MODEL`. Both operations return a validated final result and throw `AcademicAnalysisException` for invalid input, unavailable model service, or invalid response. The Swing callers and their handoffs are integrated by their respective use cases.

### Announcements, deadlines, and local storage

| Contract | Request → result | Status and ownership |
| --- | --- | --- |
| `AnnouncementGateway` | `listAnnouncements(courseId, startDate, endDate)` → authorized `List<Announcement>` for an inclusive date range, including Canvas course code metadata. | Implemented in main; used by UC5's course selector. |
| `AnnouncementAnalysis` | `analyze(Announcement, ZoneId)` → summary and proposed deadline candidates with supporting wording. | Implemented in main with the DeepSeek adapter; UC5 filters out candidates without a parsed due value or source-supported wording. |
| Canvas calendar reads | Read authorized announcements, Syllabus, and the current user's Canvas To Do for the selected courses. Preserve source IDs, links, and coverage warnings. | Planned calendar input. Rosalind supplies Canvas reads through UC3. |
| `DeadlineGateway` | Read Canvas assignment due dates for the selected course. | Implemented in main for the Upcoming Deadlines briefing. |
| `DeadlineRepository` | Record sourced course deadlines from UC5 and UC6. Return evidence by course and date for the timeline and calendar. Preserve stable deadline IDs and conflicts. | Planned and deferred; UC5 does not publish to it yet. |
| UC1 read-task boundary | Read a snapshot of the current user's local tasks with task IDs, titles, due values, completion state, and imported deadline IDs when present. | Implemented in main through the UC1 handoff; UC6 can read local tasks. |
| `CalendarGeneration` | `generate(Request)` → proposed calendar entries with source IDs. | Chris supplies the DeepSeek adapter. Anqi owns UC6 validation, reconciliation, and presentation. |
| UC1 create-task boundary | Receive a title, optional due value, source link, stable import key, optional course code, and shared deadline ID when known → created, already existing, or failed per item. UC5 only sends selected candidates with explicit due values. | Implemented in main; UC1 validates, deduplicates, and persists each task. |
| `TaskRepository` | Save, find, list, and delete personal tasks. Look up imports by stable import key or shared deadline ID. | Implemented in main; UC6 shared deadline reconciliation remains planned. |
| UC4 saved-source boundary and repository | Save title, canonical URL, and optional course metadata → saved state. List entries by course, filter by title, update or clear a note, and remove entries. | Planned. UC4 owns the local store and Saved view. |
| UC4 → UC2 saved references | On the Swing event dispatch thread, pass each selected item's title, canonical URL, and optional course ID as a `CourseQuestionViewModel.SavedReference` to the active `CourseQuestionView.selectSavedReferences(...)`. Use the returned `message` for feedback and switch to Course questions when `referenceIds` is non-empty. | UC4 owns the Saved selection and handoff. UC2 matches Pages and PDFs against the open course catalog, preselects valid matches, and counts distinct IDs including defaults against the three-reference limit. An over-limit batch leaves the selection unchanged. Content is read when the student sends a question. |

## Behavior to preserve at the boundaries

- Return an empty list for a successful empty lookup. Carry coverage warnings with partial results and return a typed failure for permission, service, or invalid-response errors.
- Give each UC its own input boundary and Presenter. A use case returns application data to its caller or output boundary. The caller's Presenter owns its UI updates.
- Test each handoff with fixtures. UC3 can fake a complete Page for UC2. UC5 can fake an AI result and verify that only selected, explicitly dated candidates reach UC1. UC6 can use a fake task boundary to verify the deadline ID in the import.
- For a streaming consumer, test ordered increments before completion, completion with zero increments, and failure after partial text. Verify that the UI finishes and restores its controls in each case.

See the [UC3 browsing design](UC3_CANVAS_BROWSING.md) for catalog navigation, and the [academic workflows](ACADEMIC_WORKFLOWS.md) for calendar generation, conflict handling, and task creation.
