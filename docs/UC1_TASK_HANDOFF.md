# UC1 task handoff for UC5 and UC6

UC1 persists local tasks in `~/.canvas-academic-assistant/tasks.json` through `JsonTaskRepository`. [AppBuilder](../src/main/java/app/AppBuilder.java) uses the same `TaskHandoffInteractor` for both callers. UC5 reaches it through `TaskImportGateway`. UC6 uses `DeadlineTaskGateway` and the app-level `DeadlineTaskAdapter`. Both imports run on the application worker.

## Imports

| Field | UC5 announcement suggestion | UC6 course deadline |
| --- | --- | --- |
| Title and due value | Student-selected candidate with a verified date or exact time | The selected calendar row's displayed title and date or exact time |
| Source | Canonical announcement URL | The calendar row's source URL when available |
| Course | Announcement course code when available | Calendar row's course code when available |
| Stable import key | `uc5:<courseId>:<announcementId>:<normalizedTitle>:<due>` | `uc6:<deadlineId>` |
| Deadline ID | Unset | The calendar row's stable deadline ID |

A `TaskImportRequest` retains a date-only `LocalDate` or an exact `Instant`. Each caller returns an outcome through its Presenter. `TaskImportResult.getStatus()` reports `CREATED`, `ALREADY_EXISTS`, or `FAILED`. A successful or duplicate import identifies the stored task through `getTaskId()`. Import retries reuse the existing task when the import key or supplied deadline ID matches.

UC5 offers each selected candidate separately and lets the user retry failed items. In UC6, selecting **Add to To Do** on an eligible row creates or reuses a task, then refreshes the calendar and To-Do view. Inferred dates prompt for confirmation.

## Calendar input

`listPersonalTasks()` returns the current local task snapshot to UC6. UC6 uses dated tasks in the calendar and can match imported assignments and cached generated entries back to their tasks by deadline ID. Undated tasks remain in **To-Do**. The To-Do tab refreshes when selected.

## Deferred work

Sharing one persisted evidence record or automatically equating UC5's announcement candidate with a UC6 course deadline remains deferred. UC5 and UC6 each support repeat imports with their own stable identifiers. See [academic workflows](ACADEMIC_WORKFLOWS.md).
