# The Evidence Integrity Lab

The working part of The Fine Print today. It answers one narrow question:

> **Does the document really say that?**

Paste a source text and a claimed quotation. A Java server checks the quotation exactly, rejects matches that cut a
word, number or character in two, screens each clause against a synthetic reference library, and says what it could
**not** establish. It does not interpret anything, and it uses no AI model.

It is a lab: a place to implement algorithms from first principles and see how they behave. It is not the consumer platform, and the
platform is not allowed to depend on it.

## Run it

Needs JDK 21. The first build downloads dependencies.

```bash
./gradlew :lab:lab-demo:bootRun          # Windows: .\gradlew.bat :lab:lab-demo:bootRun
```

Open http://127.0.0.1:8090/ (loopback only). `SERVER_PORT` changes the port. On Windows,
`ops\scripts\start-demo.ps1` picks a free port and opens the browser.

Try **Verified quotation**, **Part of a word**, **Looks standard, but is not** and **हिन्दी: part of a syllable**.

## Modules

| Module | Contents | May depend on |
|---|---|---|
| `lab-algorithms` | Knuth–Morris–Pratt matching, Bloom filter, disjoint-set forest | `core-api` and the JDK only |
| `lab-bench` | JMH benchmarks and false-positive/memory experiments | `lab-algorithms`, JMH |
| `lab-demo` | Spring Boot server and browser UI ([API](lab-demo/README.md)) | `lab-algorithms`, Spring Boot |

Boundaries are enforced: `verifyBoundaries` and ArchUnit fail the build if the platform depends on a lab module, and
a test stops the algorithm classes from delegating to JDK search, set or bit-set utilities.

Notes on each algorithm: [KMP](../docs/lab/A1_KMP.md) · [Bloom filter](../docs/lab/A2_BLOOM_FILTER.md) ·
[disjoint set](../docs/lab/A3_DISJOINT_SET.md).

## Verify it

```bash
./gradlew :lab:lab-algorithms:test :lab:lab-bench:test :lab:lab-demo:test    # 126 tests
./gradlew :lab:lab-demo:bootRun                                              # then, in a second terminal:
python ops/scripts/replay_samples.py --check                                 # 28 recorded samples
```

The samples in [`data/samples`](../data/samples) cover typical, edge and error cases. All data is synthetic.

## Measured behaviour

Full method and tables: [BENCHMARKS.md](../docs/lab/BENCHMARKS.md), raw results in
[`lab-bench/results`](lab-bench/results). One laptop (AMD Ryzen 9 8945HS), so treat ratios as indicative.

- On ordinary text the JDK's `String.indexOf` is **9–20× faster** than this KMP (texts up to 10⁵).
- On adversarial text KMP keeps its linear bound and was roughly **55–100× faster** than the naive and `indexOf`
  baselines.
- The Bloom filter used **36–103× less memory** than a `HashSet<Long>` and was **23–40× slower** per query. It saves
  memory, not time.

```bash
./gradlew :lab:lab-bench:jmh -PjmhArgs="-f 1 -wi 2 -w 1s -i 3 -r 1s KmpBenchmark"
```

## Known limits

- "Verified" means the exact characters occur, with sensible boundaries. It says nothing about meaning, validity or
  authenticity.
- The boundary check is conservative and is not full Unicode word segmentation: `covered` still matches inside
  `non-covered`, because a hyphen ends a word here.
- Input is pasted plain text. No PDF, image or OCR.
- No automated browser test.

## History

The lab began as coursework ([record](../docs/academic/README.md)).
