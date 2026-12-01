# Announcements, deadlines, calendar, saved sources, and To-Do

This planned design covers UC1, UC4, UC5, and UC6 and their handoffs with UC2 and UC3. Students can browse announcements, upcoming deadlines, and the generated calendar on the Swing Dashboard. Saved sources and To-Do each have their own view.

## UC1 — Manage local To-Do

**Lead** Yue Tang. The student opens To-Do and can create, complete, reopen, or delete a personal task. The task list is saved locally and restored on restart.

UC5 and UC6 use the same UC1 create-task boundary for imports. Each request contains a title, optional due date or time, original source link, stable import key, and a shared `deadlineId` when the task refers to a known course deadline. UC1 validates and persists each task. It returns a created, already-existing, or failed result for each request. Repeated imports with the same key, or with the same confirmed deadline ID from UC5 and UC6, resolve to one task. Tasks created directly in UC1 need only a title.

Adding a deadline creates a personal task with the displayed due value. The student manages that task in UC1. Later changes to source evidence are shown in UC6, and the student can update their personal task in UC1.

UC1 also supplies a read-only task list to UC6 when the calendar is generated. It includes the stable task ID, title, optional due date or time, completion state, and any source link or deadline ID from an import. A task without a date remains available in To-Do and appears under **Undated tasks** in the calendar view.

## UC4 — Save and reopen course resources

**Lead** Sophia Yang.

1. The student clicks **Save** on a UC3 catalog entry or a UC2 answer citation. UC4 saves the title, canonical Canvas link, and course ID and name when available. Saving the same link again keeps the existing record and its note.
2. The student opens **Saved**. UC4 groups entries by course and displays the course names. Entries without course metadata appear under **Unknown course**. A case-insensitive title search filters the entries within their course groups.
3. The student can add, edit, or clear one optional personal note per item. The saved link, course, and note persist locally across restarts.
4. Selecting **Open** launches the original Canvas link in the browser, where Canvas applies its normal access rules. **Remove** deletes the local saved entry.

**Post-MVP** Students can select eligible saved Pages or PDFs and reuse them as whole-resource references through UC2's existing selection flow.

## UC5 — Summarize announcements and suggest To-Do items

**Lead** Ran Yan. The Dashboard shows recent authorized announcements in a separate group for each configured course. An announcement row shows its title, posting date, Canvas link, and a **Summarize** button. Each course group can display its own loading or access error so other courses remain usable.

1. The student clicks **Summarize** on one announcement. The UC5 Controller passes its course and announcement IDs to the UC5 Interactor, which retrieves the selected announcement body through the shared Canvas read adapter.
2. UC5 calls UC2's shared announcement analysis once on a worker thread. The final result contains the summary, any suggested tasks, and deadline candidates with supporting wording. See the [shared AI interface](SHARED_ENTITIES_AND_INTERFACES.md#shared-ai-calls-and-streaming).
3. UC5 checks the suggestions and dates against the announcement. Its Presenter displays the summary and an unchecked list of actionable suggestions below the announcement. Each suggestion shows a title, any supported due date, and a source link. For example, “Join the project group” can be a suggestion with no due date. Verified deadline evidence goes to the shared repository so UC6 can reuse it in the timeline and calendar, independently of the student's selection.
4. The student checks one or more suggestions and clicks **Add selected to To-Do** once. UC5 submits each selected item through the UC1 create-task boundary without a second AI call. UC1 stores them in the local To-Do list. UC5 marks created and already-existing items as added and lets the student retry any failed items.
5. Show a retry if analysis fails. If saving shared deadline evidence fails, keep the summary and suggestions visible and report that failure separately. Reprocessing the same announcement can safely update its evidence.

Weekly briefings are ordinary announcement inputs. An announcement can contain several deadlines, one deadline, or none. UC5 extracts them when a student requests a summary. UC6 can also analyze an announcement whose evidence has yet to be recorded.

## UC6 — Generate a deadline briefing and calendar

**Lead** Anqi Feng (`@fbgfaqzxm1003`). The student opens **Upcoming deadlines** in the Dashboard and selects a date range. UC6 reads Canvas assignment due dates for the selected courses through the shared Canvas adapter. It records that evidence in the same deadline repository that UC5 uses for announcement-derived dates.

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

## Shared deadline records and interfaces

