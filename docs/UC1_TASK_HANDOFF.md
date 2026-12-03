# UC1 task handoff for UC5 and UC6

**Status:** UC1 contract implemented; UC5/UC6 callers are not yet connected.

UC1 owns the persisted personal To-Do list. UC5 and UC6 should depend on
`use_case.manage_task.TaskHandoffInputBoundary`, not JSON, Swing, or the
concrete `TaskHandoffInteractor`.

At composition time (in `app.AppBuilder` or an app factory), instantiate the
handoff using UC1 storage:

```java
TaskHandoffInputBoundary tasks =
        new TaskHandoffInteractor(new JsonTaskRepository());
```

Use that same instance for UC5 and UC6 when they are wired. For new imports,
run calls on the app's worker rather than Swing's event-dispatch thread.

### UC5: selected suggestion

```java
TaskImportResult result = tasks.importTask(new TaskImportRequest(
        "Join the project group", null, null, announcement.getSourceUrl(),
        stableSuggestionKey, confirmedDeadlineId));
```

The UC5 author must provide a **stable suggestion key** identifying a source
action, not a newly generated UUID or a list index that changes upon reorder.
Use the original canonical announcement URL. Only call the method for student-
selected suggestions. Report CREATED and ALREADY_EXISTS as added; allow retries
for FAILED. This does not run AI analysis.

### UC6: selected deadline

```java
TaskImportResult result = tasks.importTask(new TaskImportRequest(
        deadline.getTitle(), null, deadline.getDueAt(),
        deadline.getSourceUrl(), stableImportKey, sharedDeadlineId));
```

Supply the same *confirmed shared deadline ID* UC5 uses for the same deadline.
Do not infer equality from similar titles. This import preserves exact-time
deadlines as `Instant`; supply `dueDate` instead for date-only evidence.

### UC6: personal calendar input

```java
List<Task> personal = tasks.listPersonalTasks();
```

The returned list and Task entries are immutable. Include tasks with missing
dates in the calendar's "Undated tasks" section. Catch `TaskStorageException`
from snapshot reads; report partial calendar coverage if storage is unavailable.

### Result handling

`TaskImportResult.getStatus()` is `CREATED`, `ALREADY_EXISTS` or `FAILED`.
On CREATED / ALREADY_EXISTS, `.getTaskId()` identifies the canonical task.
On FAILED, `.getFailure()` is `INVALID_INPUT`, `TASK_NOT_FOUND`, or
`STORAGE_ERROR` (the import flow normally returns only INVALID_INPUT or
STORAGE_ERROR).

### Remaining integration work and limitations

- UC5's present summary model does not yet publish selectable structured
  suggestions, so its UI must be extended by its owner.
- UC6 currently has the DeadlineGateway but not full calendar generation/UI.
- This adapter reuses UC1's existing `ManageTaskInteractor` to guarantee
  consistent validation/deduplication rules. It synchronizes imports on one
  `TaskHandoffInteractor` instance only; cross-process concurrent imports and
  independent UI-interactor writes are not atomic. A repository-level atomic
  import operation would be a future hardening task.
- UC1's To-Do Swing tab does not receive a push notification when another
  feature adds a task. Users can click **Refresh**; eventually wire a shared
  change notification when UC5/UC6 integration is complete.
