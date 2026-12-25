# D-32 (DRAFT — for owner review; not recorded, not in effect)

> **Status of this file:** a proposal prepared for the owner. It is **not** an entry in `DECISION_LOG.md` and
> authorises nothing until the owner records it there. Nothing in it is an approval. Numbering is provisional:
> D-31 lives on branch `cia/a1-a2-kmp-bloom` (PR #2); this draft assumes it follows D-31 and must be renumbered
> if the log changes before it is recorded.

### D-32 · <date to be set by the owner on recording> · Creative exploration and mocked front-end prototype (isolated in `web/`) · **owner decision — PENDING**

- **Request (owner's statement in the working session, 2026-11-20):** a creative-direction, brand and product-experience
  exploration for THE FINE PRINT, with a mocked interactive prototype of the Understand → Protect → Act journey on a
  synthetic Indian consumer scenario. The owner's brief states the approved attitude ("Consumer Rebellion on the
  surface, Intelligence Layer underneath") and lists what is and is not authorised (summarised below).
- **Evidence held in this repository:** the owner's brief only. No faculty, legal or security approval is claimed or
  needed for this scope; none is held.
- **Proposed decision:** a **front-end-only, client-side, synthetic-data prototype** may be designed and built under
  `web/`, using the already-decided stack (TECHNOLOGY_DECISIONS #6: React + TypeScript with Vite).

**In scope if recorded**
- Brand identity, visual system and public landing experience.
- Mocked, interactive product screens driven by a clearly labelled synthetic data module.
- Client-side interactions and visualisations, including source-to-interpretation links and a clause
  relationship view.
- Front-end dependencies, each justified in the ADR and kept to a minimum.
- Design exploration material under `docs/design/`.

**Explicitly not authorised (unchanged)**
- P1–P7 and any production implementation: document ingestion, storage of real consumer documents, production AI or
  regulatory interpretation, authentication or user-data infrastructure, workers, brokers, new infrastructure.
- Any change to security-critical architecture, existing architectural boundaries or approval gates.
- Any dependency of the platform on `web/`, or of `web/` on `platform/`, `core-api` implementations or `cia/*`.
  The prototype calls **no** backend, including `cia-demo`'s `/algo/*` endpoints.
- Any edit to the assessed Java algorithms or to `cia/*`.
- Real personal data, real insurers' or persons' documents, or fabricated regulatory text.

**Conditions**
1. All content is **synthetic and labelled**; mocked results are labelled as demonstrations, never as live analysis.
2. The five-kind language (PRODUCT_EXPERIENCE_SPEC §3) and the safety-copy rules (§8) are kept. External rules in the
   prototype are shown only as clearly labelled, unverified placeholders until a verified source exists.
3. No claim of security, compliance, regulator or government affiliation, or legal advice.
4. Work lands on its own branch and PR, separate from PR #2 (Track C) and from `p0/scaffolding`.
5. New dependencies pass the repository's supply-chain checks (OSV scan, SBOM approach of ADR-0007) before merge.
   Any CI change (for example a Node job) is proposed separately and not made silently.
6. Fonts and any other assets are self-hosted, with licences recorded.

- **Relationship to earlier entries:** does not alter D-21 or D-31. Narrows `web/README.md`'s "no UI implementation is
  authorised in P0" for this prototype only, and only once recorded. PRODUCT_EXPERIENCE_SPEC §1's "annotated paper"
  direction remains a technical recommendation; this prototype may adopt, adapt or depart from it, and the outcome
  would be recorded in the ADR.
- **Reversibility:** high. The prototype is isolated under `web/` and `docs/design/`; deleting those removes it.
- **Dependencies / open items:** the owner records or amends this entry; the ADR (`ADR-DRAFT_creative-prototype.md`)
  is accepted or revised alongside it; a verified rules source is a prerequisite for any non-placeholder rule content.