```mermaid
flowchart LR
    A["UC5 · Summarize one announcement"] --> AI["UC2 · Shared AI"]
    AI --> A
    A -->|"Announcement evidence"| D["Shared DeadlineRepository"]
    C["Canvas assignment due dates"] -->|"Assignment evidence"| D
    D --> U["UC6 · Deadline briefing and calendar"]
    B["UC3 · Announcements, Syllabus, Canvas To Do"] --> U
    T["UC1 · Local To-Do"] -->|"Read personal tasks"| U
    A -->|"Add selected suggestions"| T
    U -->|"Calendar source records"| AI
    AI -->|"Proposed entries with source IDs"| U
    U -->|"Add a course deadline to To-Do"| T
```

The shared repository is the app's source of truth for course deadline evidence. UC1 remains the source of truth for personal tasks. Each `AcademicDeadline` has a stable ID, course ID, title, due date or time when known, and source evidence. Evidence records the source kind, Canvas source ID or link, reported due value, and supporting wording when a date comes from an announcement or syllabus.

- Match evidence within the same course. A matching Canvas assignment ID or canonical assignment link can associate an announcement with the assignment's deadline record. Keep the deadline ID stable when adding evidence to an existing record.
- Make reprocessing an announcement or refreshing an assignment idempotent. Associate a repeated observation with the same source and deadline. When the match is uncertain, flag it for review.
- Keep evidence from each source when dates disagree. Show conflicting values and reserve **Add to To-Do** for rows with a usable date. Preserve date precision when handing it to UC1. If relative wording cannot be resolved from the source, record it for review with the original wording.

| Contract | Handoff |
| --- | --- |
| Shared Canvas reads | UC3 supplies the authenticated Canvas adapter. UC5 reads announcements. UC6 reads announcements, syllabi, Canvas To Do items, and the assignment due dates used for the existing briefing. |
| Announcement analysis | A Java interface receives one announcement and returns a summary, suggested tasks, and deadline candidates with supporting wording. UC5 presents the summary and validated suggestions. |
| Calendar generation | UC6 passes scoped source records to the shared AI operation and validates the returned entries and source IDs before showing the calendar. |
| `DeadlineRepository` | UC5 submits announcement evidence. UC6 records validated course deadline evidence and reads it for the timeline and calendar. Use a local repository that survives restart. |
| UC1 read-task boundary | UC6 reads a snapshot of personal tasks from UC1 when generating the calendar. |
| UC1 create-task boundary | UC5 submits the selected suggestions in one UI action. UC6 submits a selected deadline. UC1 persists each item using its import key and known deadline ID and returns its individual outcome. |
| Saved-source input | UC2 and UC3 pass the title, canonical source link, and available course ID and name. UC4 owns the Saved view, search, and local persistence of links and notes. |

## Acceptance examples

| Scenario | Expected result |
| --- | --- |
| A weekly announcement lists two assignment deadlines and one action without a due date | **Summarize** displays three unchecked suggestions and publishes two sourced deadlines for UC6. UC1 stays unchanged until the student confirms an import. |
| An announcement contains information with no student action | UC5 shows the summary with an empty suggestion list. |
| The student selects two of three suggestions and clicks **Add selected to To-Do** | UC1 shows exactly two new tasks, with a date where supported and a link to the announcement. The unselected suggestion stays in UC5. |
| One selected suggestion saves and another fails | UC5 marks the saved item as added and lets the student retry the failed item. A repeated import uses the same key. |
| A deadline is added from both UC5 and UC6 and both identify the same deadline | UC1 keeps one task linked to the shared deadline record. |
| A due date exists only in a processed announcement | The date appears in UC6 with the announcement link and supporting wording. |
| The same assignment is present in Canvas and an announcement | The row retains both sources. Conflicting dates are visible for review. |
| A student adds a deadline twice and restarts | UC1 shows one saved task with the source link. UC6 can show that the deadline has already been added. |
| An announcement, a syllabus, Canvas To Do, and UC1 each supply a dated item | **Generate Calendar** displays all four entries with the corresponding source or local task. |
| An announcement posted earlier lists a deadline within the selected range | The calendar shows the deadline on its due date and links to the earlier announcement. |
| Canvas To Do and an imported UC1 task reference the same deadline | The calendar shows one entry with both references. |
| A syllabus has an ambiguous date and a personal task has no date | The syllabus entry appears under **Needs review** and the personal task under **Undated tasks**. |
| The syllabus is unavailable or AI generation fails | UC6 displays available dated entries with the source warning or an option to retry generation. |
| The student saves a UC3 catalog item and a UC2 citation from different courses | Each item appears in its course group. Searching for part of one title leaves the matching item in its group. |
| The student adds a note, saves the same link again, and restarts | UC4 shows one entry with its note. The student can edit or clear the note, reopen the link, or remove the entry. |
| A saved item has no course metadata | The item appears under **Unknown course** and can still be found by title. |
