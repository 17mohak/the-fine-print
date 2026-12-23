# `lab/` — isolated algorithm lab (lab)

**Status:** lab (C1–C2) is **authorised** by DECISION_LOG **D-31** (2026-11-20, owner decision). It remains
**isolated** from the production platform.

| Module | Purpose | May depend on |
|---|---|---|
| `lab-algorithms` | In-house algorithm implementations: A1 KMP quote matching (Unit 4), A2 Bloom filter (Unit 6 / CO5), A3 disjoint-set forest for document families (Unit 2) | `core-api` and the JDK only |
| `lab-bench` | Reproducible JMH benchmarks and false-positive-rate/memory experiments | `lab-algorithms`, JMH |
| `lab-demo` | Runnable Spring Boot demonstration with a browser UI; `/algo/*` endpoints exist only here | `lab-algorithms`, Spring Boot |

## Boundaries (enforced, not just documented)
- The platform must never depend on anything here. Every platform project runs `verifyBoundaries`, which fails
  if a `lab` project or a `lab-*` / `com.thefineprint.lab` artefact appears on any of its classpaths. ArchUnit
  checks the same rule at class level.
- `lab-algorithms` contains no Spring, database or network code, and its in-house classes do not delegate to JDK
  search, set, bit-set or regex utilities. Both rules are tested in `lab-algorithms`.
- Production use of an in-house algorithm requires the seven-point promotion process and a separate architecture
  review (ARCHITECTURE_OVERVIEW section 2). The default is no promotion.

## Documentation
- Algorithms: [docs/lab/A1_KMP.md](../docs/lab/A1_KMP.md), [docs/lab/A2_BLOOM_FILTER.md](../docs/lab/A2_BLOOM_FILTER.md), [docs/lab/A3_DISJOINT_SET.md](../docs/lab/A3_DISJOINT_SET.md)
- Benchmarks: [docs/lab/BENCHMARKS.md](../docs/lab/BENCHMARKS.md)
- Viva preparation: [docs/academic/VIVA.md](../docs/academic/VIVA.md)

## Still missing (do not invent)
CO1–CO5 definitions and the unit-to-CO mapping, actual dates, the full syllabus, and the required AI-assistance
disclosure form (D-31, "Still open").
