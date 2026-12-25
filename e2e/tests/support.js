import { test as base, expect } from '@playwright/test';
import { resolve } from 'node:path';

export const samples = resolve(import.meta.dirname, '../../data/samples/documents');
export const sample = name => resolve(samples, name);
export { expect };

/** Every test fails on a console error, a script error, or a request to any other host. */
export const test = base.extend({
  page: async ({ page }, use) => {
    const wrong = [];
    page.on('console', m => m.type() === 'error' && !page.expectsErrors && wrong.push(`console: ${m.text()}`));
    page.on('pageerror', e => wrong.push(`script: ${e}`));
    page.on('request', r => {
      const { protocol, hostname } = new URL(r.url());
      if (protocol.startsWith('http') && hostname !== '127.0.0.1') wrong.push(`request to ${hostname}`);
    });
    await use(page);
    expect(wrong).toEqual([]);
  },
});

export async function choose(page, file) {
  await page.goto('/read');
  await page.getByLabel('Choose a PDF').setInputFiles(typeof file === 'string' ? sample(file) : file);
}

export async function ready(page) {
  await expect(page.getByRole('button', { name: 'Report', exact: true })).toBeVisible();
}

/** On a phone the three parts are shown one at a time. */
export async function part(page, name) {
  const button = page.locator('.views').getByRole('button', { name, exact: true });
  if (await button.isVisible()) await button.click();
}

/** A one-page PDF with the given line of text. */
export function pdf(line) {
  const stream = `BT /F1 11 Tf 60 700 Td (${line.replace(/[\\()]/g, '\\$&')}) Tj ET`;
  const objects = ['<</Type/Catalog/Pages 2 0 R>>', '<</Type/Pages/Kids[3 0 R]/Count 1>>',
    '<</Type/Page/Parent 2 0 R/MediaBox[0 0 595 842]/Resources<</Font<</F1 5 0 R>>>>/Contents 4 0 R>>',
    `<</Length ${stream.length}>>stream\n${stream}\nendstream`, '<</Type/Font/Subtype/Type1/BaseFont/Helvetica>>'];
  let body = '%PDF-1.4\n';
  const offsets = objects.map((o, i) => { const at = body.length; body += `${i + 1} 0 obj${o}endobj\n`; return at; });
  const table = body.length;
  body += `xref\n0 6\n0000000000 65535 f \n${offsets.map(o => `${String(o).padStart(10, '0')} 00000 n \n`).join('')}trailer<</Size 6/Root 1 0 R>>\nstartxref\n${table}\n%%EOF`;
  return Buffer.from(body, 'latin1');
}
