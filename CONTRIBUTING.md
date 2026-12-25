# Contributing

The Fine Print is at its first working release. The most useful contributions right now:

- Wording from a health policy that is missed or explained wrongly. Retype the sentence; do not attach the policy.
- A quotation that the lab verifies but should not, or rejects but should accept.
- Review by native readers of Hindi or another Indian language.
- Criticism of the application: what is confusing, what you would not trust.

Open an issue before a large change. The project is under the [Apache License 2.0](LICENSE), and a contribution you send
is offered under the same licence.

## Ground rules

- **Synthetic data only.** Never put a real policy, contract, identifier or personal detail in an issue or commit.
- **No invented claims.** No fabricated rules, deadlines, citations, users or metrics.
- **Say what is real.** Mock behaviour must be labelled as mock.
- Reminders, accounts, stored documents and anything sent on a person's behalf wait for a recorded decision in
  [DECISION_LOG.md](docs/DECISION_LOG.md). The platform never depends on [`lab/`](lab/README.md).

## Workflow

- Branch from `main`; small commits with imperative subjects.
- Run `./gradlew build` before pushing, and the [browser tests](e2e/README.md) after a change to `web/`. CI must be green.
- A new rule needs an example that must be found and one that must not.
- Dependency changes follow [the local setup guide](docs/runbooks/local-setup.md#updating-dependencies).

## Commit attribution

Commit with your own git identity. Automated tools are not credited as authors or co-authors
([ADR-0008](docs/adr/0008-commit-attribution.md)), and nobody else's attribution is rewritten. CI checks this, and
`git config core.hooksPath ops/git-hooks` checks it locally.
