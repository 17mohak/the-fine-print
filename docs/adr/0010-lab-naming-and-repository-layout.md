# ADR-0010: Name the algorithm modules `lab` and organise the repository around the product

- **Status:** Accepted (owner direction, 2026-12-23)
- **Related:** D-31, D-33, ADR-0009

## Context
The algorithm modules were built for a university course (CIA-3, Advanced Algorithms) and named `cia-*`. The
assessment has finished and the project continues independently. The coursework names no longer describe what the
modules are: an isolated place to try algorithms and show them working.

## Decision
Rename, without changing behaviour or the isolation rules:

| Before | After |
|---|---|
| `cia/cia-algorithms`, `cia/cia-bench`, `cia/cia-demo` | `lab/lab-algorithms`, `lab/lab-bench`, `lab/lab-demo` |
| packages `com.thefineprint.cia.*` | `com.thefineprint.lab.*` |
| `docs/cia/` | `docs/lab/` (engineering) and `docs/academic/` (coursework) |
| `docs/design/refined`, `docs/design/explorations` | `prototype/`, `prototype/explorations/` |
| governing documents at the repository root | `docs/product/`, `docs/architecture/`, `docs/process/`, `docs/research/`, `docs/archive/` |

The boundary plugin and the ArchUnit rules still forbid the platform from depending on any lab module.

## Consequences
- Records written before this change (decision log, earlier ADRs, roadmap, architecture documents, evidence) keep
  their original wording. Read `cia` there as `lab`.
- Coursework provenance and the AI-assistance disclosure stay in `docs/academic/`.
