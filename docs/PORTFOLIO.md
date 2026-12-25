# The Fine Print: project story

Created and maintained by Mohak Mandwani.

## What it is

An early-stage, India-first project to help people understand agreements that affect them: what they say, what they
connect to, what cannot be known from them, and what to do next.

## Why this problem

The documents that govern money and rights (health cover, loans, rent, warranties) are written by one side and read,
if at all, under pressure by the other. The meaning of one clause often depends on two others and on a paper you may
not have. A confident summary that skips that is worse than none.

## The vision

Three pillars. **Understand** a document with every statement tied to its words. **Protect** yourself from missed
dates and renewals, with reminders you confirm. **Act** with your evidence in order and a draft you send yourself.

## What exists today

- **A working lab.** A Java server that checks a claimed quotation against a source, refuses matches that cut a word,
  number or Indic syllable, screens clauses with its own Bloom filter, and states what it did not establish.
  162 tests across the repository.
- **A design prototype.** A public page and a case-file workspace on one synthetic policy. Scripted content.
- **A platform skeleton.** Module boundaries enforced by the build, a development stack and CI. No features.

It has no users, no document upload, no OCR and no AI analysis.

![Lab: a quotation rejected because it cuts a word](images/lab-part-of-word.png)

## Technical challenges worth telling

**A match is not a quotation.** Exact string matching found `न` inside `नि`: the characters are there, the syllable
is not. The fix checks the boundaries of every match and answers "cannot establish" for scripts it does not cover.
A later review showed the same mistake in English: `covered` matched inside `uncovered`, `30 days` inside `130 days`.
Both now fail. It is still not full word segmentation: `covered` matches inside `non-covered`.

**A probe sequence that looked fine.** The Bloom filter forced its double-hashing step to be odd. Odd is not coprime:
with 15 bits and a step of 5, a key could reach only 3 positions. The step is now chosen coprime with the filter size,
and a test covers every size from 1 to 400.

**Being honest about speed.** The in-repository KMP loses to Java’s `indexOf` by 9–20× on ordinary text (up to 10⁵ characters). It wins on
adversarial text. The Bloom filter saves memory and costs time. These numbers are in the repository as measured.

## Decisions

- Nothing is shown as verified unless it is exactly there. Uncertainty is a visible state.
- The product never files anything for you and never presents a reading as a legal determination.
- Candidate dates are not treated as confirmed dates.
- A regulatory rule is not quoted until an official source has been checked. None has been yet.
- In-repository algorithms stay in the lab; the planned production code uses standard libraries.
- Consumer research was waived as a gate to start building. It has **not** been passed.

## What the work shows

- Narrow claims can be tested; broad ones mostly cannot. "This exact text occurs here" is checkable.
- Unicode is where "exact match" stops being simple.
- A passing test suite did not catch the English word-boundary defect. Probing with hostile inputs did.
- Specifications run far ahead of software here. Keeping the two visibly apart is part of the work.

## Next

Talk to people who have faced a confusing policy or contract; test the prototype's language with them; get a native
Hindi review; then, after a security review, build the smallest evidence core: one document in, every statement
anchored to it.

Run instructions are in the [README](../README.md).
