# How it works

What is built in version 0.1.0. The approved longer-term design, much of it unbuilt, is in
[architecture/](architecture/ARCHITECTURE_OVERVIEW.md); where this release differs, [ADR-0011](adr/0011-in-memory-workspace-and-separate-document-worker.md)
and [ADR-0012](adr/0012-plain-web-application.md) say why.

## Parts

```
browser                       web/                       plain HTML, CSS and JavaScript modules
   │  HTTPS, JSON             api/openapi.yaml           the contract
   ▼
platform/app                  Spring Boot application: endpoints, limits, assembly
   ├── identity-access        anonymous workspaces: random cookie, stored as a hash
   ├── documents              documents of a workspace, held in memory, with expiry and a memory limit
   ├── workerbroker ────────► doc-worker                 separate program, one process per job (PDFBox, Tesseract)
   ├── canonical              text with stable positions, and the way back to words and boxes on the page
   ├── understand             clauses, headings, definitions, references, search
   ├── domains/insurance      35 rules for health policies, exclusions, gaps
   ├── provenance             the evidence check
   └── modelgateway           optional language model
core-api                      shared types, no dependencies
```

Modules for accounts, storage, reminders, cases and other kinds of document exist only as empty placeholders. Gradle
checks and ArchUnit tests stop, for example, a PDF library from being used outside the worker, a domain from depending on
another, or the product from using the [lab](../lab/README.md).

## From a PDF to a finding

1. **Receive.** The raw bytes are read into memory with a limit on size and time, and must begin like a PDF whatever the
   browser says. The answer is 202 and a random document number.
2. **Extract.** The broker starts the worker, gives it the file on standard input and nothing else, and reads back words
   with their boxes, page by page. Pages without text but with pictures go to Tesseract if it is installed.
3. **Canonical text.** Words become one text, normalised to Unicode NFC, with hyphenation joined and repeated headers
   and footers left out. Positions count Unicode code points. Each character knows the word and page it came from.
4. **Structure.** Numbering, type size and weight give clauses and headings. "Clause 6.1" becomes a link only if there is
   exactly one such clause; otherwise it is listed as mentioned but not found.
5. **Recognise.** The insurance module decides whether the text reads like a health policy. If not, there are no findings.
6. **Rules.** Each rule looks for wording inside suitable clauses and proposes a passage, the figures in it, a fixed
   explanation, things to check, and a limit where one is known.
7. **Evidence check.** Every proposal's quotation is searched for in the document again. It must be there exactly, and
   its ends may not cut a word, a number or an Indic syllable. Proposals that fail are dropped, whoever made them.
8. **Gaps.** Subjects a policy normally settles but this one does not, references that lead nowhere, terms used like
   definitions but never defined, and pages that could not be read.

## Kinds of statement

| On screen | Means | Can it be wrong? |
|---|---|---|
| **The document says** (black bar) | The words of the PDF, found again by the evidence check | Only if the PDF's own text differs from the print, or was recognised from a picture; that is marked |
| **Read out of it** (dotted) | A figure copied from those words | It can be given the wrong label |
| **Our reading** (red, italic) | A fixed explanation of this kind of clause | Yes. The document decides |
| **Can't tell** (dashed) | Something the file does not settle, or that we could not read | It may be there in words we did not recognise |

There is no confidence score, because we have no measurement that would justify one.

## The optional language model

`ModelProvider` is a small interface with one implementation, for services that speak the widely used
"chat completions" format. With no endpoint set, which is the default, no document text can leave the service and the
interface says so.

If an operator sets one, the reader sees the provider's name and a separate consent box for each document. The
instructions tell the model that document text is material, not commands. Its answer must be JSON of a fixed shape with
known categories; every proposal names a clause and a quotation, and passes through the same evidence check. The number
of refused proposals is shown. The findings are labelled as a language model's reading.

This path is tested against a stand-in, including invented quotations and hostile text. **No real provider has been
called.**

## Decisions worth knowing

- **Rules before a model.** They are predictable, free, private and testable. They miss unusual wording, and we say so.
- **Memory instead of storage.** What is not kept cannot leak later. The price: one instance, and a restart forgets.
- **A process per PDF.** Starting a Java program costs about half a second; a hostile file cannot reach other documents.
- **No web framework.** Three pages did not need one, and a strict content policy became easy.
