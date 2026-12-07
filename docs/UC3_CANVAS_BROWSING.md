# UC3 — Browse and Read Canvas Course Content

**Lead** Rosalind Zhou. UC3 owns Canvas access, course navigation, and the catalog and item-read implementation used by UC2. **Browse course** displays the course browser and the UC2 question panel in the same Swing workspace.

## Open a course

1. Configure the Canvas base URL and token in **Settings**. See the [startup instructions](../README.md#run-and-test).
2. Open an active course in **Canvas favorites**. The list uses available courses that are both favorited and actively enrolled. **Reload favorites** fetches the list again.
3. The Canvas adapter reads the selected course's home metadata and navigation, then loads the content needed for the current view. The question panel loads its reference catalog for this course.

## Browse a home, Page, or module

| Canvas content | Swing behavior |
| --- | --- |
| Custom home Page | Show the accessible front Page as sanitized, read-only HTML. **Open original in Canvas** opens the current Page's browser URL. |
| Supported same-course Page link in a preview | Resolve the target with Canvas metadata when available and preview the Page in the same pane. If the preview fails, open the Canvas link. |
| Modules link in a preview | Switch to native Modules navigation. |
| Modules, Pages, or Files directory | Expand the relevant tree section to load its rows. Open a resource in the system browser. **Find module PDFs** can scan the selected module's Pages for linked PDFs. |
| Other links and unsupported content | Open the target externally where the source URL is available. |
| Missing or restricted home content | Show available navigation and provide feedback about the unavailable content. |

The preview preserves supported headings, paragraphs, lists, tables and links. Swing has limited HTML support, and the browser is available for complex Canvas layouts. Browser opens use the student's browser session.

## Catalog and on-demand reads

The shared catalog collects course metadata from the available home, Pages, Files, Modules and links discovered in visited Pages. It deduplicates entries by content ID, preserves their locations, and returns warnings for partial results. The browse tree loads module items when a module is expanded. The question catalog can separately enumerate module entries to expose references before a student opens the module.

| Contract | Behavior |
| --- | --- |
| `list_content(course_id, parent_id?, cursor?)` | Returns catalog rows and warnings. A parent can scope the result to home, a directory section, or a module. `next_cursor` continues a paged result. |
| `read_content(course_id, content_id)` | Checks course access and reads one Page by slug or one PDF by `file/<id>`. The PDF path accepts files up to 4 MiB and extracts text when permitted by the document. |
| `CourseBrowseGateway` | Supplies the Swing browser's home metadata, navigation, module items, and linked Page capture through the Canvas adapter. |

UC2 uses the catalog's Page and PDF entries for **Search titles**, whole-item checkboxes, course defaults, and automatic reference selection. The catalog is metadata. The actual item content is fetched as needed for a question. An inaccessible or unsupported resource returns an error or is skipped when used as an automatic candidate. See [shared interfaces](SHARED_ENTITIES_AND_INTERFACES.md#canvas-content-and-saved-references).

UC4 can save a browser item and its course metadata. UC5 and UC6 share the configured Canvas connection for announcements and deadline sources through separate gateways. UC2 owns model calls and the answer Presenter.

## Acceptance examples

| Scenario | Expected outcome |
| --- | --- |
| An active favorite is selected | The course opens by ID. The browse area and UC2 reference catalog use the same course. |
| A custom home links to another Page | A supported Page continues in the HTML preview. **Open original in Canvas** remains available. |
| A course uses Modules for its home | Expand a native module to see its items and open a Page or PDF in Canvas. |
| A Directory or Page is unavailable | Accessible content remains visible. The UI or catalog reports the affected scope. |
| The same PDF appears through two discovery routes | The catalog retains one ID and the known locations. UC2 can read it by ID when answering. |

[Canvas Courses API](https://developerdocs.instructure.com/services/canvas/resources/courses) · [Canvas Pages API](https://developerdocs.instructure.com/services/canvas/resources/pages) · [Canvas Modules API](https://developerdocs.instructure.com/services/canvas/resources/modules)
