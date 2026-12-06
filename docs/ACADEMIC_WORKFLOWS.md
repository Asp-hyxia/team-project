# Announcements, deadlines, calendar, saved sources, and To-Do

This document records the implemented UC1, UC4, and UC5 flows alongside planned UC6 behavior and cross-use-case handoffs. The Swing app has separate Announcements, Upcoming Deadlines, Saved, and To-Do views.

## UC1 — Manage local To-Do

**Lead** Yue Tang. The student opens To-Do and can create, complete, reopen, or delete a personal task. The task list is saved locally and restored on restart.

UC5 uses UC1's task import boundary. A UC5 import contains the candidate title, its explicit due date or time, the original announcement link, a stable import key, and the announcement's course code. UC1 validates and persists each task and returns a created, already-existing, or failed result. UC5 retries use the same import key. A UC6 task handoff and a shared `deadlineId` for matching announcement and Canvas deadlines are planned and deferred.

Adding a deadline creates a personal task with the displayed due value. The student manages that task in UC1. Later changes to source evidence are shown in UC6, and the student can update their personal task in UC1.

UC1 also supplies a read-only task list to UC6 when the calendar is generated. It includes the stable task ID, title, optional due date or time, completion state, and any source link or deadline ID from an import. A task without a date remains available in To-Do and appears under **Undated tasks** in the calendar view.

## UC4 — Save and reopen course resources

**Lead** Sophia Yang.

1. The student clicks **Save** on a UC3 catalog entry or a UC2 answer citation. UC4 saves the title, canonical Canvas link, and course ID and name when available. Saving the same link again keeps the existing record and its note.
2. The student opens **Saved**. UC4 groups entries by course and displays the course names. Entries without course metadata appear under **Unknown course**. A case-insensitive title search filters the entries within their course groups.
3. The student can add, edit, or clear one optional personal note per item. The saved link, course, and note persist locally across restarts.
4. Selecting **Open** launches the original Canvas link in the browser, where Canvas applies its normal access rules. **Remove** deletes the local saved entry.

**Post-MVP** Students can select eligible saved Pages or PDFs and reuse them as whole-resource references through UC2's existing selection flow.

## UC5 — Summarize announcements and import dated To-Do items (implemented)

**Lead** Ran Yan. The **Announcements** tab lets the student select a course and load its authorized Canvas announcements. The table shows each announcement's posting time and title. The student can summarize all announcements for the selected course or only the selected announcement.

