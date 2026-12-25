# The web application

Plain HTML, CSS and JavaScript modules, served by the application as they are. There is no build step and nothing is
loaded from other hosts ([why](../docs/adr/0012-plain-web-application.md)).

| File | What it is |
|---|---|
| `index.html` | The introduction |
| `read.html`, `js/read.js` | Adding a document, reading it, the report, removing it |
| `js/document-view.js` | The document: text with marks, contents, search results, pages |
| `js/panel.js` | Findings, open questions, figures, checking a quotation |
| `js/report.js` | The report and its download |
| `js/api.js`, `js/dom.js` | Calls to the service; building elements |
| `css/base.css` | Colours, type, and the four kinds of statement |

Two rules keep it safe: text from a document only ever goes onto the page as text (`h()` in `js/dom.js`), and the
content policy sent by the service allows no inline script or style.

To work on it, run the application with `SPRING_WEB_RESOURCES_STATIC_LOCATIONS=file:web/,classpath:/static/` and reload
the page after a change. The browser tests are in [`e2e/`](../e2e/README.md).

The fonts are Bodoni Moda and IBM Plex Sans under the SIL Open Font License; see `fonts/licenses/`.
