# Sample documents

Every document here is **synthetic**: the insurers, people, properties and figures are invented, and the wording was
written for this project. None of them is a real contract.

| File | Used for |
|---|---|
| `health-policy.pdf` | The built-in demonstration and the main end-to-end test |
| `rental-agreement.pdf` | A document the reader can read but does not interpret |
| `health-policy-hindi.pdf` | Devanagari text layer |
| `scanned-policy.pdf` | Two pages that are only images |
| `scanned-hindi.pdf` | One page in Hindi that is only an image |
| `mixed-scan.pdf` | One page with text, one that is only an image |
| `encrypted.pdf` | Needs a password (`synthetic`) |
| `blank.pdf` | One empty page |
| `damaged.pdf` | Starts like a PDF, then stops |

The first three are printed from `src/*.html` with `python ops/scripts/make_sample_documents.py`; the others are derived
from them with `./gradlew :doc-worker:writeSamples`.
