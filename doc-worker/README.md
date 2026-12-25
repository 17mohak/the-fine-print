# `doc-worker/`: the sandboxed document worker

The only code in this repository that interprets the bytes of an uploaded PDF. The platform starts it as a **separate
process for each job**, passes the file on standard input, reads the result from standard output and discards it.

| Command | Output |
|---|---|
| `extract` | One JSON object per line: the document, each page with positioned words, then an end marker |
| `render --from N --to M` | Page images (PNG), each prefixed with its page number and length |

- It holds no credentials, receives an empty environment, writes no files and makes no network calls.
- The platform limits its memory, running time and output size, and treats everything it returns as untrusted.
- Pages without a text layer are read with Tesseract when `--tesseract` is given. Without it they are reported as unread.

Design and residual risks: [ADR-0011](../docs/adr/0011-in-memory-workspace-and-java-worker.md).
