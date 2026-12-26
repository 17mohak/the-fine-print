[![The Fine Print](docs/images/banner.png)](https://thefineprint.web.app)

> **6.2 Proportionate deduction.** Where the Insured Person occupies a room whose Room Rent is higher than the limit in
> Clause 6.1, all Associated Medical Expenses will be reduced in the same proportion as the eligible Room Rent bears to
> the actual Room Rent.

**Read that again.** It doesn't say you pay extra for a nicer room. It says that if your room costs twice the limit,
*other parts of your hospital bill are cut in half too*. And "Associated Medical Expenses", the words that decide which
parts, are never defined anywhere in the document.[^sample]

Nobody finds that at the hospital desk. The Fine Print finds it at your kitchen table.

### [Read a policy →](https://thefineprint.web.app)

Start with the sample. No account, and nothing is kept.[^memory]

---

![A finding, the words it comes from, and those words marked in the policy](docs/images/app/finding.png)

## One rule

**Every statement leads to the policy's own words. Our reading is kept visibly apart from them. "We can't tell" is a
normal answer.**

The black bar is the document speaking. The red one is us. They never share a sentence.

It would have been easier to ask a language model for a summary. Fluent summaries can quote words that aren't there, and
you'd have no way to know. So the findings come from 35 written rules,[^rules] and before one reaches you, its quotation
is looked up in the document again, character for character. If it isn't there, the finding is thrown away.[^proof]

## Try to catch it out

There is a box for checking whether a sentence is really in your policy. On the sample:

<details>
<summary>"subject to a co-payment of <b>10%</b> of the admissible claim amount"</summary>

> **No.** Those words are not in the document.

</details>

<details>
<summary>"subject to a co-payment of <b>20%</b> of the admissible claim amount"</summary>

> **Yes**, word for word. Clause 6.3.

</details>

Useful when somebody on the phone tells you what your policy says.

## What you get

| | |
|---|---|
| ![Introduction](docs/images/app/introduction.png) **The marked policy.** Waiting periods, limits, exclusions, deadlines and vague wording, each explained in plain words. | ![Pages](docs/images/app/pages.png) **The page itself.** The same passage where it was printed, so you can point at it. |
| ![Open questions](docs/images/app/open-questions.png) **What it can't tell you.** Papers mentioned but missing, terms used but never defined. This is the list of things to ask for. | ![Report](docs/images/app/report.png) **Something to take with you.** A report to print, save or send. |

There is also search, and every amount, period and date in one list. Press **Remove** and the document is erased at
once; walk away and it goes by itself after 30 minutes.

## The fine print of The Fine Print

It would be strange to leave this out.

- **It has never been tested on a real insurer's policy.** Only on specimens written for this project. How often it is
  right on yours is not known.[^limits]
- **A missing finding proves nothing.** A rule can miss a clause that is worded in an unusual way.
- **No outside specialist has checked its security.** Until one has, prefer the sample, or a copy with your details
  removed.
- **It explains Indian health insurance policies in English.** Other PDFs, Hindi ones included, get the text, search and
  quotation checks, without explanations.[^docs]
- **It is a reading aid.** Not legal, financial or medical advice.

---

<details>
<summary><b>How it works</b></summary>

<br>

```
browser ──► application (Java, Spring Boot) ──► document worker, one process per PDF
            │  memory only, per visitor          (PDFBox, Tesseract; nothing else opens a PDF)
            ▼
   text with stable positions ─► clauses, definitions, references ─► 35 written rules ─► evidence check ─► you
```

- A **PDF is treated as hostile.** Each one is opened by its own isolated process, and nothing else touches it.
- **Quotations are checked without cutting a word**, or an Indic syllable.
- A **language model is optional and off.** If an operator connects one, the reader is asked for each document, and its
  suggestions go through the same evidence check. It has been tested against a stand-in, not a real provider.

[How it works](docs/HOW_IT_WORKS.md) · [privacy and security](docs/PRIVACY_AND_SECURITY.md) ·
[decisions](docs/adr/README.md)

</details>

<details>
<summary><b>Run it</b></summary>

<br>

With **JDK 21**, nothing else:

```bash
git clone https://github.com/17mohak/the-fine-print.git
cd the-fine-print
./gradlew :platform:app:bootRun        # Windows: .\gradlew.bat :platform:app:bootRun
```

Open <http://127.0.0.1:8080> and press **Try a sample policy**. There is a [five-minute tour](docs/WALKTHROUGH.md).

With **Docker**, including text recognition for scans and https:

```bash
docker compose -f ops/deploy/compose.yaml up -d --build --wait      # https://localhost
```

Settings are in [CONFIGURATION](docs/CONFIGURATION.md). Read [DEPLOYMENT](docs/DEPLOYMENT.md) before letting other people
use it.

</details>

<details>
<summary><b>What is in this repository</b></summary>

<br>

| | |
|---|---|
| [`platform/`](platform/), [`doc-worker/`](doc-worker/), [`web/`](web/README.md) | The product |
| [`lab/`](lab/README.md) | The Evidence Integrity Lab: the project's own string-matching and set algorithms, measured. The product does not use it |
| [`prototype/`](prototype/README.md) | The design explorations that came before the product |
| [`docs/`](docs/README.md) | Documentation, decisions and the longer-term design |

311 automated tests cover the services and module boundaries. Browser tests cover the whole journey at desktop and phone
size, by keyboard too. CI builds the container, uses it like a visitor, and checks that it can't reach the
internet.[^tests]

</details>

<details>
<summary><b>What comes next</b></summary>

<br>

1. Measure the readings on real policies, with permission, and correct the rules.
2. Security review, then legal and privacy review.
3. Tests with people who have had to use a policy, and a Hindi reading reviewed by native readers.
4. Motor insurance, loans and rental agreements, each only once it is tested.

The longer plan is in the [roadmap](docs/product/IMPLEMENTATION_ROADMAP.md); changes are in the
[changelog](CHANGELOG.md).

</details>

---

Created, owned and maintained by **[Mohak Mandwani](https://mohak.codes)**. Hard cases and corrections are very welcome:
see [CONTRIBUTING](CONTRIBUTING.md). Please never attach a real person's document.

[Apache License 2.0](LICENSE). Copyright 2026 Mohak Mandwani; see [NOTICE](NOTICE). The bundled fonts are under the SIL
Open Font License ([web](web/fonts/licenses/), [prototype](prototype/fonts/licenses/)).

**You read to the end.** Most people don't. That is the whole idea.

[^sample]: The clause is from the sample policy, a document invented for this project:
    [its source](data/samples/documents/src/health-policy.html).
[^memory]: Documents live in memory and are never written to a disk or a database by the service:
    [privacy and security](docs/PRIVACY_AND_SECURITY.md).
[^rules]: What the 35 rules look for is listed in [supported documents](docs/SUPPORTED_DOCUMENTS.md#what-the-findings-cover).
[^proof]: The evidence check is described in [how it works](docs/HOW_IT_WORKS.md).
[^limits]: The full list is in [known limits](docs/SUPPORTED_DOCUMENTS.md#known-limits).
[^docs]: Scans, Hindi, locked and damaged files: [what is read](docs/SUPPORTED_DOCUMENTS.md#what-is-read).
[^tests]: What is tested, and how: [testing](docs/TESTING.md).
