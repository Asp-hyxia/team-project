# CSC207 Team Project - Project Blueprint

Canvas Academic Assistant is a Java 11 desktop application for students who use Canvas. It combines course browsing, source-grounded questions, saved references, local tasks, announcements, and a deadline calendar. This blueprint describes the final MVP on `main`. See [Team Work Split](TEAM_WORK_SPLIT.md) for the six use case leads.

## 1. MVP scope

| Status | Scope |
| --- | --- |
| Implemented | UC1–UC6, including whole-Page and PDF questions, reuse of saved sources in UC2, selected announcement batches, and course-deadline imports from UC6 into UC1 |
| Deferred | Persisted shared UC5/UC6 deadline evidence, automatic matching of UC5 suggestions to UC6 deadlines across workflows, and cross-launch reuse of generated calendar results |
| Outside the MVP | Canvas writes or submissions, external To-Do synchronization, background system notifications, full LMS mirroring, OCR, and partial Page/PDF selection |

The normal application opens one Swing workspace. **Browse course** contains the UC3 browser and UC2 question panel. **Saved**, **To-Do**, **Upcoming Deadlines**, **Announcements**, and **Settings** provide the other entry points. See the [startup instructions](README.md#run-and-test).

## 2. User stories and use cases

| ID | User Story | Use Case | Priority | Lead |
| --- | --- | --- | --- | --- |
| UC1 | As a student, I want to manage my personal study tasks without switching between apps, so I can keep track of my work. | **Manage Local To-Do** | P0 | **Yue Tang (`@happy-soup`)** |
| UC2 | As a student, I want to search course resources and ask about Pages or PDFs, so I can get answers that cite the relevant material. | **Find and Ask About Canvas Resources** | P0 | **Chris Li (`@chrislxn`)** |
| UC3 | As a student, I want to browse a course's available resources and open an item, so I can find content across different Canvas layouts. | **Browse and Read Canvas Course Content** | P0 | **Rosalind Zhou (`@RosalindZhou`)** |
| UC4 | As a student, I want to group saved resources by course, find them by title, and keep a note on each item so I can return to them during review. | **Save and Reopen Course Resources** | P0 | **Sophia Yang (`@sophiaysh16-spec`)** |
| UC5 | As a student, I want to summarize an announcement and add selected tasks with explicit deadlines, so I can act on instructor updates from my To-Do list. | **Summarize Announcements** | P0 | **Ran Yan (`@Asp-hyxia`)** |
| UC6 | As a student, I want a calendar and timeline of course deadlines and personal tasks, so I can organize my work across courses. | **Generate Deadline Briefing and Calendar** | P0 | **Anqi Feng (`@fbgfaqzxm1003`)** |

### UC1 - Manage Local To-Do

Create, complete, reopen, and delete personal tasks in **To-Do**. UC1 persists direct entries and selected UC5/UC6 imports in the same JSON store. Imports retain their due date or time, source URL, course code, and stable identifiers. UC6 reads the local task snapshot and displays dated tasks alongside course deadlines. Invalid inputs and storage errors surface through the task Presenter.

### UC2 - Find and Ask About Canvas Resources

Inside **Browse course**, filter the active course's Page/PDF catalog by title. Ask with checked references, configured defaults, or automatic selection. The interactor deduplicates reference IDs, enforces a combined budget of three whole items, and can read a further catalog item when the model requests its numbered entry. The Swing panel streams visible answer text, renders completed Markdown, and shows clickable citations for the sources read. Up to six completed turns provide context while the course conversation is open. Course switches start a new conversation.

UC2 owns the AI calls, reference selection, and answer display. UC3 supplies the catalog and authorized reads. UC4 can pass saved links for matching in the active course. Unavailable references and AI failures produce a user-visible outcome.

### UC3 - Browse and Read Canvas Course Content

Open an active course from **Canvas favorites**. A custom Canvas home can appear as a sanitized HTML preview. Course navigation and Modules use a Swing tree. A supported same-course Page link from the HTML preview can continue in the same pane. Native resource entries and other links open in Canvas through the system browser. Partial directory failures leave the available content visible. See [UC3 browsing and navigation](docs/UC3_CANVAS_BROWSING.md).

### UC4 - Save and Reopen Course Resources

Save a course-browser item or a UC2 citation. **Saved** groups links by course, filters by title, and supports opening links, adding or clearing notes, and removing entries. A repeated save keeps the existing entry and note. **Use as references** matches checked links to eligible Pages or PDFs in the open course. Successful matches become selections in UC2 and share its three-item budget.

### UC5 - Summarize Announcements

Select a course, check up to ten announcements, and summarize the batch. UC5 displays progress and individual results. The model proposes a summary and deadline candidates. UC5 only offers candidates with a valid explicit due value and supporting wording in the announcement. **Add selected to To-Do** sends checked candidates to UC1 using stable import keys. An individual failure can be retried without losing successful imports.

### UC6 - Generate Deadline Briefing and Calendar

**Upcoming Deadlines** uses the visible month across the active Canvas favorites. **Refresh Calendar** loads assignment deadlines and dated local tasks. **Generate with AI** also collects announcements, syllabi, and Canvas To Do items, then validates and reconciles the proposals against source records. Results show their links and mark inferred or conflicting dates for review. Generation failures keep available dates and may retain previous results for the same date range during the session. **Add to To Do** imports an eligible selected row into UC1.

UC6 collects announcement source text directly through the Canvas adapter. UC5 imports student-selected suggestions to UC1. Persisting and sharing UC5's extracted evidence is a separate, deferred integration.

See [academic workflows and acceptance examples](docs/ACADEMIC_WORKFLOWS.md).

## 3. Architecture and handoffs

```mermaid
flowchart LR
    Canvas["Canvas REST API"] --> UC3["UC3 · Canvas adapter and browser"]
    UC3 -->|"Local MCP catalog and item reads"| UC2["UC2 · Questions"]
    UC3 -->|"Source link"| UC4["UC4 · Saved"]
    UC2 -->|"Answer citation"| UC4
    UC4 -->|"Saved reference selection"| UC2
    UC3 -->|"Announcements"| UC5["UC5 · Announcements"]
    UC3 -->|"Assignments, announcements, syllabus and Canvas To Do"| UC6["UC6 · Calendar"]
    UC2 --> AI["DeepSeek adapters"]
    UC5 -->|"Typed announcement analysis"| AI
    UC6 -->|"Typed calendar generation"| AI
    UC5 -->|"Selected suggestions"| UC1["UC1 · Local To-Do"]
    UC6 -->|"Selected deadline"| UC1
    UC1 -->|"Task snapshot"| UC6
```

- `app.Main` starts the Swing workspace. `BrowseCourseMain` creates the Canvas and AI adapters. `AppBuilder` wires per-use-case controllers, interactors, presenters and views.
- Use cases define input/output boundaries and gateway contracts. Adapters implement those contracts for Canvas REST, local MCP, DeepSeek and JSON persistence.
- The normal workspace gives UC2 a loopback MCP client for catalog and item reads. UC3 browsing and the academic workflows call the authorized Canvas adapter through their own Java gateways.
- DeepSeek powers the current question, announcement and calendar workflows. The earlier Gemini `AgentGateway` remains available as a legacy interface.

### Shared course content contract

UC2 calls `CourseContentGateway.listContent(courseId)` and `readContent(courseId, contentId)` for Pages and `PdfReferenceGateway.readPdf(courseId, contentId)` for PDF text. The MCP adapter calls `list_content` with a course ID and optional parent/cursor, or `read_content` with a course ID and a Page slug or `file/<id>`. Catalog rows carry canonical links, types, optional media types and locations. Permission and partial-read information stays with the result.

UC3 uses `CourseBrowseGateway` for home metadata, directories, Modules and Page navigation. The browser can open a Canvas source independently of UC2 reading it for a question. See [shared interfaces and data](docs/SHARED_ENTITIES_AND_INTERFACES.md).

### Streaming in Swing

`QuestionModelGateway.answer(prompt, onAnswerDelta)` emits text fragments on a worker and returns the complete response. The UC2 view drains buffered fragments on a Swing timer, finalizes the formatted response with citations, and restores the request controls on success or failure. `AnnouncementAnalysis` and `CalendarGeneration` return typed final results. Each caller presents its own results and validates them before display or import.

## 4. Persistence and credential handling

The home directory configuration folder `~/.canvas-academic-assistant/` holds `settings.properties`, `tasks.json`, `saved-resources.json`, and optional `uc2-default-references.json`. Use **Settings** or local environment variables for Canvas and DeepSeek credentials. The app masks credentials in the UI and keeps them out of source links and model prompts. Calendar generation results and course conversations are in memory. Canvas operations are read-only and To-Do imports are local.

## 5. Demonstration and verification

1. Start the application from [the README instructions](README.md#run-and-test) and choose a Canvas favorite. Show a course with a custom HTML home and a course with native Modules.
2. Ask a question in **Course questions**, open a citation, and send a follow-up. Save the citation and use it as a reference from **Saved**.
3. Summarize several checked announcements and add one verified suggestion to **To-Do**.
4. Open **Upcoming Deadlines**, generate an AI-assisted calendar for the month, inspect one source, and add an eligible course deadline to **To-Do**.

Run the credential-free Maven suite and the JaCoCo command documented in the README. The [quality PR](https://github.com/Asp-hyxia/team-project/pull/38) records the final Entity and Use Case coverage, test outcomes, Checkstyle results and CAVE review.

## 6. Course timeline

| Date              | Milestone                                 | Evidence                                                                                                                                                      |
|-------------------|-------------------------------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------|
| **Nov 20, 2026**  | Individual progress and working prototype | Each member: substantial PR, review of at least one teammate PR, runnable assigned work; team: a working external API call and at least one complete Use Case |
| **Nov 27, 2026**  | Near-complete MVP                         | MVP integrated, at least one unit test per Interactor                                                                                                         |
| **Dec 4, 2026**   | Final polish                              | 100% line coverage for Entity and Use Case layers; resolved bugs; presentation practice                                                                       |
| **Dec 7-8, 2026** | Final presentations                       | Demonstrate MVP; all members explain their own work and design decisions                                                                                      |

Course sources: [Project Timeline](https://q.utoronto.ca/courses/444184/pages/project-timeline-2), [Project README and MVP guidance](https://q.utoronto.ca/courses/444184/pages/project-readme-and-minimum-viable-product-mvp), [Project Expectations](https://q.utoronto.ca/courses/444184/pages/project-expectations).
