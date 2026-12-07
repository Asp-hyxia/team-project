# Canvas Academic Assistant

## Project Domain

Education / Productivity. A Java Swing application that helps students find Canvas resources, ask questions about course materials with source links, and manage a persistent local To-Do list.

## User Stories

| ID  | As a student, I want to...            | So that I can...                                            |
|-----|---------------------------------------|-------------------------------------------------------------|
| US1 | Manage personal study tasks           | Keep track of my work                                       |
| US2 | Search Canvas resources and ask about Pages or PDFs | Get answers with links to the course material used |
| US3 | Browse a course and open its content | Find materials across the course home, Pages, Modules, and Files |
| US4 | Organize saved resources by course, search their titles, and add notes | Find useful sources again and remember why I saved them |
| US5 | Summarize an announcement and add selected tasks with explicit deadlines to my To-Do list | Act on instructor updates and weekly briefings |
| US6 | View upcoming deadlines and generate a calendar from Canvas course sources and my personal To-Do list | Plan my course and personal work together |

## Use Cases and MVP

All use cases have a student as the actor and begin with an action in the application. Canvas features require authorized course access; AI features also require a configured model service. On failure, the application displays an error and allows the student to retry.

| Use case                         | Trigger / input                    | Main flow and successful outcome                                          | Alternative / failure                                        | Scope | Lead                            |
|----------------------------------|------------------------------------|---------------------------------------------------------------------------|--------------------------------------------------------------|-------|---------------------------------|
| UC1 - Manage To-Do | Choose a task action in To-Do, import selected UC5 deadline candidates, or add a UC6 deadline (planned) | Manage and persist local tasks, preserve import sources, and provide a read-only task list to UC6. | Invalid task input or storage failure | MVP | Yue Tang (`@happy-soup`) |
| UC2 - Find and Ask About Canvas Resources | Search a course or ask a question with optional Page or PDF references | Search the shared catalog. Use configured defaults and selected sources, and let the agent choose other relevant items when needed. Show the answer with links to the sources used. | No matches, inaccessible source, insufficient evidence, or model failure | MVP | Chris Li (`@chrislxn`) |
| UC3 - Browse and Read Canvas Course Content | Add or open a course, then browse its home and resources | Preview a custom HTML home or show native Modules. Expand modules on demand. Continue supported Page links in the preview and open files or module resources in Canvas. | Empty or partial catalog, inaccessible item, or Canvas failure | MVP | Rosalind Zhou (`@RosalindZhou`) |
| UC4 - Save and Reopen Course Resources | Save a UC3 catalog item or a UC2 answer citation, then open **Saved** | Group saved resources by course, search by title, and add or edit a personal note. Reopen or remove saved links after restart. | Invalid link, no search matches, or storage failure | MVP | Sophia Yang (`@sophiaysh16-spec`) |
| UC5 - Summarize Announcements | Select a course, summarize announcements, then choose dated candidates to add | Show the summary and only source-supported candidates with explicit deadlines. Import checked candidates into UC1 with their due value, announcement link, and course code. | No dated candidates, analysis failure, or an import failure | MVP — UC5→UC1 implemented; UC6 evidence sharing planned | Ran Yan (`@Asp-hyxia`) |
| UC6 - Generate Deadline Briefing and Calendar | Choose courses and a date range, then click **Generate Calendar** or view the deadline timeline | Combine announcements, Syllabus, Canvas To Do, and UC1 tasks with shared AI. Show calendar entries with sources, flag date conflicts, and let the student add course deadlines to UC1. | Empty calendar, partial retrieval, analysis failure, or conflicting dates | MVP | Anqi Feng (`@fbgfaqzxm1003`) |

