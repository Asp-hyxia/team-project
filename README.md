# Canvas Academic Assistant

## Project Domain

Education / Productivity. A Java Swing application that helps students find Canvas resources, ask questions about course materials with source links, summarize announcements, and organize coursework in a calendar and a persistent local To-Do list.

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

The six use cases below are implemented in the Swing workspace. Canvas reads require authorized course access. AI actions also require a DeepSeek key.

| Use case | Trigger / input | Main flow and successful outcome | Alternative / failure | Lead |
| --- | --- | --- | --- | --- |
| UC1 · Manage To-Do | Use **To-Do**, import checked UC5 suggestions, or add a UC6 deadline | Create, complete, reopen and delete local tasks. Preserve due values and sources on imported tasks and expose them to UC6. | Invalid input or storage failure | Yue Tang (`@happy-soup`) |
| UC2 · Find and Ask About Canvas Resources | Filter **Search titles**, select optional Page or PDF references, then ask a question in **Course questions** | Combine course defaults and selections, read relevant catalog items on demand, stream a cited answer, and support follow-up questions. | Missing or inaccessible references, insufficient evidence, or model failure | Chris Li (`@chrislxn`) |
| UC3 · Browse and Read Canvas Course Content | Select a course from **Canvas favorites** in **Browse course** | Show a custom HTML home or native course navigation, expand modules, preview supported Page links, and open sources in Canvas. Supply UC2 with the Page/PDF reference catalog. | Empty or partial content, inaccessible item, or Canvas failure | Rosalind Zhou (`@RosalindZhou`) |
| UC4 · Save and Reopen Course Resources | Save from **Browse course** or a UC2 citation, then open **Saved** | Group links by course, search titles, keep notes, reopen or remove items, and use eligible saved Pages or PDFs as UC2 references. | Invalid link, storage failure, unavailable reference, or reference limit | Sophia Yang (`@sophiaysh16-spec`) |
| UC5 · Summarize Announcements | Choose a course and check up to ten rows in **Announcements** | Summarize the selected announcements, review candidates with explicit supported due values, and import checked candidates to UC1. | Source or model failure, no dated candidates, or partial import | Ran Yan (`@Asp-hyxia`) |
| UC6 · Generate Deadline Briefing and Calendar | Navigate a month in **Upcoming Deadlines** and choose **Refresh Calendar** or **Generate with AI** | Show Canvas assignments and dated local tasks across active Canvas favorites. AI generation adds results from announcements, syllabi and Canvas To Do. Inspect sources and add eligible rows to UC1. | Partial reads or failed generation show warnings and retain available items. Conflicts are marked for review. | Anqi Feng (`@fbgfaqzxm1003`) |

UC6 reads announcement source text independently of the UC5 summary action. A persisted shared evidence repository and automatic matching of UC5 suggestions to UC6 deadlines remain deferred. See the [academic workflows](docs/ACADEMIC_WORKFLOWS.md).

See [Project Blueprint](PROJECT_BLUEPRINT.md), [Shared Entities and Interfaces](docs/SHARED_ENTITIES_AND_INTERFACES.md), and [Team Work Split](TEAM_WORK_SPLIT.md).

## Domain Entities

| Entity | Main fields | Relevant methods |
| --- | --- | --- |
| `Course` | ID, name, code | `getId()`, `getName()`, `getCode()` |
| `CourseResource` | ID, course ID, title, type, source URL, locations, media type | `getType()`, `getSourceUrl()`, `getLocations()` |
| `SavedResource` | ID, title, canonical URL, optional course metadata and note | `getCourseId()`, `getSourceUrl()`, `getNote()` |
| `Task` | ID, title, completion, optional due value, source and import identifiers | `getDueDate()`, `getDueAt()`, `withCompleted(...)` |
| `Announcement` | ID, course metadata, title, body, posting time, source URL | `getTime()`, `getContent()`, `getSourceUrl()` |
| `AcademicDeadline` | Assignment ID, course ID, title, exact due time, source URL | `getDueAt()`, `getSourceUrl()` |
| `CalendarEntry` | ID, title, course, due value, source links, review/conflict state, optional task link | `getCalendarDate(...)`, `getSourceUrls()`, `isAddedToTodo()` |

## API Usage

| API                                                                      | Purpose                                         | Successful live call?                          |
|--------------------------------------------------------------------------|-------------------------------------------------|------------------------------------------------|
| [Canvas REST API](https://developerdocs.instructure.com/services/canvas) | Read course navigation and academic sources from Canvas. The app exposes its UC2 catalog and item reads through a local MCP server.    | Yes - course listing and Page reading verified |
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

Run `./run.sh` on macOS or Linux, or `.\run.cmd` in Windows PowerShell, from the repository root. These launchers open the same Swing workspace and first-run Settings screen as the JAR. Once connected, choose a course from **Canvas favorites** in **Browse course**. **Course questions** sits alongside the browser. The workspace also provides **Saved**, **To-Do**, **Upcoming Deadlines**, and **Announcements**.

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
The live Canvas announcement test skips when its environment credentials are absent.

Generate a JaCoCo line coverage report with the Maven wrapper:

```sh
./mvnw org.jacoco:jacoco-maven-plugin:0.8.14:prepare-agent test org.jacoco:jacoco-maven-plugin:0.8.14:report
```

Open `target/site/jacoco/index.html`. Use `.\mvnw.cmd` in Windows PowerShell. The quality run merged in [PR #38](https://github.com/Asp-hyxia/team-project/pull/38) measured 100% line coverage for both `entity` (222/222) and `use_case` (1,727/1,727) on Java 11. That run passed 340 tests and skipped one live Canvas test.


### UC2 offline Page question demo

Run `app.Main` in IntelliJ with `--uc2-demo` in **Program arguments**. Enter **When is the project demo?** and select the Project Timeline or use the course default, then click **Send**. Swing displays the simulated answer followed by the title and example Canvas URL of the Page it read.

The UC2 Interactor uses two main Java interfaces, plus an optional PDF reader in the live workspace. `CourseContentGateway` lists resources and reads a whole Page by course and content ID. `QuestionModelGateway` accepts an `AnswerPrompt` and returns the answer. The demo supplies both implementations locally and needs no credentials. The demo citation points to an example Canvas domain.

### UC2 DeepSeek Page question demo

Run `app.Main` with `--uc2-deepseek` in **Program arguments**. Configure `DEEPSEEK_API_KEY` in the local settings file or the environment. Optionally set `DEEPSEEK_MODEL`.

Ask the same question as in the offline demo. This mode sends your question and the sample Page text to DeepSeek, displays the answer as it arrives, then adds the sample Page citation. It uses the built-in course and needs no Canvas credentials.

Keep the window open and send a follow-up to continue the conversation. The window shows each question, formatted answer, and clickable source. DeepSeek receives the most recent six completed turns as context and the current turn's Page references as evidence. Changing courses or closing the window ends that course conversation.

### Optional course defaults

Use **Search titles** in the Page and PDF reference panel to filter the current course. Checked references stay selected while filtered. You can then send a question with or without manually selected references.

For optional course defaults, create `~/.canvas-academic-assistant/uc2-default-references.json` and restart the app. Each key is the full Canvas course URL without a trailing slash. List Page slugs and PDF IDs as shown below.

```json
{
  "https://q.utoronto.ca/courses/444184": ["project-timeline", "file/123456"]
}
```

Use the final path segment of a Canvas Page URL as its slug and the numeric ID from a Canvas PDF URL after `file/`. UC2 includes these resources automatically. Defaults, checked references, and sources the AI requests share a three-item limit.
