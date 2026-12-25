# ADR-0012: The web application is plain HTML, CSS and JavaScript modules

- **Status:** Accepted (owner direction, 2026-12-25)
- **Related:** D-34, TECHNOLOGY_DECISIONS #6 (React with Vite; superseded for the first release)

## Context
The first release has three views: an introduction, a document workspace and a report. The planned framework would add a
second build, several hundred packages to lock, scan and update, and a looser content policy during development.

## Decision
`web/` holds plain HTML, CSS and ES modules. The service delivers them as they are. Text from a document is only ever
put on the page as text, through one small helper; nothing is parsed as HTML. The content policy allows scripts and
styles from the service itself only, with no inline exceptions.

## Consequences
- No front-end packages at run time and no build step. Tests use Playwright, as a development dependency only.
- State is handled by hand. If the workspace grows accounts, several documents at once or offline use, reconsider a
  framework. The API would not have to change.
