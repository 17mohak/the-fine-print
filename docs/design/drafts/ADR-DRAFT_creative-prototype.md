# ADR-NNNN (DRAFT): Creative front-end prototype — scope, isolation and dependency policy

- **Status:** Proposed (draft; not accepted). Takes effect only after the owner records D-32 in `DECISION_LOG.md`.
- **Date:** 2026-11-20
- **Phase / authorisation:** none yet. Depends on D-32 (draft: `D-32_DRAFT.md`). Number to be assigned on merge
  (ADR-0009 exists on the Track C branch).
- **Decision owner:** OWNER for scope (D-32); Engineering for the choices below, within the approved architecture.
- **Related:** TECHNOLOGY_DECISIONS #6 and §E, PRODUCT_EXPERIENCE_SPEC §§1, 3, 8, 9, 10, ADR-0003, ADR-0007,
  ADR-0008, D-21, D-31, `cia/README.md`.

## Context
`web/` is a placeholder (`web/README.md`). The only existing UI is the CIA Evidence Integrity Lab inside
`cia/cia-demo`, which belongs to the assessed Track C work. TECHNOLOGY_DECISIONS #6 already settles React +
TypeScript with Vite; the public-site framework is explicitly deferred (§E). The platform has no API operations
(`api/openapi.yaml` has `paths: {}`) and no data. The owner wants a visually distinctive, interactive prototype of
the Understand → Protect → Act journey on synthetic data, without starting P1.

## Decision (proposed)
1. **Location and stack.** The prototype is a single Vite + React + TypeScript SPA in `web/`. No other framework
   is introduced. A separate public-site framework is **not** chosen here (it stays deferred).
2. **Isolation.** `web/` imports nothing from `cia/`, `platform/` or `core-api`, and makes no network calls. Its
   data are a typed, versioned **synthetic fixture module** whose every record carries a kind
   (`DOCUMENT_SAYS | EXTRACTED | RULE_INDICATES | INTERPRETATION | ASSUMPTION | UNKNOWN`) and a source anchor.
   The fixture shape is a UI contract only; it is **not** the platform API and must not be presented as one.
3. **Honesty in the UI.** Every screen that shows an analysis carries a visible "demonstration — static example"
   marker. External rules appear only as labelled, unverified placeholders; no citation, section number or
   deadline is invented.
4. **Dependencies.** React, ReactDOM, TypeScript, Vite (dev/build) and, if justified in review, at most one small
   animation or layout library. Prefer CSS, the Web Animations API and hand-written SVG. Fonts are self-hosted
   (e.g. via fontsource) with licences recorded. Each dependency is listed here with its reason and pinned by
   lockfile. The OSV recursive scan already in CI will read the lockfile.
5. **Accessibility and motion.** WCAG 2.2 AA target; keyboard-complete; `prefers-reduced-motion` respected; colour
   never the only signal (PRODUCT_EXPERIENCE_SPEC §7).
6. **Verification.** Type-check, lint, build, and a browser smoke test of every route. A CI job is proposed
   separately; none is added by this ADR.
7. **Direction.** The visual direction is chosen after the Stage 2 explorations
   (`docs/design/explorations/`) and recorded as an addendum to this ADR, including how it relates to the
   "annotated paper" recommendation in PRODUCT_EXPERIENCE_SPEC §1.

## Options considered
| Option | Pros | Cons |
|---|---|---|
| A. Vite + React + TS in `web/` (proposed) | Matches decided stack; reusable toward the real SPA; zero backend coupling | Front-end-only claims need care |
| B. Static HTML/CSS/JS in `docs/` only | No dependencies; trivially safe | Not reusable; weak for a stateful product demo |
| C. Next.js or similar | SSR/SEO for the public site | Not decided; larger surface; contradicts "no new framework" |
| D. Extend `cia-demo`'s static UI | Already served by Spring | Mixes assessed Track C work with product design |

## Consequences
- Positive: a convincing, honest prototype; early validation of the five-kind language; no change to the Java build.
- Negative: adds npm supply-chain surface; fixtures can be mistaken for real analysis if labelling slips.
- Enforcement: labelling and isolation are checked in review and by a simple import-boundary lint/test in `web/`
  (to be written during implementation). Nothing about this ADR changes ArchUnit or `verifyBoundaries`.

## Reversibility and revisit triggers
High: delete `web/` and `docs/design/`. Revisit when P1 starts (the fixture shape should then be replaced by the
generated OpenAPI client), when a public-site framework is decided, or if a dependency fails the supply-chain checks.

## Deviation from the approved architecture?
No. It uses the already-decided front-end stack and adds no platform behaviour. It still requires the owner to
record D-32 before any `web/` implementation begins.

## Addendum (draft): typography direction
On 2026-11-21 the owner stated in session that **pairing 3** is good: Bodoni Moda 900 (Rozha One for Devanagari) for brand and display;
IBM Plex Sans with IBM Plex Sans Devanagari for reading, interface and Hindi; IBM Plex Mono for metadata (`docs/design/refined/`,
`/review/pairings`). This is recorded as the owner's stated preference, not as an approval, and takes effect only with D-32.
Open before implementation: native Hindi review; confirm the rupee sign (drawn by the Devanagari companion) beside Latin digits;
replace the check mark with an SVG; review the OFL reserved name "Plex" for any subset or modified build; run a reading test.
