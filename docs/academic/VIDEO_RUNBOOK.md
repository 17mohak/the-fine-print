# Video runbook: Evidence Integrity Lab demonstration (about 8 minutes)

> Written for the coursework recording. The counts and on-screen labels below are from that time; current counts are in
> the [root README](../../README.md).

The recording script for the CIA-3 demonstration video. It is based on [DEMO_SCRIPT.md](DEMO_SCRIPT.md) and on the
application as it runs on branch `demo/video-ready`. The project materials ask for a demo of about 8 minutes
([CIA_REQUIREMENTS_MATRIX.md](CIA_REQUIREMENTS_MATRIX.md)). Every value under *Expected* was produced by the
running application during preparation. **All inputs are synthetic.**

## Verification record (2026-11-28)

| Check | Result |
|---|---|
| Base | `origin/main` at `fb1c16e`, branch `demo/video-ready` |
| `.\gradlew.bat clean build --no-build-cache --rerun-tasks` | BUILD SUCCESSFUL; 158 tests, 0 failed, 0 skipped (122 in `cia-*`); `verifyBoundaries` ran in 23 projects |
| Platform runtime classpath (`:platform:app`) | no `cia` artefact |
| `ops/scripts/check-commit-attribution.sh` | passed (43 commits on `origin/main`) |
| `python ops/scripts/replay_samples.py --base-url http://127.0.0.1:8095 --check` | 27 samples, 0 problems (17 successes, 10 error cases) |
| Server bind | `127.0.0.1:8095` only |
| Browser | 5 evidence scenarios, 3 panels, keyboard path, 375 px width, no JavaScript errors |

## 1. Start and check the app (before recording)

From the repository folder, in PowerShell:

```powershell
powershell -ExecutionPolicy Bypass -File ops\scripts\start-demo.ps1
```

It checks for JDK 21, picks port 8095 (or the next free one), builds the jar if needed, starts the server on
127.0.0.1 only, waits until it answers and opens **http://127.0.0.1:8095/** in the default browser. Keep that window
open: **Ctrl+C in it stops the server.** If the demo is already running, the launcher opens it again and does not
start a second copy.

In a second PowerShell window:

```powershell
powershell -ExecutionPolicy Bypass -File ops\scripts\verify-demo.ps1 -Port 8095
```

Expect `ALL CHECKS PASSED`. The equivalent manual commands are
`$env:SERVER_PORT = "8095"; .\gradlew.bat :lab:lab-demo:bootRun` and
`python ops/scripts/replay_samples.py --base-url http://127.0.0.1:8095 --check`.

Nothing needs a network connection once Gradle has downloaded its dependencies. No Docker, database, API key or
LLM is involved.

## 2. Recording setup checklist

**Recorder.** OBS is not installed on this machine. Use the **Snipping Tool** recorder (already installed):
press `Win+Shift+R` (or open Snipping Tool → video camera icon), drag a rectangle around the browser window, turn
the **microphone on** in its toolbar, then press **Start**. Stop with the red stop button; the video is saved to
`Videos\Screen Recordings`. Fallback: **Xbox Game Bar** (`Win+G`, then `Win+Alt+R` to start/stop; turn the mic on
in the Capture widget). It records only the focused window, so keep the browser focused. **Clipchamp** (installed)
can trim the start and the end.

**Screen and browser**
- [ ] The display is 2880 px wide at 175 % scaling. Leave the scaling as it is. Maximise the browser and set its
      zoom to **100 %** (`Ctrl+0`). If text looks small on the video, use **110 %**. Do not change zoom during the take.
- [ ] Use a fresh browser window with **one tab** (the demo). Hide the bookmarks bar (`Ctrl+Shift+B`). Close any
      tabs showing personal accounts, email or chat.
- [ ] Optional for the technical section: open a second tab with
      `lab\lab-bench\results\charts\kmp-adversarial-m512.svg` (drag the file into the browser).
- [ ] Reload the page (`F5`) right before you start, so that no earlier result is on screen.

**Machine**
- [ ] Turn on **Do not disturb** (Settings → System → Notifications, or the bell in the taskbar).
- [ ] Close WhatsApp, Teams, Discord, email and cloud-sync pop-ups. Plug in the charger.
- [ ] Put the launcher window behind the browser (not minimised to the point you cannot find it). It contains no
      secrets, but it does not need to appear in the video.

