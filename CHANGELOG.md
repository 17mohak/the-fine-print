# Changelog

Versions follow [Semantic Versioning](https://semver.org/). While the first number is 0, the interface and API may change
with any minor version. A version is marked with a tag `vX.Y.Z` on `main`; the number is set in `gradle.properties` and
`api/openapi.yaml`.

## Unreleased

- Licensed under the Apache License 2.0.
- Online at <https://thefineprint.web.app>.
- Settings and scripts for running behind Firebase Hosting on Cloud Run.
- The page says when the service has to start first, that this is an early version, and whose computers it runs on.

## 0.1.0 (25 December 2026)

First working release, for one's own computer or a small, informed group.

**What it does**

- Reads a PDF you add: text, clauses, contents, search, amounts, periods and dates, and the printed pages.
- For Indian health insurance policies in English: findings with the exact words, page, our reading, things to check and
  connected clauses, from 35 rules.
- Lists what the document does not settle.
- Checks whether a quotation is in the document.
- Makes a report to print or download.
- Erases documents on request, after 30 minutes without use, and after two hours at the latest.
- Reads scans with Tesseract in the container version.
- Can ask a language model, if an operator connects one and the reader agrees. Off by default.

**Known limits**

- Not measured on real policies. No independent security review, and no legal or privacy review.
- Hindi scans lose important words. No explanations for Hindi text or for other kinds of document.
- One instance only.

The full list is in [docs/SUPPORTED_DOCUMENTS.md](docs/SUPPORTED_DOCUMENTS.md).

## Before 0.1.0

Module structure and development stack (November 2026), the Evidence Integrity Lab and the design prototype (November and
December 2026).
