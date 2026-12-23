# The Fine Print: design prototype

A clickable look at how the product is meant to feel: a public page and a "case file" workspace for reading one
policy, one question at a time.

> **This is a design prototype, not working software.** The policy, insurer and people are made up. Every highlight,
> explanation and draft was written by hand. Nothing is uploaded, analysed, stored or sent, and no AI model is
> involved.

## Run it

Needs Node.js (developed with 24). No packages to install.

```bash
cd prototype
node serve.mjs      # http://localhost:5173  (PORT=8080 node serve.mjs for another port)
```

| Route | What you see |
|---|---|
| `/` | Public page: a synthetic policy page marked up like a proof, the method, the five "inks", standards |
| `/app` | Workspace: library, document, clause explainer, "read closely", preparing evidence |
| `/review` | Design notes: typography studies, India-first type checks, visual system, earlier workspace |

The **Aa** control changes typography, desk colour and a Hindi language sample.

## What the screens are trying to show

- **Five kinds of statement never blur:** what the document says, what was read out of it, what an external rule
  indicates, our own reading, and what cannot be told. Each has its own type, border and label, not just a colour.
- **"We can't tell" is a designed state**, not an error.
- **The reader acts.** The workspace prepares a draft marked as not submitted; it never files anything.

## Limits

- Two investigations are scripted by hand.
- The Hindi is a sample that no native editor has reviewed.
- No accessibility audit and no reader testing.
- Tracking commitments and reminders (the "Protect" pillar) has no screen in the workspace; only the early
  `explorations/` sketch a ledger.
- No automated tests.

## Editing

Pages are assembled from `src/` by `node build.mjs`; edit `src/`, not the numbered files beside this README.
`tools/` reads the font files to check Devanagari coverage. `explorations/` holds the three first directions.

Fonts are SIL Open Font License 1.1; licence texts are in [`fonts/licenses/`](fonts/licenses/).

Made on 20 and 21 November 2026 with Claude Code under the project owner's direction
([how AI was used](../docs/AI_ASSISTANCE.md)).
