# Announcements, deadlines, calendar, saved sources, and To-Do

These workflows are available in the main Swing workspace. **To-Do** and **Saved** persist locally. **Announcements** and **Upcoming Deadlines** read the configured Canvas account.

## UC1 — Manage local To-Do

**Lead** Yue Tang.

Create, complete, reopen, and delete personal tasks in **To-Do**. A task can have a due date. Imported tasks can have either a date or an exact due time and retain their source and course information. The local list survives a restart.

Checked UC5 suggestions and selected UC6 deadlines enter the same task store through the [UC1 task handoff](UC1_TASK_HANDOFF.md). Each import has a stable key and returns a created, already-existing, or failed result. UC6 also reads the task snapshot. Dated tasks can appear in the calendar, and undated tasks remain in To-Do.

## UC4 — Save and reopen course resources

**Lead** Sophia Yang.

1. In **Browse course**, select a resource and click **Save selected resource**, or use the save action on a UC2 citation. The app stores the title, canonical Canvas URL, and available course metadata.
2. Open **Saved**. Links are grouped by course and can be filtered with **Search titles**. Entries with no course name appear under **Unknown course**.
3. Open the source in Canvas, add or clear a personal note, or remove the saved link. Saving the same canonical URL again keeps the existing record and note.
4. With a course already open, check saved items and click **Use as references**. UC2 looks up their canonical links in the active course's Page/PDF catalog. Eligible matches become checked references. The app reports unavailable and cross-course links. A batch that would exceed three references, including defaults, leaves the selection unchanged.

Saved references pass metadata into the question panel. UC2 reads the content on **Send**. See the [content and saved-reference contracts](SHARED_ENTITIES_AND_INTERFACES.md#canvas-content-and-saved-references).

## UC5 — Summarize announcements and import dated To-Do items

**Lead** Ran Yan.

1. In **Announcements**, choose an active Canvas favorite and load its announcements from the past year. Select up to ten using the checkboxes, or click **Select first 10**, then **Summarize selected**. The batch processes announcements sequentially and reports progress and per-announcement outcomes.
2. The shared AI operation returns the summary and candidate deadlines. UC5 offers a candidate as **Potential To-Do** only if it has a title, a parsed due value, and supporting wording found in the source announcement. An announcement with no dated candidates can still have a summary.
3. Review the candidate title, due value, and evidence, then check the ones to keep. **Add selected to To-Do** imports those candidates with the source URL, course code, and stable UC5 import key. A repeated import resolves to the existing task. Failed imports can be retried.

The analysis and import are separate actions. Importing a checked candidate uses the already-validated result. UC6 reads announcement text directly and can discover a due date without the student first running UC5.

## UC6 — Generate a deadline briefing and calendar

**Lead** Anqi Feng.

1. Open **Upcoming Deadlines**. The month controls set the start and end dates. The calendar covers all active Canvas favorites in the configured account and merges in dated UC1 tasks. **Refresh Calendar** loads Canvas assignments and dated local tasks and reuses generated entries for the matching date range when available in the current session.
2. Click **Generate with AI** to collect more source records and request calendar proposals through the shared AI adapter.

   | Source | What the collector supplies |
   | --- | --- |
   | Canvas assignments | Assignment titles, exact due values and source links |
   | Canvas announcements | Authorized text, posting time and source URL, starting 120 days before the selected range |
   | Course syllabus | Authorized syllabus text and its source link |
   | Canvas To Do | Course-scoped records with due values and links when available |
   | Personal To-Do | Dated tasks within the selected range from UC1, with available import metadata |

3. UC6 checks dates, course IDs, source IDs, and explicit due values against the collected records. It preserves date-only and exact-time values, keeps known dated entries, and marks inferred or conflicting dates for review. Unavailable sources and failed generation show warnings. Previously generated entries can be retained for the same date range within the running session.
4. Use **Open Sources** to inspect the selected row's evidence. Use **Add to To Do** to import an eligible course row. The import retains its deadline ID and due value. A row requiring review prompts for confirmation.

```mermaid
flowchart LR
    C["Canvas sources"] --> A["UC5 · Announcements"]
    C --> D["UC6 · Calendar"]
    A -->|"Analyze checked announcements"| AI["UC2 · Shared AI adapter"]
    D -->|"Generate from source records"| AI
    A -->|"Import checked suggestions"| T["UC1 · Local To-Do"]
    T -->|"Read task snapshot"| D
    D -->|"Add selected deadline"| T
```

## Deferred integration

A persistent shared evidence repository for UC5 and UC6, automatic cross-workflow deduplication, and saved AI calendar results across restarts remain deferred. Repeat imports from the same workflow already use stable identifiers. UC6's current calendar reads announcement source text and matches eligible imported deadlines to their local tasks.

## Acceptance examples

| Scenario | Expected behavior |
| --- | --- |
| A saved link is saved again after a note was added | Saved keeps one row and retains the note after restart. |
| A saved Page is in the active course catalog | **Use as references** checks the matching row in UC2 within the reference budget. |
| A student checks several announcements and one analysis fails | The batch continues and reports per-announcement outcomes. |
| An announcement has a dated candidate and an undated action | Both can be discussed in the summary. Only the source-supported dated candidate is offered for import. |
| A checked UC5 candidate fails to import | Other successful imports remain saved. The failed candidate is available to retry. |
| An earlier announcement specifies a deadline within the current month | AI calendar generation can include the date with the announcement as a source. |
| Canvas gives a fixed due value and the model proposes a different value for that source | The unsupported proposal is rejected. The known date remains available. |
| Syllabus access or AI generation fails | Available dated entries remain visible with a warning. |
| A student adds the same UC6 deadline twice and restarts | UC1 contains one saved task. Refreshing UC6 can show the deadline as added. |
