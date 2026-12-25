// Runs the packaged application, as it would run in production, and drives it with a real browser.
import { defineConfig, devices } from '@playwright/test';
import { readdirSync, statSync } from 'node:fs';
import { resolve } from 'node:path';

const root = resolve(import.meta.dirname, '..');
const libs = resolve(root, 'platform/app/build/libs');
// The newest one: an older version's file may still be there.
const jar = () => readdirSync(libs).filter(f => f.endsWith('.jar') && !f.endsWith('-plain.jar')).map(f => resolve(libs, f))
  .sort((a, b) => statSync(b).mtimeMs - statSync(a).mtimeMs)[0];

const service = (port, extra = {}) => ({
  command: `java -Xmx768m -jar "${jar()}"`,
  cwd: root,
  url: `http://127.0.0.1:${port}/actuator/health/readiness`,
  timeout: 90_000,
  env: { SERVER_PORT: String(port), FINEPRINT_REQUESTS_UPLOADS_PER_TEN_MINUTES: '1000', FINEPRINT_REQUESTS_PER_MINUTE: '100000', ...extra },
});

export default defineConfig({
  testDir: 'tests',
  timeout: 45_000,
  expect: { timeout: 15_000 },
  fullyParallel: true,
  workers: process.env.CI ? 2 : 3,
  forbidOnly: Boolean(process.env.CI),
  reporter: [['list'], ['html', { open: 'never' }]],
  use: { baseURL: 'http://127.0.0.1:8123', channel: 'chrome', locale: 'en-IN', timezoneId: 'Asia/Kolkata', trace: 'retain-on-failure', screenshot: 'only-on-failure' },
  projects: [
    { name: 'desktop', use: { viewport: { width: 1440, height: 900 } } },
    { name: 'phone', use: { ...devices['Pixel 7'], channel: 'chrome' } },
  ],
  // The second service forgets documents after a few seconds, to see what a reader sees when time is up.
  webServer: [service(8123), service(8124, { FINEPRINT_WORKSPACES_IDLE_TIME: '4s' })],
});
