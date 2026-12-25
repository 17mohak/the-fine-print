![The Fine Print](docs/images/banner.png)

**Read your health insurance policy with the important parts marked, each tied to the exact words and the page they are on.**

The Fine Print is a web application for people in India who have to live with a document they did not write. Add the PDF
of a health policy. It finds the waiting periods, limits, exclusions, deadlines and vague wording, explains each in
plain words, and says openly what the document does *not* settle.

> **Try it: [thefineprint.web.app](https://thefineprint.web.app).** This is an early version. No outside specialist has
> checked its security yet, so start with the sample policy. The readings have been tested on specimen policies written for this project, **not yet on insurers' real ones**.
> It is a reading aid. It is not legal, financial or medical advice.

![A finding, the words it comes from, and those words marked in the policy](docs/images/app/finding.png)

## The problem

The terms that decide what you are paid are rarely in one place. A room-rent limit looks harmless until another clause
says that a costlier room reduces the rest of the bill too, using a term the document never defines. A fluent summary
can hide exactly that, or quote words that are not there.

So the rule here is stricter: **every statement about a document leads to its exact words, our reading is kept visibly
apart from those words, and "we can't tell" is a normal answer.**

## What you can do with it

1. **Add a PDF** by choosing or dropping it. No account.
2. **Read it** as clean text with marks and margin notes, or as the printed pages with the passages highlighted.
3. **Open a finding** to see what the document says, our reading of it, what to check, and the clauses it depends on.
4. **See what is missing**: subjects not found, papers and clauses mentioned but absent, terms used but never defined.
5. **Search**, list every amount, period and date, and **check whether a quotation is really in the document**.
6. **Take a report** to print, save as PDF, or download as one file.
7. **Remove the document.** It is erased at once, or by itself after 30 minutes without use.

| | |
|---|---|
| ![Introduction](docs/images/app/introduction.png) The introduction | ![Pages](docs/images/app/pages.png) The same passage on the printed page |
| ![Open questions](docs/images/app/open-questions.png) What the file cannot tell you | ![Report](docs/images/app/report.png) The report |

## What it reads

| Document | What you get |
|---|---|
| Indian health insurance policy in English | Everything above |
| Any other PDF with text | Text, search, figures and quotation checks. No explanations |
| PDF in Hindi | The same, without explanations |
| Scanned pages | Read by text recognition in the container version, and marked as such. Usable for clean English scans; Hindi scans still lose important words |
| Locked or damaged PDF | Refused, with the reason |

Details and limits: [supported documents](docs/SUPPORTED_DOCUMENTS.md).

## Run it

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

## How it works

```
browser ──► application (Java, Spring Boot) ──► document worker, one process per PDF
            │  memory only, per visitor          (PDFBox, Tesseract; nothing else opens a PDF)
            ▼
   text with stable positions ─► clauses, definitions, references ─► 35 written rules ─► evidence check ─► you
```

- A finding is produced by a **written rule**, not by a model. Before it is shown, its quotation must be found in the
  document again, character for character and without cutting a word or an Indic syllable. If not, it is dropped.
- A **language model is optional and off**. If an operator connects one, the reader is asked for each document, and its
  suggestions go through the same evidence check. It has been tested against a stand-in, not a real provider.
- **Nothing is stored.** Documents live in memory and are never written to a disk or database by the service.

More: [how it works](docs/HOW_IT_WORKS.md) · [privacy and security](docs/PRIVACY_AND_SECURITY.md) ·
[decisions](docs/adr/README.md)

## Tested

311 automated tests for the services and module boundaries, and browser tests for the whole journey at desktop and
phone size, including keyboard use and automated accessibility rules. CI also builds the container, uses it like a
visitor (with scans), checks that it cannot reach the internet, and scans for known vulnerabilities and secrets.
See [testing](docs/TESTING.md).

**Not done yet:** accuracy on real policies, a specialist's security review, a legal and privacy review for India, and
tests with readers. The public site says so.

## What else is here

| | |
|---|---|
| [`platform/`](platform/), [`doc-worker/`](doc-worker/), [`web/`](web/README.md) | The product |
| [`lab/`](lab/README.md) | The Evidence Integrity Lab: the project's own string-matching and set algorithms, measured. The product does not use it |
| [`prototype/`](prototype/README.md) | The design explorations that came before the product |
| [`docs/`](docs/README.md) | Documentation, decisions and the longer-term design |

## Next

1. Measure the readings on real policies, with permission, and correct the rules.
2. Security review, then legal and privacy review.
3. Tests with people who have had to use a policy, and a Hindi reading reviewed by native readers.
4. Motor insurance, loans and rental agreements, each only once it is tested.

The longer plan, including reminders and help with preparing a complaint, is in the
[roadmap](docs/product/IMPLEMENTATION_ROADMAP.md). Changes are listed in the [changelog](CHANGELOG.md).

## Creator

Created, owned and maintained by **Mohak Mandwani**. Ideas, corrections and hard cases are welcome: see
[CONTRIBUTING.md](CONTRIBUTING.md). Please never attach a real person's document.

## Licence

**No licence has been chosen yet**, so the code and content are not licensed for reuse (all rights reserved). You are
welcome to read it and run it to evaluate it. The bundled fonts are under the SIL Open Font License
([web](web/fonts/licenses/), [prototype](prototype/fonts/licenses/)).
