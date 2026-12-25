# Browser tests

Playwright drives the packaged application in Chrome, at desktop and phone size. The tests cover the whole journey,
refusals, isolation between visitors, expiry, keyboard use and automated WCAG 2.2 A and AA checks. A test also fails on
any console error, script error or request to another host.

```bash
./gradlew :platform:app:bootJar :doc-worker:installDist
cd e2e
npm ci
npx playwright test
```

Needs JDK 21, Node 22 or later and an installed Google Chrome.
