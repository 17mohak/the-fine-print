# Testing

```bash
./gradlew build                    # services, boundaries, contract: 311 tests
cd e2e && npm ci && npx playwright test     # the interface, after :platform:app:bootJar (see e2e/README.md)
```

| What | Where | Covers |
|---|---|---|
| Services | `platform/*/src/test`, `doc-worker/src/test` | Text and positions, clauses, rules, evidence check, workspaces, expiry, limits, worker failures, model answers |
| Whole service | `platform/app/src/test` | Upload to deletion over HTTP with the real worker: isolation, origin checks, headers, limits, logs without content |
| Boundaries | `architecture-tests`, `verifyBoundaries` | Which module may use what, with examples that must fail |
| Contract | `api` | The OpenAPI file is valid and names exactly the addresses that are served |
| Interface | `e2e` | The journey at desktop and phone size, refusals, isolation, expiry, hostile text, keyboard, WCAG 2.2 A and AA rules that can be automated |
| Container | `ops/scripts/smoke_test.py`, `check-container.sh` | Real https, text recognition on scans, no way out, read-only, logs, clean stop |
| Lab | `lab`, `ops/scripts/replay_samples.py` | The algorithms and 28 recorded examples |

CI runs all of these except the recorded lab examples, plus a dependency scan (OSV), a secret scan (gitleaks) and a check
of commit attribution.

All documents are synthetic; see [the samples](../data/samples/documents/README.md).

## Not covered

- Real policies. The rules were written and tested against wording made for this project, so passing tests say nothing
  about accuracy in practice.
- Screen readers, Firefox, Safari, real phones.
- Behaviour under load, and a long-running service.
- A real language-model provider.
