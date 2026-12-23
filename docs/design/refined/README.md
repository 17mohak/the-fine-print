# Refined direction: the proof desk, as one connected local site

Status: **design exploration for owner review.** Nothing here is integrated, committed or selected as final. It lives under
`docs/design/`, outside the Gradle build. CIA-3, PR #2, the backend and production infrastructure are untouched. All
content is synthetic; there is no backend, no document processing and no persistent consumer data.

## Run it

```powershell
cd docs\design\refined
node serve.mjs
```

Then open **http://localhost:5173**. The server has no dependencies, binds to 127.0.0.1 only, serves only this folder, and
adds clean routes. (`node build.mjs` regenerates the pages from `src/`; only needed after editing `src/`.)

| Route | What it is |
|---|---|
| `/` | The publication: proof-galley hero, method, the five inks, standards |
| `/app` | The calm workspace: library → document → explainer → read closely → prepare |
| `/review` | **Review hub:** four guided journeys with deep links, the decisions, the run notes |
| `/review/pairings` | Three complete typography pairings (display + reading + interface + metadata + Devanagari), visual rhythm, scoring, recommendation |
| `/review/india` | India-first checks: coverage read from the font files, conjuncts, numerals, mixed lines, wrapping, fallback, licensing |
| `/review/before-after` | What the simplification changed; light vs dark desk |
| `/review/system` | Provenance language, colour, grid, relationships, motion, responsive, lifecycle |
| `/review/typography` | The earlier four single-treatment comparison (A–D) |
| `/app/previous` | The previous, denser workspace, for comparison |

The **“Aa” control** at the bottom-left of every page changes the typography pairing, the language sample (English / हिन्दी) and
the desk colour for the whole site. It is saved in this browser only (`localStorage`) and applied before first paint. URL
parameters (`#type=p1&lang=hi&theme=dark`) override for one load and are never stored; the comparison frames use them.

## What the typography system is now
Not one winner: **roles.** Brand/display is A's Bodoni Moda 900 (Rozha One for Devanagari). Reading, interface and Hindi come
from one family per pairing. Metadata is IBM Plex Mono. Three pairings are rendered from identical content:
1. **A + B**: Inter + Noto Sans Devanagari
2. **A + D**: Source Sans 3 + Hind, with Literata + Tiro Devanagari Hindi as the warm accent voice
3. **A + hybrid**: IBM Plex Sans + IBM Plex Sans Devanagari (one engineered family across scripts and mono)

**Decision: pairing 3**, chosen by the owner in session on 2026-11-21 (a stated preference, not yet a DECISION_LOG entry). It was
recommended from renders and verified font data, not reader tests. Pairing 2 stays as the warm alternative (swap only the reading family). See `/review/pairings` for the six-criterion comparison.

## India-first: what was verified
- **Coverage is read from the files themselves** by `tools/font-check.mjs` (no dependencies; reads the WOFF2 container and the
  cmap, GSUB and GPOS tables). Output: `fonts/COVERAGE.json`. `tools/font-missing.mjs` lists missing code points.
- Every companion has all Hindi-critical characters, including the loanword signs ऑ ॉ ॅ, nukta consonants, Devanagari digits,
  danda, ZWJ/ZWNJ and the Devanagari shaping features. Noto Sans Devanagari and Tiro Devanagari Hindi cover the whole block;
  Hind, Plex Sans Devanagari and Rozha One lack only Vedic, Dravidian-transcription and extended letters.
- **Findings that change the design:** ₹ (U+20B9) is in none of the Latin faces, so the Devanagari companion draws it; ✓ is in
  no font here (use an SVG); Devanagari has no italic except Tiro, so "our reading" never relies on italic alone.
- **Licensing:** every family is SIL OFL 1.1, checked from Fontsource's metadata and the upstream or Google Fonts licence file.
  Licence texts are in `fonts/licenses/`. Source Sans 3 and IBM Plex reserve a font name; subsetting needs a review before
  production. Not legal advice.

## Honest limits
- The Hindi is a design sample (hero, navigation, labels, Question 1 of each scenario). A native Hindi editor must review it.
- Two investigations are scripted by hand. Accessibility has not been audited. No readers have tested any of it.
- Verified in a browser pane: every route returns 200 with no failed font requests; the journey landing → Hindi → pairing 2
  → workspace carries preferences across pages; the workspace journeys, the pairings and India-first pages render. No
  automated tests exist for this work.
- Fonts: 31 WOFF2 files, about 1.2 MB, self-hosted from `fonts/`. The 12 Devanagari and Plex Sans files were added for the pairing study.
- Integration into `web/` still needs the D-32 decision to be recorded (drafts in `docs/design/drafts/`).
