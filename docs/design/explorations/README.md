# Stage 2 design explorations

Three self-contained HTML files. No build, no dependencies, no network; open directly in a browser. Each has a
landing hero and an Intelligence Layer workspace fragment on the same **synthetic** scenario (a fictional health
policy, "Aarogya Select" by the fictional "Kaveri Assure", policy holder "Asha Rao"). Nothing here is the product,
and no direction has been selected.

| File | Idea | Hero interaction | Workspace fragment |
|---|---|---|---|
| [A-proofmark.html](A-proofmark.html) | Investigative broadsheet and proofreader's marks | Loupe over a page of shrinking fine print | Understand: clause ↔ margin notes, red thread, plus Protect ledger and Act summary tabs |
| [B-survey-sheet.html](B-survey-sheet.html) | An agreement surveyed like a building | Floor plan of clauses; hover a room and its doors (dependencies) open | Dependency graph in a line language for certainty, schedule panel, and a timeline with a "what if" |
| [C-stamp-paper.html](C-stamp-paper.html) | Security-print engraving versus the reader's rubber-stamp ink | Click the paper to stamp it | Act: case file, evidence index, per-sentence kinds, strings from sentences to evidence |

Notes
- Fonts are system fonts (Bodoni MT, Bahnschrift, Sitka, Engravers MT and so on) so the files stay dependency-free.
  Rendering differs on machines without them. A real build would self-host chosen faces.
- The "Rule indicates" kind is shown only as an unverified placeholder. No rule, citation or deadline is invented.
- Dates and amounts are illustrative arithmetic on synthetic inputs and say so in the UI.
- C's guilloche and microtext are a graphic language only; no emblem or wording implies any authority.