UC3 supplies the shared course catalog and item reader used by Swing and the UC2 agent. The MVP catalogs Pages and PDFs from the course home, directories, and Modules. Students can select whole resources as references from the same window. See the [UC3 browsing and navigation design](docs/UC3_CANVAS_BROWSING.md) and [shared content contract](PROJECT_BLUEPRINT.md#shared-course-content-contract).

UC2 owns the shared AI module. Use cases that need AI can request a final result or opt in to progressive text through their own Presenter. See the [AI streaming design](PROJECT_BLUEPRINT.md#streaming-in-swing) and [shared AI interface](docs/SHARED_ENTITIES_AND_INTERFACES.md#shared-ai-calls-and-streaming).

Selecting items from **Saved** as UC2 question references is a post-MVP extension. See the [UC4 workflow](docs/ACADEMIC_WORKFLOWS.md#uc4--save-and-reopen-course-resources).

The **Announcements** tab lets students select a course, read Canvas announcements, summarize one or all announcements, and import selected dated candidates into To-Do. UC5 validates that each imported candidate has an explicit due date and supporting wording in the announcement. The UC1 handoff is implemented; publishing announcement deadline evidence to UC6 remains planned. See the [academic workflows and acceptance cases](docs/ACADEMIC_WORKFLOWS.md).

Each of the six members must lead at least one MVP use case. UC1–UC6 are in scope. See [team work split](TEAM_WORK_SPLIT.md).

## Domain Entities

See [Shared Entities and Interfaces](docs/SHARED_ENTITIES_AND_INTERFACES.md) for the six-use-case data model, Java contracts, and implementation status.

| Entity           | Instance variables                                         | Relevant methods                                                        |
|------------------|------------------------------------------------------------|-------------------------------------------------------------------------|
| `Course`         | `id`, `name`, `code`                                       | `getId()`, `getName()`, `getCode()`                                     |
| `CourseResource` | `id`, `courseId`, `title`, `type` (Page/File), `sourceUrl` | `getId()`, `getCourseId()`, `getTitle()`, `getType()`, `getSourceUrl()` |

## API Usage

| API                                                                      | Purpose                                         | Successful live call?                          |
|--------------------------------------------------------------------------|-------------------------------------------------|------------------------------------------------|
| [Canvas REST API](https://developerdocs.instructure.com/services/canvas) | Read authorized course resources through MCP    | Yes - course listing and Page reading verified |
| [Gemini API](https://ai.google.dev/api/generate-content)                 | Answer questions using retrieved course content | Yes - verified with `gemini-3.1-flash-lite`    |
| [DeepSeek Chat Completions](https://api-docs.deepseek.com/api/create-chat-completion/) | Answer UC2 questions from sample Page text | Live streaming verified with `deepseek-flash` in the Swing demo |


## Run and Test

Requires JDK 11+ and Maven. Run `mvn test` for offline tests; API keys are unnecessary for these tests.

### UC2 offline Page question demo

Run `app.Main` in IntelliJ with `--uc2-demo` in **Program arguments**. Enter **When is the project demo?** and select the Project Timeline or use the course default, then click **Send**. Swing displays the simulated answer followed by the title and example Canvas URL of the Page it read.

The UC2 Interactor depends on two Java interfaces. `CourseContentGateway` lists resources and reads a whole Page by course and content ID. `QuestionModelGateway` accepts an `AnswerPrompt` and returns the answer. The demo supplies both implementations locally and needs no credentials. The demo citation points to an example Canvas domain.

### UC2 DeepSeek Page question demo

Run `app.Main` with `--uc2-deepseek` in **Program arguments**. Set `DEEPSEEK_API_KEY` in the local run configuration and optionally set `DEEPSEEK_MODEL` (defaults to `deepseek-flash`).

Ask the same question as in the offline demo. This mode sends your question and the sample Page text to DeepSeek, displays the answer as it arrives, then adds the sample Page citation. It uses the built-in course and needs no Canvas credentials.

Keep the window open and send a follow-up to continue the conversation. The window shows each question, answer, and source. DeepSeek receives the most recent six completed turns as context and the current turn's Page references as evidence. Closing the window ends the conversation.

### Live prototype

For a live demo, import `pom.xml` in IntelliJ and run `app.Main`. Add these environment variables to its run configuration.

| Variable         | Value                                            |
|------------------|--------------------------------------------------|
| `CANVAS_ORIGIN`  | Your Canvas origin, e.g. `https://q.utoronto.ca` |
| `CANVAS_TOKEN`   | Your local Canvas access token                   |
| `DEEPSEEK_API_KEY` | Your local DeepSeek API key                 |
| `DEEPSEEK_MODEL`   | Optional, defaults to `deepseek-flash`     |

In **Browse course**, select an active course from **Canvas favorites** to open it. Use **Search titles** in the Page and PDF reference panel to filter the current course. Checked references stay selected while filtered. You can then send a question with or without manually selected references.

For optional course defaults, create `~/.canvas-academic-assistant/uc2-default-references.json` and restart the app. Each key is the full Canvas course URL without a trailing slash. List Page slugs and PDF IDs as shown below.

```json
{
  "https://q.utoronto.ca/courses/444184": ["project-timeline", "file/123456"]
}
```

Use the final path segment of a Canvas Page URL as its slug and the numeric ID from a Canvas PDF URL after `file/`. UC2 includes these resources automatically. Defaults, checked references, and sources the AI requests share a three-item limit. Keep API credentials in the local run configuration.
