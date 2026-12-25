# DECISION_LOG.md

**v0.2.1 · 2026-11-20.** Architecture **APPROVED v0.2.1 direction** (D-21, 2026-11-20, subject to unresolved decisions, limitations and review gates) · Implementation **AUTHORISED FOR TRACK P, P0 ONLY** (P1–P7 and Track C C0–C3 NOT AUTHORISED) · Opus handover **READY FOR P0 ONLY** · Consumer validation **WAIVED AS A DEVELOPMENT GATE, NOT PASSED**. **D-21 RECORDED 2026-11-20.** v0.1 of this log is in `_archive/architecture_v0.1/`. (Superseded note: D-21 was reserved in v0.1/v0.2 and is now recorded below.)

Consolidates `Gate1B/12` (L1–L9, retained there as history) and adds architecture-transition decisions. Dates are actual. Format per significant decision: decision · rationale · evidence · alternatives · trade-offs · confidence · reversibility · dependencies.

## Carried forward (from Gate1B/12)
L1 Ombudsman ceiling ₹50L; cooling-off ≥1 day; RB-IOS 2026 figures (official-host for first two; RB-IOS = **mirror**). L2 Health moratorium cited to IRDAI circular (mirror), not s.45; s.45 life-only (legal interpretation required). L3 "1,37,361" = G&H combined; ≈56% figure withdrawn. L4 Submission-on-behalf is sector-specific. L5 Samadhan fee = ₹999 + 20% + GST (vendor page). L6 C1/C2 remain candidates (now **non-gating**). L7 amended stop rule — retained as a **deferred research programme**, no longer a development gate (see D-10). L8 official-host vs mirror distinction in register. L9 demand / WTP / technical differentiation / regulatory feasibility kept separate.