**Audio and test take**
- [ ] Use a headset or earphone microphone if you have one. In a quiet room, the laptop microphone also works.
- [ ] Record a **20-second test**: say one sentence, click one example, stop. Play it back and check that the voice
      is audible, the text is readable, and the cursor is visible.
- [ ] Have this runbook open on a phone or a second screen, not in the recorded window.

**If the app stops responding**
1. Look at the launcher window. If it says the server stopped, run the launcher again. The URL may change to the
   next free port, so use the URL it prints.
2. If the page shows an error but the server is running, reload the page (`F5`) and load the example again.
3. Run `verify-demo.ps1` to confirm everything answers. Restart the take from the last scene, and trim the bad part
   later in Clipchamp.

**Clean ending.** Finish on the Evidence check result at the top of the page, stop talking, wait two seconds, then
stop the recording. Stop the server with Ctrl+C only after the recording has been saved.

## 3. Script

Timings are cumulative targets. *Say* is a guide; speak naturally. Load each example with its button, then press
**Check the evidence** (or the panel's own submit button).

### 0:00–0:40 · Opening: the problem

| | |
|---|---|
| **Screen** | Top of the page: *Does the document really say that?* Nothing loaded yet. |
| **Say** | "When a consumer document such as an insurance policy is analysed, especially by a language model, the analysis often quotes it: 'your policy says…'. The question is whether that quotation really appears in the source. THE FINE PRINT is a document-understanding project. This is its academic slice, the Evidence Integrity Lab. It checks a claimed quotation against its source on a Java server, using three algorithms I implemented myself: Knuth–Morris–Pratt, a Bloom filter and a disjoint-set forest. Everything shown is synthetic." |
| **Concept** | Problem formulation; the result must be backed by text that is actually in the document. |
| **Transition** | Move the cursor down to the Evidence check. |

### 0:40–1:50 · Demonstration 1a: KMP verifies a quotation

| | |
|---|---|
| **Action** | Click **Verified quotation**, then **Check the evidence**. Scroll slowly through stage 1, then to stage 3. |
| **Expected** | Stage 1: "Verified: the quotation occurs exactly once", code points **[153, 223)** in clause **4.2**, clause 4.2 outlined in the source. Facts: match class **EXACT_UNIQUE**, n = 527, m = 70, 1 found, 1 accepted. Stage 3 has three parts: **Verified** (occurs exactly once), **Screened** (identical to reference entry INS-CLAIM-NOTICE-025), **Not established** (meaning, applicability, validity, authenticity, currency). |
| **Say** | "Stage one runs Knuth–Morris–Pratt through the QuoteVerifier contract. It finds exactly one occurrence. The offsets are in Unicode code points, not bytes or UTF-16 units, so they stay correct for Hindi too. The clause that holds the quotation is outlined. Stage three states the evidence in three parts. Verified means the exact text is there. Not established is just as important: identical wording is not identical meaning, and nothing here says the clause applies to anyone, is valid, or comes from a genuine, current document." |
| **Concept** | Exact matching; code-point offsets; honest evidence statement. |
| **Transition** | Scroll back up to the example buttons. |

### 1:50–2:15 · Demonstration 1b: an ambiguous quotation

| | |
|---|---|
| **Action** | Click **Appears twice**, then **Check the evidence**. |
| **Expected** | "Occurs more than once: not uniquely verified". Match class **AMBIGUOUS**; occurrences [115, 122) in 4.1 and [275, 282) in 4.3. |
| **Say** | "The quotation 'renewal' occurs in clauses 4.1 and 4.3. KMP finds both, but we cannot tell which one the claim refers to, so it is not reported as a uniquely verified quotation." |
| **Concept** | Finding every occurrence, and not overclaiming. |
| **Transition** | Scroll down to *How it works*, panel **A1 · Knuth–Morris–Pratt**. |

### 2:15–3:15 · Demonstration 1c: the KMP panel

| | |
|---|---|
| **Action 1** | Click **Load synthetic example**, then **Find every occurrence**. Open **How KMP ran: the prefix function**. |
| **Expected** | "Found 1 exact occurrence" at [62, 104); comparisons **430**, bound 2n **856**. The prefix-function table scrolls sideways inside its box. |
| **Say** | "This panel runs the matcher on its own. The source contains the phrase twice, but the second time it is 'If the Policyholder' with a lower-case 'the'. Exact matching does no case folding, so only one occurrence counts. The prefix function π[i] is the length of the longest proper prefix of the quote that is also a suffix of its first i+1 symbols. On a mismatch, KMP falls back to π instead of re-reading the text." |
| **Action 2** | Replace the source with `aaaaa` and the quote with `aa`. Run it. |
| **Expected** | **4** occurrences: [0, 2) [1, 3) [2, 4) [3, 5); comparisons 5. |
| **Say** | "Overlapping matches are all reported: after a match, KMP continues from π instead of jumping past it." |
| **Action 3** | Replace the source with 40 `a`s (`aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa`) and the quote with `aab`. Run it. Open the prefix-function table. |
| **Expected** | Not found; comparisons **78**, bound 2n **80**; π = 0, 1, 0. |
| **Say** | "This is the adversarial case, where every attempt almost matches. A naive search can cost n times m comparisons. KMP stays under 2n, so it is O(n + m) whatever the input." |
| **Concept** | Prefix function; overlapping matches; linear worst case for ordinary versus adversarial input. |
| **Transition** | Press `Home` to return to the top. |

### 3:15–4:00 · Demonstration 2a: a Bloom false positive in the workflow

| | |
|---|---|
| **Action** | Click **Looks standard, but is not**, then **Check the evidence**. Scroll to stage 2. |
| **Expected** | Stage 1 verifies the quote in clause **4.1**. Stage 2: "6 clauses screened. 3 definitely absent, so no exact lookup was needed; 3 exact comparisons: 2 identical, 1 false positive rejected." Row 4.1: Bloom **Possibly present**, exact **False positive: no match**. Library facts: 477 reference clauses, m = 4,573 bits, k = 7, 576 bytes, expected FPR about 1.0 %. Stage 3 *Screened*: "No identical reference wording". |
| **Say** | "Stage two screens every clause against a library of 477 synthetic reference wordings. The Bloom filter can only say 'definitely absent' or 'possibly present'. Three clauses are definitely absent, so no exact lookup is needed. Clause 4.1 says 17 days; the library has 15 and 21 days. The filter says 'possibly present', and the exact comparison rejects it. That is a false positive, and it is why a Bloom hit is never reported as a match. Clauses 4.2 and 4.3 are confirmed as identical by exact comparison." |
| **Concept** | One-sided error; mandatory exact confirmation. |
| **Transition** | Scroll down to panel **A2 · Bloom filter**. |

### 4:00–4:50 · Demonstration 2b: the Bloom panel

| | |
|---|---|
| **Action** | Click **Load synthetic example** (it sets the target to 30 %), then **Screen and confirm**. Click the probe row *Deposit refunded within 60 days of vacating.* |
| **Expected** | Submitted **10**, distinct members **9**, m = **23** bits, k = **2**, fill ratio 47.8 %, expected FPR (distinct) 29.5 %, possible hits **5 (2 false)**. The note says one submission repeated an earlier member. False positives: *Deposit refunded within 60 days…* and *Prepayment charge of 3 per cent.* Clicking a row outlines its 2 bit positions in the bit array. |
| **Say** | "Here the filter is deliberately tiny, a 30 % target, so false positives are visible. m and k come from the standard sizing formulas. Each operation hashes the member once and probes k positions by double hashing. This probe was never inserted, but both of its bits are set by other members, so the filter says 'possibly present'. Exact confirmation says false positive. One member was submitted twice. The panel counts submissions and distinct members separately, and the expected rate uses the distinct count." |
| **Concept** | Bit array; k probes; target versus expected FPR; attempts versus distinct fingerprints. |
| **Transition** | Scroll down to panel **A3 · Disjoint-set forest**. |

### 4:50–5:45 · Demonstration 3: document families (DSU)

| | |
|---|---|
| **Action 1** | Click **Load synthetic example**, then **Group the documents**. |
| **Expected** | 8 documents, 10 identifiers, 4 union calls, 4 merges, **4 families**. Family 1: *policy-2026, endorsement-1, renewal-notice, claim-letter*, linked by `POL-8841` (policy-2026, endorsement-1, renewal-notice) and `RENEWAL-2027-17` (renewal-notice, claim-letter). Family 2: loan-sanction, emi-schedule (`LN-5520`). rent-agreement and gym-invoice are on their own. |
| **Say** | "Documents that share an identifier exactly, such as a policy or loan number, are unioned in a disjoint-set forest. Look at claim-letter: it shares nothing with policy-2026, but it is in the same family through renewal-notice. That is the transitive grouping. Each link shows the identifier behind it." |
| **Action 2** | Click **Load broad-identifier example**, then **Group the documents**. |
| **Expected** | Warning: "Broad identifier: INSURER-ACME. Shared by four or more documents…". Family 1: a, b, c, d, e (`INSURER-ACME` marked broad; `POL-1` links d and e). |
| **Say** | "An identifier shared by four or more documents, here an insurer name, is flagged as broad, because it may merge unrelated documents. That is why the grouping is a suggestion for review, not proof that the documents belong to one agreement." |
| **Concept** | Union–find; transitivity; explainable links; limits of identifier linking. |
| **Transition** | Press `Home`. |

### 5:45–6:40 · Demonstration 4: India-first text handling

| | |
|---|---|
| **Action 1** | Click **हिन्दी: verified**, then **Check the evidence**. |
| **Expected** | Verified, code points **[56, 86)** in clause **5.1**; screened as identical to **HI-INS-CLAIM-NOTICE-005**. |
| **Say** | "The same check works on Devanagari. The quotation is verified at code-point offsets 56 to 86, and the clause matches a Hindi reference wording." |
| **Action 2** | Click **हिन्दी: part of a syllable**, then **Check the evidence**. |
| **Expected** | "Not verified: character boundaries not established". Match class **MISALIGNED**; occurrence [56, 59) rejected, drawn dashed; reason: *it would separate U+0947 DEVANAGARI VOWEL SIGN E from the character it combines with*. The *Verified* part of the statement reads "Not verified". |
| **Say** | "The quote 'दाव' does occur at the code-point level, inside 'दावे'. Accepting it would cut the consonant from its vowel sign, so the match is rejected and the reason names the code point. This is a conservative boundary check, not full Unicode UAX #29 grapheme segmentation. When it cannot be sure a match starts and ends on a whole character, it refuses rather than claiming a match." |
| **Concept** | Code points versus user-perceived characters; refusing instead of guessing. |
| **Transition** | Optionally switch to the benchmark chart tab; otherwise stay on the page. |

### 6:40–7:30 · Technical explanation

| | |
|---|---|
| **Screen** | The panel tags (*A1 · O(n + m)*, *A2 · CO5*, *A3 · near-constant amortised time*), or `kmp-adversarial-m512.svg`. |
| **Say** | "KMP is O(n + m): O(m) to build the prefix function and at most 2n comparisons to search. The benchmarks are honest about the trade-off. On ordinary text the JDK's String.indexOf is about 9 to 20 times faster at up to 100,000 characters, because it is a vectorised intrinsic. On adversarial input with n of one million and m of 512, KMP takes about 3.4 milliseconds, about 55 times faster than naive search and about 100 times faster than indexOf. The Bloom filter costs O(k) probes per operation plus hashing and probe generation, with O(m) bits of storage. The measured false-positive rate is within about 1 % of theory. It uses 36 to 103 times less memory than a HashSet, but HashSet answers queries 23 to 40 times faster, so at this size it is a memory tool, not a speed tool. The disjoint-set forest uses union by size and path halving, O(α(n)) amortised per operation. Against breadth-first search it was about 2 to 3 times faster for one batch and 9 to 14 times faster when queries are interleaved with new links." |
| **Concept** | Complexity, measured evidence, and where the custom implementation loses. |
| **Source** | [BENCHMARKS.md](../lab/BENCHMARKS.md), raw data in `lab/lab-bench/results/`. |

### 7:30–8:00 · Closing

| | |
|---|---|
| **Screen** | Back to the top of the page (`Home`). |
| **Say** | "To summarise: KMP verified exact quotations with code-point offsets and refused ambiguous and misaligned ones. The Bloom filter screened clause wordings, and every possible hit was settled by exact comparison. The disjoint-set forest grouped documents by shared identifiers, with the reason for each link. What these algorithms cannot establish is meaning, applicability, validity or authenticity. The assessed modules are isolated from the production platform: a build check and architecture tests stop the platform from depending on them. The reference library and every example are synthetic. Thank you." |
| **End** | Pause two seconds, then stop the recording. |

## 4. If an examiner asks for a change (optional, from DEMO_SCRIPT.md)
- Edit one character of clause 4.2 and re-run: stage 2 then shows "definitely absent" or a rejected false positive.
- Quote across two lines: the occurrence is attributed to both clauses.
- Text in another script (for example Thai): mid-word boundaries are "cannot establish", so the quote is not verified.
