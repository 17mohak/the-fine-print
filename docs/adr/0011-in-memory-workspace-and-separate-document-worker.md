# ADR-0011: Documents live in memory, and PDFs are opened only in a separate process

- **Status:** Accepted (owner direction, 2026-12-25)
- **Related:** D-34, D-23, D-25, [SECURITY_AND_PRIVACY](../architecture/SECURITY_AND_PRIVACY.md), [SYSTEM_DESIGN](../architecture/SYSTEM_DESIGN.md)

## Context
The first release lets a person upload their own PDF. Two things about that are dangerous: the file may be built to
attack the program that opens it, and its content is private. The approved architecture answers with a Python worker,
object storage, a database with row-level security, and envelope encryption. All of that is designed for documents that
are *kept* for a person with an account. The first release has no accounts and no reason to keep anything.

## Decision
1. **Nothing is stored.** The uploaded bytes and everything derived from them exist only in the memory of the running
   service. They are erased on request, after 30 minutes without use, after two hours at the latest, and when the
   service stops. There is no database, no object store and no temporary file. The upload is the raw request body, not a
   form, because the web server would write form parts to disk.
2. **An anonymous workspace owns each document.** The first upload sets a random 256-bit token in an HttpOnly,
   SameSite=Strict cookie; the service keeps only its SHA-256 hash. Every access names the workspace. A document of
   another workspace gives the same answer as one that does not exist.
3. **PDFs are parsed only in `doc-worker`,** a separate Java program using PDFBox, started once per job by
   `platform/workerbroker` and then gone. It gets the file on standard input and an empty environment, and is limited in
   memory, time, output and number. Its answer is checked for shape and plausibility before use. No module may have the
   worker, or any PDF or image parser, on its classpath; Gradle and ArchUnit enforce it.
4. **The worker is written in Java, not Python.** One language, one dependency lock and one vulnerability scan. The
   process boundary, which is what the design was after, is the same.
5. **Scanned pages** are read with Tesseract when an operator installs it (the container image does). Without it, such
   pages are reported as unread.

## Consequences
- Encryption at rest, key management and row-level security are not needed for this release and are not implemented. The
  modules `crypto`, `audit`, `cases`, `commitments` and `knowledge` stay empty.
- A restart loses open documents. That is acceptable for a session tool and is said in the interface.
- One instance only: a second one would not know the first one's workspaces.
- Memory is the limit, so uploads are refused once a set total is held.
- **Residual risk.** The worker runs as the same operating-system user as the service. It is limited in resources but
  not cut off from the network or from files that user can read. The container reduces that (non-root, read-only file
  system, no capabilities). No specialist has reviewed any of this. That review (G0-SEC) is still required before the
  service is offered to the public.