1. The student clicks **Summarize selected** or **Summarize all**. UC5 sends each announcement to the shared analysis adapter on a worker thread. Each announcement is analyzed once per request.
2. UC5 presents the summary and filters deadline candidates. A candidate is eligible for Potential To-Do only when it has a parsed explicit due date or time, a nonblank title, and supporting wording found in the announcement. Candidates without a clear date are not shown as To-Do items and cannot be imported. See the [shared AI interface](SHARED_ENTITIES_AND_INTERFACES.md#shared-ai-calls-and-streaming).
3. Eligible candidates appear as unchecked items with their title and due value. The student can review the source announcement and choose which items to import.
4. The student clicks **Add selected to To-Do**. The UC5 interface adapter converts each selected candidate into the existing UC1 import request; it does not make another AI call or generate a replacement title/date. UC1 persists the candidate title and due value, announcement source link, stable import key, and course code. The To-Do view shows the course code in its Course column.
5. UC5 marks successful and duplicate imports. Failed imports remain enabled so the student can retry them. Analysis failures are reported, and the student can retry by requesting the summary again.

**Implemented:** Canvas announcement retrieval for a selected course; selected/all analysis; source-and-date validation; Potential To-Do display; UC5-to-UC1 adapter and idempotent import; course code propagation; and an integration test for import fields, duplicate handling, and undated-candidate rejection.

**Planned and deferred:** publishing announcement deadline evidence to a shared repository for UC6, matching announcement deadlines to Canvas assignments, and reconciling conflicts. UC5 currently imports selected tasks with a stable import key and no shared `deadlineId`.

Weekly briefings are ordinary announcement inputs. An announcement can contain several deadlines, one deadline, or none. UC5 only presents candidates with explicit, source-supported due dates as Potential To-Do items. An announcement with no such deadline can still have a summary and no import candidates.

## UC6 — Generate a deadline briefing and calendar

**Lead** Anqi Feng (`@fbgfaqzxm1003`). UC6 currently reads Canvas assignment due dates for selected courses. The shared repository, announcement evidence, reconciliation, and calendar generation below describe planned work; UC5 and UC6 do not yet reconcile those sources.

1. Query the shared deadline repository for the requested courses and dates. Show a single timeline in due-date order with the course, item, due date or time, and original source links.
2. Label evidence as **Canvas assignment** or **From announcement**. Show conflicting dates with both sources and a **Needs review** status. Preserve a date-only deadline as a date. A candidate with no resolvable date can appear in a separate **Needs review** group.
3. For a row with a usable due date, the student can click **Add to To-Do**. Call the UC1 create-task boundary with the displayed date and source information. The UC6 Presenter shows the outcome while UC1 owns the saved task.
4. If a course's assignment retrieval fails, show the existing evidence and identify that course's results as partial.

### Generate Calendar

1. The student opens **Calendar**, selects courses and a date range, and clicks **Generate Calendar**. UC6 gathers four inputs on a worker thread.

   | Source | What UC6 reads |
   | --- | --- |
   | Course announcements | Authorized announcement text through UC3, plus existing UC5 deadline evidence. Include earlier announcements in the source search because they can contain due dates within the selected range. |
   | Syllabus | The authorized syllabus text for each selected course through UC3. |
   | Canvas To Do | The current Canvas user's visible To Do items for the selected courses, with Canvas IDs, due values, and source links when available. [Canvas To Do API](https://developerdocs.instructure.com/services/canvas/resources/users#method.users.todo) |
   | Personal To-Do | UC1's read-only local task list, including any due values and links to imported course deadlines. |

2. UC6 passes the four inputs, the date range and time zone, and existing assignment evidence to the shared UC2 AI operation. The operation can extract dates from text and returns proposed entries with the IDs of the supporting source records. It reuses UC5 evidence when available.
3. UC6 checks the result against the input sources. Keep explicit due values from Canvas To Do and UC1, preserve the difference between a date and an exact time, and apply the selected range to due dates. Merge entries when a matching assignment link, Canvas item ID, or imported deadline ID establishes that they refer to the same work. Keep conflicting dates or ambiguous wording visible under **Needs review** with their evidence.
4. UC6's Presenter displays the calendar with the title, date, course when applicable, and source or local task for each entry. A dated course entry with a usable deadline offers **Add to To-Do**. Undated personal tasks remain listed separately. If one source is unavailable, show its coverage warning. If AI generation fails, keep the dated items already available from Canvas and UC1 and offer a retry.

UC6 owns source collection, validation, reconciliation, and both views. UC2 owns the shared AI operation, and UC1 owns task changes initiated from the calendar.

## Planned shared deadline records and interfaces

The current UC5-to-UC1 import does not write announcement evidence to UC6. The diagram below shows the deferred target integration; solid UC5-to-UC1 task imports are already implemented.

```mermaid
flowchart LR
    A["UC5 · Summarize one announcement"] --> AI["UC2 · Shared AI"]
    AI --> A
    A -.->|"planned: announcement evidence"| D["Shared DeadlineRepository"]
    C -.->|"planned: assignment evidence"| D
    D -.-> U["UC6 · Deadline briefing and calendar"]
    B["UC3 · Announcements, Syllabus, Canvas To Do"] --> U
    T["UC1 · Local To-Do"] -->|"Read personal tasks"| U
    A -->|"Import selected dated candidates"| T
    U -->|"Calendar source records"| AI
    AI -->|"Proposed entries with source IDs"| U
    U -->|"Add a course deadline to To-Do"| T
```

**Planned shared-repository behavior:** The shared repository will become the app's source of truth for course deadline evidence. UC1 remains the source of truth for personal tasks. Each `AcademicDeadline` will have a stable ID, course ID, title, due date or time when known, and source evidence. Evidence records the source kind, Canvas source ID or link, reported due value, and supporting wording when a date comes from an announcement or syllabus.

- Match evidence within the same course. A matching Canvas assignment ID or canonical assignment link can associate an announcement with the assignment's deadline record. Keep the deadline ID stable when adding evidence to an existing record.
- Make reprocessing an announcement or refreshing an assignment idempotent. Associate a repeated observation with the same source and deadline. When the match is uncertain, flag it for review.
- Keep evidence from each source when dates disagree. Show conflicting values and reserve **Add to To-Do** for rows with a usable date. Preserve date precision when handing it to UC1. If relative wording cannot be resolved from the source, record it for review with the original wording.

| Contract | Handoff |
| --- | --- |
| Shared Canvas reads | UC3 supplies the authenticated Canvas adapter. UC5 reads announcements for the selected course. UC6 currently reads Canvas assignment due dates; reads of announcements, syllabi, and Canvas To Do for calendar generation are planned. |
| Announcement analysis | A Java interface receives one announcement and returns a summary and proposed deadline candidates with supporting wording. UC5 only presents candidates with explicit parsed due values and source-supported wording. |
| Calendar generation | UC6 passes scoped source records to the shared AI operation and validates the returned entries and source IDs before showing the calendar. |
| `DeadlineRepository` | UC5 submits announcement evidence. UC6 records validated course deadline evidence and reads it for the timeline and calendar. Use a local repository that survives restart. | Planned and deferred |
| UC1 read-task boundary | UC6 reads a snapshot of personal tasks from UC1 when generating the calendar. | Implemented for reading; UC6 calendar integration planned |
| UC1 create-task boundary | UC5 submits selected dated candidates in one UI action with title, due value, source link, import key, and course code. UC6 submits a selected deadline after that flow is implemented. | UC5 handoff implemented; UC6 handoff planned |
| Saved-source input | UC2 and UC3 pass the title, canonical source link, and available course ID and name. UC4 owns the Saved view, search, and local persistence of links and notes. |

## Acceptance examples

| Scenario | Expected result |
| --- | --- |
| An announcement lists two deadlines and one action without a due date | UC5 shows the summary and only the two dated, source-supported candidates. The undated action is not offered as a To-Do item. UC1 stays unchanged until the student selects an import. |
| An announcement has no deadline candidate with an explicit due date | UC5 shows the summary and no importable Potential To-Do items. |
| The student selects two of three dated candidates and clicks **Add selected to To-Do** | UC1 receives exactly those two tasks with the candidate titles, due values, announcement links, and course codes. The unselected candidate is not imported. |
| A selected candidate saves and another fails | UC5 marks the saved item as added and leaves the failed item available for retry. A repeated import uses the same key. |
| A deadline is added from both UC5 and UC6 and both identify the same deadline | **Planned UC6 integration:** UC1 keeps one task linked to the shared deadline record. |
| A due date exists only in a processed announcement | **Planned UC6 integration:** the date appears in UC6 with the announcement link and supporting wording. |
| The same assignment is present in Canvas and an announcement | **Planned UC6 integration:** the row retains both sources and shows conflicting dates for review. |
| A student adds a deadline twice and restarts | UC1 shows one saved task with the source link. UC6 can show that the deadline has already been added. |
| An announcement, a syllabus, Canvas To Do, and UC1 each supply a dated item | **Generate Calendar** displays all four entries with the corresponding source or local task. |
| An announcement posted earlier lists a deadline within the selected range | The calendar shows the deadline on its due date and links to the earlier announcement. |
| Canvas To Do and an imported UC1 task reference the same deadline | The calendar shows one entry with both references. |
| A syllabus has an ambiguous date and a personal task has no date | The syllabus entry appears under **Needs review** and the personal task under **Undated tasks**. |
| The syllabus is unavailable or AI generation fails | UC6 displays available dated entries with the source warning or an option to retry generation. |
| The student saves a UC3 catalog item and a UC2 citation from different courses | Each item appears in its course group. Searching for part of one title leaves the matching item in its group. |
| The student adds a note, saves the same link again, and restarts | UC4 shows one entry with its note. The student can edit or clear the note, reopen the link, or remove the entry. |
| A saved item has no course metadata | The item appears under **Unknown course** and can still be found by title. |
