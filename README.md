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

The **Announcements** tab lets students select a course, read Canvas announcements, summarize up to ten checked announcements at a time, and import selected dated candidates into To-Do. UC5 validates that each imported candidate has an explicit due date and supporting wording in the announcement. See the [academic workflows and acceptance cases](docs/ACADEMIC_WORKFLOWS.md).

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
| [DeepSeek Chat Completions](https://api-docs.deepseek.com/api/create-chat-completion/) | Answer course questions, summarize announcements, and generate calendar entries | Live streaming verified with `deepseek-flash` |


## Run and Test

### Run the executable JAR

With desktop Java 11 or later installed, run this command next to the downloaded JAR.

```sh
java -jar canvas-academic-assistant.jar
```

On the first launch, **Settings** opens for you to enter your Canvas base URL and access token. Add a DeepSeek API key to enable AI features, then click **Save and Apply**. You can reopen **Settings** from the workspace later. The app masks token fields and saves the settings in `~/.canvas-academic-assistant/settings.properties`.

To build the JAR yourself, run `./mvnw clean package` on macOS or Linux, or `.\mvnw.cmd clean package` in Windows PowerShell. Share `target/canvas-academic-assistant.jar`, which contains the app and its runtime dependencies.

### Start the application after cloning

Install a desktop **JDK 11 or later**. The first run downloads the pinned Maven version and the project dependencies, so it needs internet access. The [Apache Maven Wrapper](https://maven.apache.org/tools/wrapper/) manages Maven for the project.

Run `./run.sh` on macOS or Linux, or `.\run.cmd` in Windows PowerShell, from the repository root. These launchers open the same Swing workspace and first-run Settings screen as the JAR. Once connected, choose a course from **Canvas favorites** in **Browse course**. The workspace also provides **Course questions**, **Saved**, **To-Do**, **Upcoming Deadlines**, and **Announcements**.

### Optional manual API configuration

For script-driven or existing setups, you can configure the same settings file before starting the app.

Copy [settings.example.properties](settings.example.properties) to the `.canvas-academic-assistant` folder in your home directory and name the copy `settings.properties`.

**macOS and Linux**

```sh
mkdir -p ~/.canvas-academic-assistant
cp -n settings.example.properties ~/.canvas-academic-assistant/settings.properties
```

**Windows PowerShell**

```powershell
$settingsDir = Join-Path $HOME '.canvas-academic-assistant'
New-Item -ItemType Directory -Force $settingsDir | Out-Null
$settingsFile = Join-Path $settingsDir 'settings.properties'
if (!(Test-Path $settingsFile)) { Copy-Item settings.example.properties $settingsFile }
```

Edit that copy and fill in your own values. Enter values without surrounding quotes.

| Setting | Value |
| --- | --- |
| `CANVAS_ORIGIN` | Your Canvas base address, such as `https://q.utoronto.ca` |
| `CANVAS_TOKEN` | Your Canvas access token |
| `DEEPSEEK_API_KEY` | Your DeepSeek API key for course questions, announcement summaries, and calendar generation |
| `DEEPSEEK_MODEL` | Optional model override. The default is `deepseek-flash`. |

You can also import `pom.xml` into IntelliJ and run `app.Main`. Any nonblank environment variable with a name from the table overrides the corresponding setting in the file. Keep credentials in your home directory or local environment.

### Tests

Run `./mvnw test` on macOS or Linux, or `.\mvnw.cmd test` on Windows. The standard suite runs without API credentials.

### UC2 offline Page question demo

Run `app.Main` in IntelliJ with `--uc2-demo` in **Program arguments**. Enter **When is the project demo?** and select the Project Timeline or use the course default, then click **Send**. Swing displays the simulated answer followed by the title and example Canvas URL of the Page it read.

The UC2 Interactor depends on two Java interfaces. `CourseContentGateway` lists resources and reads a whole Page by course and content ID. `QuestionModelGateway` accepts an `AnswerPrompt` and returns the answer. The demo supplies both implementations locally and needs no credentials. The demo citation points to an example Canvas domain.

### UC2 DeepSeek Page question demo

Run `app.Main` with `--uc2-deepseek` in **Program arguments**. Configure `DEEPSEEK_API_KEY` in the local settings file or the environment. Optionally set `DEEPSEEK_MODEL`.

Ask the same question as in the offline demo. This mode sends your question and the sample Page text to DeepSeek, displays the answer as it arrives, then adds the sample Page citation. It uses the built-in course and needs no Canvas credentials.

Keep the window open and send a follow-up to continue the conversation. The window shows each question, answer, and source. DeepSeek receives the most recent six completed turns as context and the current turn's Page references as evidence. Closing the window ends the conversation.

### Optional course defaults

Use **Search titles** in the Page and PDF reference panel to filter the current course. Checked references stay selected while filtered. You can then send a question with or without manually selected references.

For optional course defaults, create `~/.canvas-academic-assistant/uc2-default-references.json` and restart the app. Each key is the full Canvas course URL without a trailing slash. List Page slugs and PDF IDs as shown below.

```json
{
  "https://q.utoronto.ca/courses/444184": ["project-timeline", "file/123456"]
}
```

Use the final path segment of a Canvas Page URL as its slug and the numeric ID from a Canvas PDF URL after `file/`. UC2 includes these resources automatically. Defaults, checked references, and sources the AI requests share a three-item limit.
