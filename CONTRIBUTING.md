# Contributing

The Fine Print is early. The most useful contributions right now:

- A quotation that the lab verifies but should not, or rejects but should accept.
- Hindi or other Indian-language review of the samples and the prototype.
- Criticism of the prototype: what is confusing, what you would not trust.

Open an issue before a large change. No licence has been chosen yet, so ask before sending substantial code.

## Ground rules

- **Synthetic data only.** Never put a real policy, contract, identifier or personal detail in an issue or commit.
- **No invented claims.** No fabricated rules, deadlines, citations, users or metrics.
- **Say what is real.** Mock behaviour must be labelled as mock.
- Platform phases beyond the current scaffolding wait for a recorded decision in
  [DECISION_LOG.md](docs/DECISION_LOG.md). The platform never depends on [`lab/`](lab/README.md).

## Workflow

- Branch from `main`; small commits with imperative subjects.
- Run `./gradlew build` before pushing. CI must be green.
- Dependency changes follow [the local setup guide](docs/runbooks/local-setup.md#updating-dependencies).

## Commit attribution

Commit with your own git identity. Automated tools are not credited as authors or co-authors
([ADR-0008](docs/adr/0008-commit-attribution.md)), and nobody else's attribution is rewritten. CI checks this, and
`git config core.hooksPath ops/git-hooks` checks it locally.
