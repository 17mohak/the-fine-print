![The Fine Print](docs/images/banner.png)

**Understand what you agree to. Know what you're entitled to. Know what to do next.**

The Fine Print is an India-first project about the documents people accept without really being able to read them:
insurance policies, loan and credit terms, rental agreements, warranties, subscriptions. The aim is to show what a
document says, what depends on what, what cannot be known from it, and what you can do next.

> **Status: early stage.** You can run a tool that checks whether a quotation is really in a text, and click through a
> design prototype on a made-up policy. There is **no** document upload, OCR, AI analysis, live data or user account
> yet. Nothing here is legal or financial advice.

## The problem

The terms that matter are rarely in one place. A waiting period points to a definition; the definition points to a
date; a proportionate-deduction clause changes what a room-rent limit really costs. A fluent summary can hide exactly
that, and can quote words the document never used. So this project starts from a stricter rule: **every claim about a
document should be traceable to its exact words, and "we can't tell" should be a normal answer.**

## Who it is for

People in India dealing with an agreement that affects their money or rights, often in more than one language, and
without a lawyer on call. That is the intended audience. No user research has been done yet.

## Three pillars, and where they stand

![Understand, Protect, Act: current status](docs/images/pillars.png)

| | Intended | Today |
|---|---|---|
| **Understand** | Clauses in plain words, linked to what they depend on | Exact quotation checking works (lab). Plain-words reading is scripted in the prototype |
| **Protect** | Renewals, notice periods and dates you must not miss | Specified only; one interface in code |
| **Act** | Gather evidence, draft your own summary or complaint | Prototype screens only. It would never file anything for you |

**The journey being designed:** bring a document → see its clauses with their sources → ask what one means for you →
see what is unknown and which paper would settle it → prepare your own draft. Today only the second half can be seen,
and only as a prototype on one synthetic policy.

## What is in this repository

| Part | Where | State |
|---|---|---|
| **Evidence Integrity Lab**: Java server and browser UI | [`lab/`](lab/README.md) | **Working** |
| **Design prototype**: public page and "case file" workspace | [`prototype/`](prototype/README.md) | **Clickable mock**, scripted content |
| **Platform**: module boundaries, shared types, dev stack, CI | `platform/`, `core-api/`, `ops/` | **Scaffolding**; no product features |
| **Product and architecture documents** | [`docs/`](docs/README.md) | Specifications and decisions; mostly unbuilt |

## See it

### The lab, working

A quotation that exists only inside a longer word is refused, with the reason:

![The lab rejecting a quotation that cuts a word](docs/images/lab-part-of-word.png)

The same check works on Devanagari. `दावे` without its vowel sign looks almost right, but would split a syllable:

![The lab rejecting a Hindi quotation that splits a syllable](docs/images/lab-hindi-syllable.png)

### The prototype, illustrative

Synthetic policy, synthetic person. Every explanation below is fixed example text; nothing is analysed.

| | |
|---|---|
| ![Public page](docs/images/prototype-public.png) Public page: a policy marked up like a proof | ![Workspace](docs/images/prototype-workspace.png) Workspace: a clause, one reading of it, and what cannot be told |
| ![Investigate](docs/images/prototype-investigate.png) Each kind of statement is labelled and styled differently | ![Prepare](docs/images/prototype-prepare.png) Evidence in hand, evidence missing, and a draft marked not submitted |

## Run it

**Prototype** (Node.js, no packages):

```bash
git clone https://github.com/17mohak/the-fine-print.git
cd the-fine-print
node prototype/serve.mjs                 # http://localhost:5173
```

**Lab** (JDK 21; no database, Docker or API key):

```bash
./gradlew :lab:lab-demo:bootRun          # http://127.0.0.1:8090  ·  Windows: .\gradlew.bat
```

## Test it

```bash
./gradlew build                                  # 162 tests, including module-boundary rules
python ops/scripts/replay_samples.py --check     # 28 recorded examples; needs the lab running
```

Last run on 2026-12-23, Windows 11, JDK 21: 162 tests passed, 0 failed, 0 skipped; 28 of 28 examples matched. The
prototype has no automated tests. CI also runs dependency, secret and attribution scans and a Compose smoke test.

## Stack and shape

Java 21 · Spring Boot 4.2 · Gradle 9.9 (locked, checksum-verified) · JUnit, AssertJ, ArchUnit, JMH · plain HTML, CSS
and JavaScript · Docker Compose for the development stack · GitHub Actions.

```
prototype/      static design prototype (no backend)

lab-demo ──► lab-algorithms ──► core-api ◄── platform/*
lab-bench ──┘                    (shared types)   (skeleton modules)

build-logic/ and architecture-tests/ forbid platform ──► lab
```

The planned platform is a modular monolith with a separate document worker. It is described in
[the architecture overview](docs/architecture/ARCHITECTURE_OVERVIEW.md) and has not been built.

## Roadmap

1. **Now:** lab, prototype, scaffolding.
2. **Next:** an evidence core that stores a document and anchors every statement to it. It needs a security review
   first.
3. **Then:** text extraction (including OCR) and clause structure, with Indian-language review.
4. **Later:** Protect (dates and reminders you confirm) and Act (your evidence and your draft).
5. **Before any real user:** hardening, and the consumer research that has not been done.

Details and authorisation status: [roadmap](docs/product/IMPLEMENTATION_ROADMAP.md).

## Creator

Created, owned and maintained by **Mohak Mandwani**.

## Contributing

Ideas, criticism of the prototype, Hindi review, and hard quotation-matching cases are welcome.
See [CONTRIBUTING.md](CONTRIBUTING.md). Please never include a real person's documents.

## Licence

**No licence has been chosen yet**, so the code and content are not licensed for reuse (all rights reserved). You are
welcome to read it and run it locally to evaluate it. The bundled prototype fonts are under the SIL Open Font License;
see [`prototype/fonts/licenses`](prototype/fonts/licenses/).
