# CSC207 Team Project - Team Work Split

The six use case leads below own their workflows and coordinate the boundaries they share. The module labels M1–M6 appeared in the early work split. The table reflects ownership and integration in the current Swing workspace.

## Use case leadership

| Use case | Lead | Responsibility and integration evidence |
| --- | --- | --- |
| UC1 · Manage Local To-Do | Yue Tang (`@happy-soup`) | Own local tasks and storage. Provide the task snapshot to UC6 and accept selected UC5 and UC6 imports. |
| UC2 · Find and Ask About Canvas Resources | Chris Li (`@chrislxn`) | Own the Java MCP client integration, Page/PDF question flow, prompts, streamed citations, and DeepSeek operations used by UC5 and UC6. |
| UC3 · Browse and Read Canvas Course Content | Rosalind Zhou (`@RosalindZhou`) | Own Canvas REST access, the course browser, and the catalog and item-read MCP tools. The original Gemini Page flow is legacy. |
| UC4 · Save and Reopen Course Resources | Sophia Yang (`@sophiaysh16-spec`) | Own saved links, grouping and search, notes, and the **Use as references** entry that hands selected links to UC2. |
| UC5 · Summarize Announcements | Ran Yan (`@Asp-hyxia`) | Own announcement retrieval and UI, up-to-ten summarization batches, candidate validation, and checked task imports to UC1. |
| UC6 · Generate Deadline Briefing and Calendar | Anqi Feng (`@fbgfaqzxm1003`) | Own collected sources, date-range reconciliation, calendar UI and selected imports to UC1. |

Each use case has its own input boundary, interactor, presenter, and UI entry in the workspace. [AppBuilder](src/main/java/app/AppBuilder.java) composes the workflows and their adapters.

## Shared handoffs

| Handoff | Responsibility |
| --- | --- |
| UC3 → UC2 · Course catalog and authorized Page/PDF reading | Rosalind owns the Canvas adapter and server tools. Chris owns the Java client and reference selection. |
| UC3 / UC2 → UC4 → UC2 · Saved links | UC3 and UC2 supply citation or resource metadata. Sophia owns the Saved selection UI. Chris owns matching the selected links and enforcing the question reference budget. |
| UC2 → UC5 / UC6 · Shared AI | Chris supplies typed announcement and calendar operations. Ran and Anqi own validation and presentation in their respective workflows. |
| UC5 / UC6 → UC1 · Task imports | Ran and Anqi supply checked source records and stable import keys. Yue owns task validation, deduplication, and persistence. |
| UC1 → UC6 · Task snapshot | Yue exposes local tasks through the handoff. Anqi consumes dated tasks in the calendar and uses deadline IDs to identify prior UC6 imports. |

UC6 reads announcement source text from Canvas. The shared UC5/UC6 evidence store and cross-workflow matching remain deferred. See [Shared Entities and Interfaces](docs/SHARED_ENTITIES_AND_INTERFACES.md) and [Academic Workflows](docs/ACADEMIC_WORKFLOWS.md).

## Development workflow

1. Branch from the latest `main` and open a PR with a clear use case or integration scope.
2. Describe tests, run instructions, and any known limitations.
3. Request review from another team member.
4. Update the affected contracts and workflows when behavior changes.

### PR checklist

- [ ] Clear Use Case or shared-module objective
- [ ] Relevant Java implementation and/or tests
- [ ] No credentials or private Canvas course files committed
- [ ] Code compiles and tests run
- [ ] UI and API failures are handled
- [ ] Reviewed by at least one teammate
- [ ] Relevant Blueprint/README changes documented

See the [Project Blueprint](PROJECT_BLUEPRINT.md) for MVP scope, architecture and course milestones.
