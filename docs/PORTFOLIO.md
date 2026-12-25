# The Fine Print: project story

Created and maintained by Mohak Mandwani.

![A finding with the words it comes from](images/app/finding.png)

## What it is

A web application that reads an Indian health insurance policy with you. It marks the parts that decide what you are
paid, explains each in plain words beside the document's own sentence, and lists what the document leaves open. You add
a PDF, read, take a report, and the document is erased.

## Why this problem

The documents that govern money and rights are written by one side and read, if at all, under pressure by the other. The
meaning of one clause often depends on two others and on a paper you may not have. A confident summary that skips that
is worse than none.

## The idea that shaped everything

**A statement about a document is worth only as much as the words behind it.** So every finding carries a quotation, and
every quotation is searched for in the document again before it is shown. If it is not there, character for character,
the finding is dropped, whether it came from a rule or from a language model. The document's words and our reading of
them never look alike on screen.

## Difficulties worth telling

**A match is not a quotation.** An early version "verified" `न` inside `नि`: the characters are there, the syllable is
not. The same mistake exists in English, `30 days` inside `130 days`. The check now refuses to cut a word, a number or an
Indic syllable.

**From a sentence back to the page.** Search needs clean text; people trust the printed page. Every character of the
clean text remembers the word and the place on the page it came from, through joined hyphens, removed page headers and
Unicode normalisation. That is what lets a finding light up on the picture of the page, even across two pages.

**Opening files from strangers.** PDF readers are a classic way into a server. Here each PDF is opened by a separate
program that lives for one job, with limited memory and time. In the container it cannot reach the internet. No other
part of the code may even contain a PDF library; the build refuses it.

**Not keeping things.** The approved design had a database, encryption keys and object storage. For a first release
without accounts, the safer answer was to store nothing. That removed most of the planned machinery.

**Saying "we can't tell".** The most useful finding in the sample is about something absent: the term that decides which
costs are cut is never defined. Gaps are results here, not errors.

**What testing on a scan showed.** Text recognition read a clean English scan well. On the Hindi one, "months" came out as
meaningless letters, which loses a waiting period. So recognised text is always marked, and Hindi scans are described as
unreliable.

## Facts

- Java 21, Spring Boot, plain JavaScript without a framework, PDFBox, Tesseract. A modular monolith with rules about its
  modules that the build enforces.
- 35 rules for health policies. 311 service tests; browser tests at two screen sizes with keyboard and accessibility
  checks; a container that CI uses like a visitor.
- An earlier part of the project, the [Evidence Integrity Lab](../lab/README.md), implements string matching, a Bloom
  filter and a disjoint-set structure from scratch, with measurements, including the ones where the standard library
  wins. The product uses the standard library.

## What it has not shown

It has no users. The rules have been tested on policies written for this project, so nobody knows yet how often they are
right on real ones. No security specialist, lawyer or insurer has reviewed it. The language-model connection has never
been used with a real provider.

## Next

Measure on real policies with permission, correct the rules, then reviews, then readers.
