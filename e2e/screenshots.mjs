// Takes the pictures in docs/images/app from a running service: node screenshots.mjs [http://127.0.0.1:8080]
import { chromium, devices } from '@playwright/test';
import { mkdirSync } from 'node:fs';
import { resolve } from 'node:path';

const base = process.argv[2] ?? 'http://127.0.0.1:8080';
const folder = resolve(import.meta.dirname, '../docs/images/app');
mkdirSync(folder, { recursive: true });
const browser = await chromium.launch({ channel: 'chrome' });
const settings = { locale: 'en-IN', timezoneId: 'Asia/Kolkata', reducedMotion: 'reduce' };

const desktop = await browser.newContext({ ...settings, viewport: { width: 1440, height: 900 } });
const page = await desktop.newPage();
const shot = async (p, name) => {
  await p.waitForTimeout(400);
  await p.screenshot({ path: resolve(folder, `${name}.png`) });
};
await page.goto(base);
await page.evaluate(() => document.fonts.ready);
await shot(page, 'introduction');
await page.goto(`${base}/read`);
await page.getByText('Drop a PDF here').waitFor();
await shot(page, 'add');
await page.getByRole('button', { name: 'Open the sample policy' }).click();
await page.getByRole('button', { name: 'Report', exact: true }).waitFor();
await page.getByRole('button', { name: /A costlier room reduces other costs too/ }).first().click();
await page.getByRole('button', { name: 'Show in the document' }).click();
await shot(page, 'finding');
await page.getByRole('button', { name: 'Pages', exact: true }).click();
await page.waitForFunction(() => {
  const seen = [...document.querySelectorAll('.picture')].filter(p => {
    const box = p.getBoundingClientRect();
    return box.bottom > 0 && box.top < innerHeight;
  });
  return seen.length > 0 && seen.every(p => p.querySelector('img')?.naturalWidth > 0);
});
await shot(page, 'pages');
await page.getByRole('tab', { name: /Can’t tell/ }).click();
await shot(page, 'open-questions');
await page.getByRole('button', { name: 'Report', exact: true }).click();
await shot(page, 'report');
if (process.argv[3]) await page.pdf({ path: process.argv[3], format: 'A4', printBackground: false });

const phone = await browser.newContext({ ...settings, ...devices['Pixel 7'], deviceScaleFactor: 2 });
const small = await phone.newPage();
await small.goto(`${base}/read#sample`);
await small.getByRole('button', { name: 'Report', exact: true }).waitFor();
await small.getByRole('button', { name: /Your share of each claim.*20%/ }).first().click();
await shot(small, 'phone');
await browser.close();