## New decisions
### D-10 · 2026-11-20 · Consumer validation waived as a development gate — **owner decision**
- **Decision:** Consumer validation is **WAIVED AS A DEVELOPMENT GATE**. It is not passed or completed.
- **Rationale (as stated by owner; none added):** the owner wishes to proceed with the original product vision rather than delay development until consumer validation is complete.
- **Evidence:** none for demand; this is a sequencing choice.
- **Alternatives:** validate first (Gate1B/10 plan); concierge-first; narrow MVP. Not chosen by owner.
- **Consequences:** development may be *prepared* now; architecture proposed; implementation reserved for a separate Opus session. Interviews NOT CONDUCTED; concierge NOT CONDUCTED; WTP UNVALIDATED; PMF UNVALIDATED; general-AI benchmark NOT COMPLETED; competitor testing INCOMPLETE.
- **Risks:** building unwanted features; trust/upload barriers unexamined; general-AI parity unknown; episodic usage; regulatory exposure; sunk engineering cost.
- **Confidence:** n/a (owner's call). **Reversibility:** high — protocols retained and activatable. **Dependencies:** none; validation assets stay in `Gate1B/`.
- **Mitigation in design:** modular architecture so domain modules can be added/dropped; validation hooks (RESEARCH_BACKLOG §D); no real users/sensitive documents until production-critical items close.

### D-11 · Architecture and build preparation authorised (owner) — status: AUTHORISED; architecture direction now **APPROVED v0.2.1** (D-21).
### D-12 · Implementation reserved for a separate Opus session; not begun; **authorised for Track P, P0 ONLY** (D-21); everything else NOT authorised.
### D-13 · Original vision, pillars and domain breadth preserved. No narrowing without explicit approval.
### D-14 (revised v0.2) · TECHNICAL RECOMMENDATION — modular monolith in Java as the platform core; Python worker only for OCR/layout, connecting solely to a Java worker broker over mTLS (no storage URLs, no internet; all untrusted parsing in the worker); model-provider access only via the Java gateway. Rationale: CIA requires Java business logic; complexity of microservices not justified. Alternatives: microservices; Python-core. Confidence medium-high. Reversible (module boundaries kept). Depends on owner approval.
### D-15 · TECHNICAL RECOMMENDATION — provenance-first design: no user-visible "document says" statement without a Java-side verified source anchor; six-kind statement taxonomy. Confidence high. Hard to reverse once data exists → decide now.
### D-16 · TECHNICAL RECOMMENDATION — regulatory knowledge is versioned, effective-dated, reviewed data with a verification status including host class; never static prompt text. Confidence high.
### D-17 · TECHNICAL RECOMMENDATION — external submission is a separately controlled capability, default OFF, per-channel, requiring recorded authorisation evidence and legal sign-off. Confidence high.
### D-18 · TECHNICAL RECOMMENDATION — commitments: extracted dates are CANDIDATES; only user-confirmed commitments generate reminders. Confidence high.
### D-19 (revised v0.2) · CIA algorithm placement and ISOLATION (proposal, see CIA_REQUIREMENTS_MATRIX): KMP + suffix array/LCP (Unit 4), Bloom filter (CO5/Unit 6), heap + DSU (Unit 2) live in isolated `cia-algorithms`/`cia-bench`/`cia-demo`; the platform has no dependency on them; production uses standard adapters behind `core-api` SPIs; promotion needs the seven-point process and owner approval (default none). Status: PROPOSED; needs faculty scope approval. Confidence medium-high.
### D-20 (revised v0.2) · OWNER-STATED BOUNDARY; faculty policy OPEN — the CIA guide requires "your own Java implementations" and an individual viva and is silent on AI assistance. **Rule: no Opus-generated assessed algorithm bodies (nor their tests, baselines, benchmarks, analysis, report or viva material) until faculty confirms the AI-assistance policy in writing and the owner records it here.** Opus may build platform code outside `cia-*` and `core-api` SPI scaffolding (disclosed). Missing and visible: CO definitions, unit-to-CO mapping, dates, team size, faculty scope approval.

### D-21 · RECORDED 2026-11-20 — Architecture direction approved; initial build authorisation Track P, P0 ONLY · **owner decision (explicit approval given in chat 2026-11-20)**
1. **Architecture: APPROVED as the v0.2.1 architectural direction**, subject to the documented unresolved decisions, limitations and review gates (TECHNOLOGY_DECISIONS section A; RESEARCH_BACKLOG; Review findings v0.2.1 below). "Direction" approves structure and principles; it does **not** resolve KMS/HSM, hosting/region/residency, IdP, LLM providers, cloud OCR, retention, reminder channels, UI languages or CIA scope, and is **not** security, legal or product validation.
2. **Initial build authorisation: Track P, P0 ONLY.** **P0 scope (exact):** infrastructure only — repository skeleton, Gradle modules, CI (build, tests, ArchUnit, dependency/secret scan, SBOM), ADR template, `core-api` SPI interfaces/DTOs (no logic), OpenAPI skeleton, Docker Compose dev stack with stubs, commit-attribution rules; **empty placeholders only for `cia/`**. **P0 exclusions (exact):** P0 must **not** implement encryption/key management, RLS/tenant context, the worker or broker, canonicalisation/provenance logic, search indexes, production `QuoteVerifier` adapters, or any assessed algorithm.
3. **Track P, P1–P7: NOT AUTHORISED.** (Each requires its own recorded authorisation.)
4. **Track C, C0–C3: NOT AUTHORISED for implementation.** Faculty inputs (CO definitions and unit mapping, dates, AI-assistance policy, team size, scope approval) remain outstanding.
5. **G0 (end of P0):** the owner must confirm exact versions (TECHNOLOGY_DECISIONS #2) and the D-20 path before any further phase is considered.
6. **G0-SEC (precondition for P1):** a security-specialist review of the encryption/key, RLS/tenant-context and worker-isolation designs is required **before P1 implements those controls**. It is not a production-security approval.
7. **No real personal documents or sensitive user data** in any environment (development, test, demo).
8. **No assessed algorithm bodies, tests, benchmarks or report material generated by Opus** without the written faculty AI-assistance policy **and** recorded owner approval (D-20 stands).
9. **Preserved unchanged:** consumer validation WAIVED AS A DEVELOPMENT GATE, NOT PASSED (D-10); demand, willingness to pay and product-market fit UNVALIDATED; general-AI benchmark NOT COMPLETED; regulatory research PARTIALLY VERIFIED (no rule approved for deterministic evaluation; mirror-hosted sources remain V2); original vision and domain breadth PRESERVED.
**Effect on other entries:** D-14–D-19 and D-22–D-29 are approved **as v0.2.1 direction only**, subject to gates and unresolved items; **D-20 remains OPEN (faculty policy)**; D-25 is adopted; no other phase's authorisation is altered.
**Rationale:** owner's direction after reviewing v0.2 and v0.2.1; limits risk by authorising non-sensitive infrastructure first and gating security-critical implementation on specialist review. **Evidence:** architecture reviews recorded below; no market or security validation. **Alternatives considered:** approve P0–P1 together (rejected pending G0-SEC); defer all building until KMS/hosting decided (not needed for P0). **Trade-offs:** slower start on the evidence core; clearer risk control. **Confidence:** medium for direction; low where dependent on unresolved decisions. **Reversibility:** high (P0 is scaffolding). **Dependencies:** G0 version confirmation; G0-SEC before P1; faculty inputs for Track C.

### Authorisation ledger (authoritative, as of 2026-11-20)
| Scope | Status |
|---|---|
| Architecture v0.2.1 direction | **APPROVED** (D-21), subject to gates and unresolved decisions |
| Track P, P0 | **AUTHORISED** (exact scope and exclusions in D-21 clause 2) |
| Track P, P1–P7 | **NOT AUTHORISED** |
| Track C, C0–C3 | **NOT AUTHORISED for implementation** |
| Opus handover | **READY FOR P0 ONLY** |
| Real/sensitive data | **PROHIBITED** |
| Assessed algorithm material by Opus | **PROHIBITED** pending written faculty policy + recorded owner approval |

## Pending approvals and open decisions (owner / faculty / legal / security)
Still open after D-21: **G0** exact versions (#2) and D-20 path (end of P0); **G0-SEC** security-specialist engagement and review (before P1); authorisation of P1+ (each separately); faculty AI-assistance policy, CO definitions/mapping, dates, team size, scope approval (before any Track C work); KMS/HSM, hosting/region/residency, IdP, LLM providers, cloud OCR, retention, reminder channels, UI languages; whether any consented real documents may ever be used (currently prohibited).

## Risks (summary; full in OPUS_BUILD_HANDOVER §23)
R-A Demand unvalidated. R-B General-AI parity unknown. R-C Legal-practice/insurance-advice boundary unknown. R-D Mirror-sourced regulatory data. R-E CIA/product scope tension (a broad platform vs algorithm-centric CIA project; "generic chatbot" excluded by the guide). R-F Sensitive data before security review. R-G Academic-integrity ambiguity (D-20).

## v0.2 additions (2026-11-20; owner-requested revision before approval)
- **D-22 · TECHNICAL RECOMMENDATION — CIA/production separation.** Rationale: academic code must not become a production dependency; production reliability uses boring components. Evidence: CIA guide section 2 (original implementations), product safety principles. Alternatives: use assessed code in production (rejected); no CIA integration with platform concept (rejected). Trade-off: two implementations behind SPIs. Confidence high. Reversible via the promotion process. Depends on faculty scope approval for the slice.
- **D-23 · TECHNICAL RECOMMENDATION — worker boundary.** Resolves a v0.1 contradiction: the worker has no storage URLs or internet; mTLS to the broker only; the broker streams bytes; all untrusted parsing is in the worker (PDFBox no longer in the core). Residual risks in ARCHITECTURE_OVERVIEW section 4. Needs security review. Confidence medium-high.
- **D-24 · TECHNICAL RECOMMENDATION — encryption scope and hierarchy** (SECURITY section 3): originals, derived text, assertions, case evidence; Root KEK to UMK to per-object DEK plus HKDF field keys; crypto-shredding plus restore-time deletion-ledger replay. **KMS/HSM product, hosting and region are NOT decided.** Not claimed to solve production security.
- **D-25 · ADOPTED (owner direction, 2026-11-20) — search architecture.** Decision: an **ephemeral, per-user retrieval index built lazily from decrypted canonical (L1) text**; **agreement-scoped first**; memory-only with strict tenant partitioning, byte bounds, short idle TTL, LRU eviction and rebuild/invalidation; **no persisted plaintext index**; broad cross-vault search **deferred** until a benchmark and validated need justify it. Rationale: consequence of D-24 (encrypted text cannot use Postgres FTS); avoids plaintext at rest and any cross-user query path. Evidence: security design reasoning; no benchmark yet. Alternatives: plaintext text in Postgres with TDE/RLS (rejected for confidentiality); persisted encrypted index / searchable encryption (deferred; each needs SEC review + ADR). Trade-offs: cold-start latency, memory per active user, index loss on restart, repeated decryption, no cross-agreement ranking. Confidence medium (unbenchmarked). Reversibility high. Revisit triggers: validated cross-vault need; benchmark showing agreement-scoped retrieval insufficient or vault-wide ephemeral build exceeding owner-set SLOs. Spec: SECURITY_AND_PRIVACY section 5.
- **D-26 · TECHNICAL RECOMMENDATION — canonicalisation and provenance specification** (SYSTEM_DESIGN sections 2 and 5): code-point offsets, L0/L1/L2 layers, reversible edit map, enumerated ligature expansion (not NFKC), ZWJ/ZWNJ preserved, grapheme-aligned anchors, uniqueness rule, invalidation and re-anchoring, test catalogue. Confidence medium-high; to be proven by the catalogue in P1.
- **D-26 amendment (v0.2.1):** L0 is the exact worker token stream and is never mutated (the v0.2 broker token-merge rule is withdrawn); grapheme segmentation runs over derived S0 with mappings to all token ids/boxes, using a **pinned segmenter with Unicode >= 15.1** and full UAX #29 coverage (incl. Indic conjuncts, emoji ZWJ, regional indicators, Hangul, Prepend, CR LF); L1 is derived per grapheme cluster; **production verification is exact matching on L1 with identical deterministic normalisation and grapheme-boundary enforcement; L2 is candidate retrieval only and can never establish DOCUMENT_FACT.** Assumptions to verify in P1: JDK 21 segmentation lacks GB9c; per-cluster NFC equals whole-stream NFC.
- **D-27 · TECHNICAL RECOMMENDATION — knowledge verification ladder V0-V4** (SYSTEM_DESIGN section 7): only V3+ (official-host read plus second review) may drive DETERMINISTIC rules; mirror = informational; **currently no rule qualifies**. Mirror-to-official upgrade requires hash/diff equivalence; no CAPTCHA/human-verification bypass.
- **D-28 · Roadmap re-cut:** Track P (P0-P7) and independent Track C (C0-C3); v0.1 phase numbers retired.
- **D-29 · Decision-rights table** added to the handover (section 24); technology decisions tagged NOW / OWNER / FACULTY / LEGAL / SEC / ADR (TECHNOLOGY_DECISIONS section A).

## Review findings v0.2 (independent consistency and safety pass, 2026-11-20)
**Fixed during the pass:** (1) stale references to `algo-engine`, v0.1 phase numbers and v0.1 section numbers across documents; (2) CIA matrix still described the assessed verifier as foundational to provenance — reworded; (3) plaintext document hashes as queryable metadata (confirmation-attack risk) replaced with per-user keyed blind indexes; (4) grapheme clusters straddling tokens — broker merges them; (5) leftover signed-URL wording in SECURITY (T1) and an unfinished sentence — replaced by API-streamed object access; (6) D-21 example scope used v0.1 phase numbers; (7) PDFBox-in-core contradiction with the worker boundary (reversed everywhere, roadmap P1 now includes a minimal worker).
**Unresolved (reported honestly):**
1. **[Superseded by v0.2.1 review below — D-25 adopted]** Search architecture — formerly owner decision pending (D-25); the in-memory per-user index has unproven latency/memory behaviour and engineering cost.
2. **Cryptographic design is unreviewed** — hierarchy, AAD binding, nonce management, rotation and restore-time ledger replay need specialist review; crypto-shredding with backups is a mechanism, not a proof.
3. **Residual exposure:** plaintext in worker and app memory during processing; operators with key-service access; due dates and counts as plaintext metadata; LLM providers receive plaintext excerpts (provider/residency undecided).
4. **Worker sandbox strength** is specified, not tested; zero-days remain possible.
5. **Canonicalisation heuristics** (hyphen joins, ambiguity handling, grapheme-alignment strictness) are untested on real Indian-language documents; Hindi quotation-matching failure rate unknown.
6. **No rule is V3 today** — reaching V3 needs official-host copies for two mirror-sourced instruments, a second reviewer and unread instruments (IRDAI Policyholder Regs 2024; NBFC rules); legal interpretation of the SBSR Act commencement is outstanding.
7. **CIA:** AI-assistance policy, CO definitions/mapping, dates, team size and faculty scope approval are all missing; the team's capacity to author A1-A4 in time is unknown; the honest benchmark outcome may show baselines winning (acceptable but must be reported).
8. **Scope/capacity:** the full roadmap is large for a small team; sequencing between Track P and Track C is not capacity-planned.
9. **Unvalidated product assumptions** remain (demand, WTP, trust to upload, abstention acceptance, five-kind UI comprehension).
10. **Owner-input decisions** (KMS, hosting/region, IdP, LLM providers, OCR cloud, retention, reminder channels, UI languages) are undecided by design.
**Consistency status:** after fixes, no known contradictions among ARCHITECTURE_OVERVIEW, SYSTEM_DESIGN, SECURITY_AND_PRIVACY, CIA_REQUIREMENTS_MATRIX, TECHNOLOGY_DECISIONS, IMPLEMENTATION_ROADMAP, OPUS_BUILD_HANDOVER and this log. This is a manual review; no automated cross-document checker exists.

## D-21 history
D-21 was drafted in this log on 2026-11-20 and recorded the same day after the owner's explicit approval of v0.2.1 with two corrections: clause 1 now says "v0.2.1 architectural direction" (the draft said v0.2), and stale version/status text across the documents was updated. The draft text is superseded by the recorded D-21 above; the owner's other instructions were applied without change.

## Review findings v0.2.1 (final cross-document consistency and safety review, 2026-11-20)
**Changes in this revision:** D-25 search adopted (ephemeral agreement-scoped index); L0 preserved with grapheme segmentation over derived S0 and full UAX #29 coverage; exact-L1 verification with L2 as candidate retrieval only; section-number cross-references corrected (test catalogue is SYSTEM_DESIGN 2.7, anchor lifecycle 2.6); roadmap adds P0 limits and gate G0-SEC; handover reconciled.
**Consistency check:** the seven requested documents plus the backlog, UX spec and foundation were reconciled for: search design; L0/S0/L1/L2 definitions; verification rule; G0-SEC; P0-only proposal; section references. No known contradictions remain after the manual scan; no automated cross-document checker exists.
**Corrected in this pass:** (1) the withdrawn v0.2 broker token-merge rule (it mutated L0) removed from SYSTEM_DESIGN and replaced; (2) NFC was applied per token (wrong across OCR token boundaries) — now per grapheme cluster of S0, with the equivalence assumption flagged; (3) potential spurious attachment of a combining-mark token to a synthetic separator — separator policy added (test G8); (4) JDK segmentation limitation for Indic conjuncts — pinned ICU4J-class segmenter required (test G2).
**Unresolved — preserved, not claimed solved:**
*Security:* encryption/key design, RLS and worker isolation are **specified, unreviewed and untested** (G0-SEC required before P1); production security is NOT claimed; residual exposure of plaintext in worker/app/index memory, operators with key-service access, plaintext metadata (due dates, counts), LLM-provider exposure; the ephemeral index's memory/latency are unmeasured and JVM memory erasure is best-effort only.
*Legal/regulatory:* DPDP duties and Rules timelines unverified; legal-practice and insurance-advice boundaries unresolved; SBSR Act per-section commencement and s.45/moratorium interplay need counsel; **no rule is V3** — mirror-sourced instruments (RB-IOS 2026, Health Master Circular) need official-host copies and second review; IRDAI Policyholder Regs 2024, NBFC rules unread; CIO FY25 not extracted.
*Academic:* faculty AI-assistance policy, CO definitions/unit mapping, dates, team size and scope approval missing; no assessed code by Opus; team capacity unknown; honest benchmarks may show baselines winning.
*Product validation:* demand, willingness to pay, PMF, trust to upload, acceptance of abstention, five-kind UI comprehension, general-AI parity, hands-on competitor testing — all unvalidated; building proceeds under the waiver (D-10), which is a sequencing choice, not evidence.
*Technical:* grapheme-segmenter choice and Unicode version (A-11); per-cluster NFC assumption (A-12); canonicalisation heuristics unproven on real Indian-language documents; Hindi quotation-matching failure rate unknown; Indic OCR quality; cost per document.
*Decisions still owner/legal/security/faculty:* KMS/HSM, hosting/region/residency, IdP, LLM providers, cloud OCR, retention, reminder channels, UI languages, CIA scope.

## G0 decisions (gate G0, end of P0)

### D-30 · 2026-11-20 · G0-1 (partial) — Spring Boot baseline: 4.2.0, retaining the 4.2.x line · **owner decision**
- **Decision:** Spring Boot **4.2.0** is the P0 baseline. The project stays on the **4.2.x** release line. **Before P1 begins, the latest stable 4.2.x patch must be evaluated** and adopted, or a documented reason given for not adopting it. This decision does **not** authorise any upgrade during P0.
- **Scope of this decision:** the Spring Boot line only. **All other pinned versions in ADR-0002 remain proposed and are awaiting owner confirmation** (see `docs/g0/TOOLCHAIN_INVENTORY.md`). G0-1 is therefore only partly resolved.
- **Rationale (as stated by owner; none added):** owner approval of the recommendation in `docs/g0/G0_DECISION_BRIEFS.md` (G0-1).
- **Evidence:** the build pins `spring-boot = "4.2.0"` (`gradle/libs.versions.toml`); the locked runtime resolves `org.springframework.boot:spring-boot:4.2.0` and `org.springframework:spring-core:7.1.0` (`platform/app/gradle.lockfile`); P0 verification is green on this baseline (`docs/evidence/p0/VERIFICATION.md`). Release status checked 2026-11-20: tag `v4.2.0` published 2026-11-19; spring.io OSS support for 4.2.x until 2027-12-31.
- **Alternatives:** 4.1.3 (more mature line; OSS support ends 2027-07-31). Not chosen by the owner.
- **Trade-offs:** a `.0` release with no patch history yet, mitigated by the pre-P1 patch evaluation; a longer support window.
- **Confidence:** n/a (owner's call). **Reversibility:** high (catalogue + locks + verification metadata). **Dependencies:** ADR-0002 (status remains *Proposed* for the other pins); G0-2, G0-3 and G0-SEC remain open.

### D-31 · 2026-11-20 · Faculty approvals confirmed by the owner; Track C implementation authorised as an isolated assessment track · **owner decision**
- **What the owner confirmed (owner's statement in the working session, 2026-11-20):** the professors have explicitly approved (1) treatment as an **individual portfolio project**; (2) **AI assistance for the assessed Java algorithms**; (3) AI-assisted infrastructure and implementation; (4) the `core-api` SPI contracts; (5) the wider product direction and the CIA-3 scope.
- **Evidence held in this repository:** the owner's confirmation only. **No written faculty policy document, quotation or date of approval is held here.** D-20 asked for the policy "in writing"; this entry records the owner's decision to proceed on the basis of the confirmed approval. **The owner should attach or link the written confirmation (e-mail or notice) when available** (`docs/g0/G0-2_D20_FACULTY_POLICY.md`, item F1).
- **Decision:** Track C implementation may proceed, covering C1 (assessed algorithms, their tests and benchmarks) and C2 (the `cia-demo` application). The work is confined to the isolated `cia/` modules (`cia-algorithms`, `cia-bench`, `cia-demo`).
- **Boundaries kept:** the platform must never depend on `cia-*` (enforced by `verifyBoundaries` and ArchUnit); assessed implementations may depend only on `core-api`; any production use needs the seven-point promotion process and a separate architecture review (ARCHITECTURE_OVERVIEW section 2). **P1 remains NOT AUTHORISED**; G0-SEC remains mandatory before P1 security-critical work.
- **Still open (not covered by the confirmation):**
  - **F2:** the disclosure form and wording. AI assistance will be disclosed wherever faculty policy requires; the form is not yet specified.
  - **F4:** CO1–CO5 definitions and the unit-to-CO mapping.
  - **F5:** actual dates.
  - **F8:** the full syllabus.
  - **F9:** framework and report-format expectations.
- **Resolved by the confirmation:**
  - **F1:** AI assistance is permitted for the assessed algorithms (as stated by the owner).
  - **F3:** AI-authored infrastructure and SPIs are acceptable.
  - **F6:** individual project.
  - **F7:** scope approved.
- **Effect on earlier entries:** supersedes the D-20 prohibition, and D-21 clauses 4 and 8, **for Track C only**, as described above. D-20 and D-21 remain as historical records. The authorisation ledger now reads: Track C (C1–C2) **AUTHORISED (D-31)**; C3 (report and viva) material may be prepared alongside; P1–P7 **NOT AUTHORISED**.
- **Rationale (as stated by the owner):** the faculty approvals above. **Reversibility:** high (isolated modules). **Dependencies:** the written confirmation (F1 evidence); F2 before any submission.

### D-32 · 2026-11-23 · G0 decisions: toolchain pins retained, SeaweedFS kept for development only, development-image findings recorded · **owner decision**
- **G0-1, versions (completes D-30):** the owner keeps every remaining pin in ADR-0002 and `docs/g0/TOOLCHAIN_INVENTORY.md` **as it stands, for now**. That includes the floating Temurin `21` CI JDK (patch level resolved at CI run time) and `busybox:1.37.0-musl`. **No dependency is upgraded by this decision.** The revisit triggers in ADR-0002 still apply: any CVE affecting a pin, and before P1. D-30's evaluation of the latest 4.2.x patch before P1 is unchanged.
- **G0-3, development object store (ADR-0005):** SeaweedFS 4.54 is kept as the **development-only** S3-compatible stand-in for the archived MinIO. **This is not a production storage decision.** Production object storage stays an OWNER + LEGAL decision (TECHNOLOGY_DECISIONS #9, #12).
- **Development-image findings** (`docs/g0/TOOLCHAIN_INVENTORY.md` F-4 and F-5; `docs/evidence/p0/image-scan-trivy.md`): the HIGH findings reported by Trivy in the pinned PostgreSQL image (27, in the bundled `gosu` helper) and Keycloak image (6) are recorded as **known, unresolved findings in development-only images**. They are **not resolved and not assessed as harmless**. They must be reassessed before any of these images, or the services they stand in for, is used anywhere other than local development.
- **G0-2, the D-20 path:** resolved by the owner's later decision **D-31** (dated 2026-11-20). Its record is carried on the Track C branch (`cia/a1-a2-kmp-bloom`, PR #2) and reaches `main` when that PR merges. D-31 records the owner's **statement** that the professors approved AI assistance for the assessed algorithms and related items. **No written faculty evidence is held in the repository**, and the faculty items D-31 lists as open stay open. For G0 purposes this line supersedes the "D-20 path" item under "Pending approvals and open decisions" above; that section is kept unchanged as history.
- **Unchanged by this entry:**
  - P1–P7 remain **NOT AUTHORISED**.
  - **G0-SEC** remains mandatory before P1 implements encryption, RLS/tenant context or worker isolation.
  - No production storage, hosting or security acceptance is made.
- **Effect:**
  - ADR-0002 becomes *Accepted* (D-30 for Spring Boot; D-32 for the rest).
  - ADR-0005 becomes *Accepted for development only* (D-32).
- **Rationale (as stated by owner; none added):** owner direction on 2026-11-23 to keep the current pins and SeaweedFS for development, and to record the image findings as known development-only findings. **Reversibility:** high. **Dependencies:** D-31 for G0-2 (PR #2).

### D-31 clarification · 2026-11-23 · stated approval versus written evidence (append-only; the D-31 text above is unchanged)
- In D-31, the list headed "Resolved by the confirmation" (F1, F3, F6, F7) means resolved **as stated by the owner**. It does **not** mean that written faculty evidence exists.
- Each of those items has two parts:
  - **(a) The approval itself:** stated by the owner on 2026-11-20 (D-31).
  - **(b) Written faculty evidence of it:** **OPEN.** None is held in the repository.
- Still open: **F2** (disclosure form and wording), **F4** (CO definitions and unit-to-CO mapping), **F5** (dates), **F8** (syllabus), **F9** (framework and report format), and the written evidence for F1, F3, F6 and F7.
- Until written confirmation is attached or linked, every reference to faculty approval in this repository should be read as "stated by the owner".

### Authorisation ledger — revision 2026-11-23 (current; the 2026-11-20 ledger above is kept unchanged as history)
| Scope | Status |
|---|---|
| Architecture v0.2.1 direction | **APPROVED** (D-21), subject to gates and unresolved decisions |
| Track P, P0 | **AUTHORISED** (D-21 clause 2). G0 decisions recorded: D-30, D-32; G0-2 via D-31 |
| Track P, P1–P7 | **NOT AUTHORISED.** Each needs its own recorded authorisation. **G0-SEC** (security-specialist review) is required before P1 implements encryption, RLS/tenant context or worker isolation |
| Track C, C1–C2 | **AUTHORISED** (D-31), in the isolated `cia-*` modules only, on the basis of the owner's **stated** faculty approval. **No written faculty evidence held** |
| Track C, C3 (report, viva) | Material may be prepared (D-31). Submission depends on the disclosure form (F2, open) |
| Track C, C0 (faculty inputs) | **Partly open:** F2, F4, F5, F8, F9, and written evidence for F1, F3, F6, F7 |
| AI-assisted assessed algorithm material | **Permitted for Track C** (D-31, superseding D-21 clause 8 for Track C only), on the owner's stated approval; disclosure per faculty policy (F2, open) |
| Real/sensitive data | **PROHIBITED** |
| Production storage, hosting, security acceptance | **Not decided.** SeaweedFS is development-only (D-32) |

### D-33 · 2026-12-23 · Coursework finished; the project continues as an independent project · **owner decision**
- **What the owner stated:** the CIA-3 assessment is finished. THE FINE PRINT is to be presented as an independently developed product and engineering portfolio project, without removing academic or AI-assistance disclosures.
- **Decision:** rename the coursework modules and reorganise the repository ([ADR-0010](adr/0010-lab-naming-and-repository-layout.md)); move coursework material to [`academic/`](academic/README.md).
- **Unchanged:** platform phases P1–P7 remain **not authorised**; lab isolation rules remain; synthetic data only.
- **Not decided:** a software licence, and any publication beyond this repository.

### D-34 · 2026-12-25 · Build and release a working first version · **owner decision**
- **What the owner directed:** take the project from scaffolding to a functioning, tested public-beta-quality product: a person can upload their own PDF, read it, search it, see findings with their evidence, get a report and remove the document. First subject: Indian health-insurance policies.
- **Effect:** the parts of P1, P2 and P3 needed for that journey are **authorised**, as described in [ADR-0011](adr/0011-in-memory-workspace-and-separate-document-worker.md) and [ADR-0012](adr/0012-plain-web-application.md). This supersedes the "NOT AUTHORISED" lines for P1-P3 in the ledger above, for this scope only.
- **Changed from the approved design, for this release:** nothing is stored, so there is no database, encryption at rest or row-level security; the document worker is written in Java; the web application uses no framework.
- **Still not authorised:** public deployment, spending, sending documents to a model provider without the reader's consent, and P4-P7 (reminders, cases, integrations, accounts).
- **Still required before the public uses it:** the security-specialist review (G0-SEC), a legal and privacy review for India, and accuracy measured on real policies. None has been done.

### D-35 · 2026-12-25 · Put the first version online · **owner decision**
- **What the owner directed:** publish release v0.1.0 and deploy the application on Google Cloud, from the owner's account, at an address as plain as possible.
- **Effect:** public at `https://thefineprint.web.app` (`fineprint` was taken). This supersedes "public deployment" under "Still not authorised" in D-34, for this address only.
- **Done without:** the security-specialist review (G0-SEC), the legal and privacy review for India, and accuracy measured on real policies. They are still outstanding. The site says that it is an early version and that no outside specialist has checked its security.
- **Cost:** the free-trial credit of the owner's Google Cloud account. Paying beyond it is not authorised.

### D-36 · 2026-12-25 · Licence the project under Apache 2.0 · **owner decision**
- **What the owner directed:** set up a licence on GitHub, and chose the Apache License 2.0.
- **Effect:** `LICENSE` and `NOTICE` at the root; the code and documentation may be used, changed and redistributed on its terms. This settles the software licence left undecided earlier in this log. The bundled fonts stay under the SIL Open Font License.
