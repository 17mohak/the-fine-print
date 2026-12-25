import { readFile } from 'node:fs/promises';
import { test, expect, choose, ready, part, sample, pdf } from './support.js';

test('the introduction leads to the product, and quotes its sample truthfully', async ({ page }) => {
  await page.goto('/');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('They wrote the fine print.');
  for (const [name, id] of [['How it works', 'how'], ['What it reads', 'reads'], ['Privacy', 'privacy']]) {
    await page.getByRole('navigation').getByRole('link', { name }).click();
    await expect(page.locator(`#${id}`)).toBeInViewport();
  }
  const quoted = await page.locator('#proof mark, .said blockquote').allTextContents();
  const notes = await page.locator('#proof .note:not(.dash), .reading .words').allTextContents();
  await page.getByRole('link', { name: 'Try a sample policy' }).first().click();
  await ready(page);
  const report = await page.evaluate(async () => {
    const { documents } = await (await fetch('/api/v1/workspace')).json();
    return (await fetch(`/api/v1/documents/${documents[0].id}/analysis`)).json();
  });
  const quotes = report.findings.map(f => f.evidence.quote);
  for (const q of quoted) expect(quotes).toContain(q.replace(/^“|”$/g, ''));
  for (const n of notes) expect(report.findings.some(f => f.explanation.startsWith(n))).toBe(true);
});

test('a finding leads to its exact words in the text and on the page', async ({ page }) => {
  await choose(page, 'health-policy.pdf');
  await ready(page);
  await page.getByRole('button', { name: /Your share of each claim.*20%/ }).first().click();
  const quote = (await page.locator('.panel .said blockquote').textContent()).slice(1, -1);
  expect(quote).toContain('co-payment of 20%');
  await expect(page.locator('.panel .said')).toContainText('page 4');
  await expect(page.locator('.panel .said')).toContainText('Matches the document word for word');
  await expect(page.locator('.panel')).toContainText('Our reading');
  await page.getByRole('button', { name: 'Show in the document' }).click();
  await expect(page.locator('.text mark.active').first()).toBeInViewport();
  expect((await page.locator('.text mark.active').allTextContents()).join('')).toBe(quote);

  await page.getByRole('button', { name: 'Pages', exact: true }).click();
  const picture = page.locator('.picture').nth(3);
  await expect(picture.locator('.region').first()).toBeInViewport();
  await expect.poll(() => picture.locator('img').evaluate(i => i.naturalWidth)).toBeGreaterThan(500);

  await part(page, 'Findings');
  await page.getByRole('button', { name: '2.5 Definitions' }).click();
  await expect(page.locator('.clause.arrived')).toContainText('“Insured Person” means');
  await expect(page.locator('.clause.arrived')).toBeInViewport();
});

test('the printed page opens at the passage, not at its top', async ({ page }) => {
  await choose(page, 'health-policy.pdf');
  await ready(page);
  await page.getByRole('button', { name: /A costlier room reduces other costs too/ }).first().click();
  await page.getByRole('button', { name: 'Show in the document' }).click();
  await page.getByRole('button', { name: 'Pages', exact: true }).click();
  await expect(page.locator('.picture').nth(2).locator('.region').first()).toBeInViewport();
});

test('notes beside the text open their finding', async ({ page }) => {
  await choose(page, 'health-policy.pdf');
  await ready(page);
  await part(page, 'Document');
  await page.locator('.margin').getByRole('button', { name: 'A costlier room reduces other costs too' }).click();
  await expect(page.locator('.panel').getByRole('heading', { name: 'A costlier room reduces other costs too' })).toBeVisible();
  await page.getByRole('button', { name: 'Next' }).click();
  await expect(page.locator('.panel .title')).toHaveText('Your share of each claim');
  await page.getByRole('button', { name: 'All findings' }).click();
  await expect(page.locator('.ledger button:focus')).toContainText('Your share of each claim');
});

test('a file can be dropped on the page', async ({ page }) => {
  await page.goto('/read');
  const content = (await readFile(sample('rental-agreement.pdf'))).toString('base64');
  const data = await page.evaluateHandle(b64 => {
    const t = new DataTransfer();
    t.items.add(new File([Uint8Array.from(atob(b64), c => c.charCodeAt(0))], 'rent.pdf', { type: 'application/pdf' }));
    return t;
  }, content);
  await page.locator('.drop').dispatchEvent('dragenter', { dataTransfer: data });
  await expect(page.locator('.drop')).toHaveClass(/over/);
  await page.locator('.drop').dispatchEvent('drop', { dataTransfer: data });
  await ready(page);
  await expect(page.locator('.bar')).toContainText('rent.pdf');
});

for (const [what, file, title] of [
  ['a locked PDF', 'encrypted.pdf', 'This PDF needs a password'],
  ['a damaged PDF', 'damaged.pdf', 'This PDF is damaged'],
  ['something that only claims to be a PDF', { name: 'policy.pdf', mimeType: 'application/pdf', buffer: Buffer.from('<h1>hello</h1>') }, 'This is not a PDF'],
  ['an empty file', { name: 'policy.pdf', mimeType: 'application/pdf', buffer: Buffer.alloc(0) }, 'This file is empty'],
  ['a file over the limit', { name: 'policy.pdf', mimeType: 'application/pdf', buffer: Buffer.alloc(15 * 1024 * 1024 + 1, '%PDF-1.7 ') }, 'This file is too large'],
]) {
  test(`${what} is refused with a reason and a way forward`, async ({ page }) => {
    page.expectsErrors = true;
    await choose(page, file);
    const alert = page.getByRole('alert');
    await expect(alert).toContainText(title);
    await expect(alert.locator('p').first()).not.toBeEmpty();
    await expect(page.getByLabel('Choose a PDF')).toBeEnabled();
    await expect(page.locator('.documents')).toHaveCount(0);
  });
}

test('search and the quotation check answer honestly', async ({ page }) => {
  await choose(page, 'health-policy.pdf');
  await ready(page);
  await part(page, 'Contents');
  const search = page.getByLabel('Search the document');
  await search.fill('GRACE period');
  await search.press('Enter');
  await expect(page.locator('.hits li')).toHaveCount(3);
  await page.locator('.hits button').nth(1).click();
  await expect(page.locator('.text mark.active').first()).toHaveText('Grace Period');
  await expect(page.locator('.text mark.active').first()).toBeInViewport();
  await part(page, 'Contents');
  await search.fill('helicopter');
  await search.press('Enter');
  await expect(page.locator('.results')).toContainText('“helicopter” is not in the text');

  await part(page, 'Findings');
  await page.getByRole('tab', { name: 'Check a quote' }).click();
  const words = page.getByLabel(/Paste the exact words/);
  for (const [text, answer] of [
    ['subject to a co-payment of 20% of the admissible claim amount', 'Yes, word for word'],
    ['subject to a co-payment of 10% of the admissible claim amount', 'Not in the text we read'],
    ['Subject To A Co-Payment of 20%', 'Not exactly'],
    ['ayment of 20%', 'Not as whole words'],
  ]) {
    await words.fill(text);
    await page.getByRole('button', { name: 'Check the words' }).click();
    await expect(page.locator('.answer')).toContainText(answer);
  }
});

test('what the file does not settle is listed', async ({ page }) => {
  await choose(page, 'health-policy.pdf');
  await ready(page);
  await page.getByRole('tab', { name: /Can’t tell/ }).click();
  await expect(page.locator('.panel')).toContainText('Your own figures');
  await expect(page.locator('.panel')).toContainText('Annexure B');
  await expect(page.locator('.panel')).toContainText('Where to look');
});

test('documents of other kinds are read but not explained', async ({ page }) => {
  await choose(page, 'rental-agreement.pdf');
  await ready(page);
  await page.getByRole('tab', { name: /Findings 0/ }).or(page.locator('.views').getByRole('button', { name: 'Findings' })).first().click();
  await page.getByRole('tab', { name: /Findings 0/ }).click();
  await expect(page.locator('.panel')).toContainText('No explanations for this document');
  await page.getByRole('tab', { name: /Figures/ }).click();
  await page.locator('.panel').getByRole('button', { name: /Rs\. 28,500/ }).first().click();
  await expect(page.locator('.text mark.active').first()).toContainText('28,500');
});

test('Hindi text is searchable and marked as Hindi', async ({ page }) => {
  await choose(page, 'health-policy-hindi.pdf');
  await ready(page);
  await part(page, 'Contents');
  await page.getByLabel('Search the document').fill('छत्तीस (36) महीने');
  await page.keyboard.press('Enter');
  await page.locator('.hits button').click();
  await expect(page.locator('.text mark.active').first()).toHaveText('छत्तीस (36) महीने');
  await expect(page.locator('.text [lang=hi]').first()).toBeVisible();
});

test('a scanned page is reported as unread', async ({ page }) => {
  await choose(page, 'mixed-scan.pdf');
  await ready(page);
  await part(page, 'Findings');
  await page.getByRole('tab', { name: /Can’t tell/ }).click();
  await expect(page.locator('.panel')).toContainText('Page 2 not fully read');
});

test('text recognised from a picture is never called a word-for-word match', async ({ page }) => {
  await page.route('**/analysis', async route => {
    const response = await route.fetch();
    const report = await response.json();
    for (const f of report.findings) f.evidence.recognisedFromImage = true;
    await route.fulfill({ response, json: report });
  });
  await choose(page, 'health-policy.pdf');
  await ready(page);
  await page.getByRole('button', { name: /Your share of each claim.*20%/ }).first().click();
  await expect(page.locator('.panel .said')).toContainText('Recognised from a picture of the page');
  await expect(page.locator('.panel .said')).not.toContainText('word for word');
});

test('the report stands on its own', async ({ page }) => {
  await choose(page, 'health-policy.pdf');
  await ready(page);
  await page.getByRole('button', { name: 'Report', exact: true }).click();
  const report = page.locator('.report');
  await expect(report.getByRole('heading', { level: 1 })).toHaveText('Aarogya Select Health Insurance');
  await expect(report).toContainText('It is not legal, financial or medical advice');
  await expect(report).toContainText('No language model was used');
  await expect(report.locator('.entry')).toHaveCount(44);
  const [file] = await Promise.all([page.waitForEvent('download'), page.getByRole('button', { name: 'Download as a web page' }).click()]);
  expect(file.suggestedFilename()).toBe('fine-print-report-health-policy.html');
  const saved = await readFile(await file.path(), 'utf8');
  expect(saved).toContain('co-payment of 20%');
  expect(saved).not.toMatch(/<script|<link|src=|https?:\/\//i);
  await page.emulateMedia({ media: 'print' });
  await expect(page.locator('.bar')).toBeHidden();
  await expect(page.locator('.report-tools')).toBeHidden();
  await page.emulateMedia({ media: 'screen' });
  await page.getByRole('button', { name: 'Back to the document' }).click();
  await expect(page.locator('.panel')).toBeVisible();
});

test('removing erases the document, and a reload shows it is gone', async ({ page }) => {
  await choose(page, 'health-policy.pdf');
  await ready(page);
  const address = await page.evaluate(async () => `/api/v1/documents/${(await (await fetch('/api/v1/workspace')).json()).documents[0].id}/content`);
  await page.getByRole('button', { name: 'Remove', exact: true }).click();
  await expect(page.locator('.erased')).toHaveText('health-policy.pdf has been erased.');
  expect((await page.request.get(address)).status()).toBe(404);
  await page.reload();
  await expect(page.getByText('Drop a PDF here')).toBeVisible();
  await expect(page.locator('.documents')).toHaveCount(0);
});

test('a reload keeps the document; ending the session erases all', async ({ page }) => {
  await choose(page, 'rental-agreement.pdf');
  await ready(page);
  await page.reload();
  await ready(page);
  await page.getByRole('button', { name: 'Add another' }).click();
  await expect(page.locator('.documents li')).toHaveCount(1);
  await page.getByRole('button', { name: 'Erase everything and end this session' }).click();
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Everything is erased');
  expect(await page.context().cookies()).toEqual([]);
});

test('another browser cannot reach the document', async ({ page, browser }) => {
  await choose(page, 'rental-agreement.pdf');
  await ready(page);
  const id = await page.evaluate(async () => (await (await fetch('/api/v1/workspace')).json()).documents[0].id);
  const other = await browser.newContext();
  expect((await other.request.get(`http://127.0.0.1:8123/api/v1/documents/${id}/content`)).status()).toBe(404);
  expect((await other.request.get(`http://127.0.0.1:8123/api/v1/documents/${id}/pages/1/image`)).status()).toBe(404);
  await other.close();
});

test('text that looks like code stays text', async ({ page }) => {
  const line = '<img src=x onerror="document.title=1"><script>alert(1)</script> Rs. 500';
  await choose(page, { name: '<img src=x onerror=alert(1)>.pdf', mimeType: 'application/pdf', buffer: pdf(line) });
  await ready(page);
  await part(page, 'Document');
  await expect(page.locator('.text')).toContainText(line);
  expect(await page.locator('main img, main script').count()).toBe(0);
  await page.getByRole('button', { name: 'Report', exact: true }).click();
  expect(await page.locator('.report img, .report script').count()).toBe(0);
});

test('a document that has expired is explained', async ({ page }) => {
  page.expectsErrors = true;
  await page.goto('http://127.0.0.1:8124/read');
  await page.getByLabel('Choose a PDF').setInputFiles(sample('rental-agreement.pdf'));
  await ready(page);
  await part(page, 'Contents');
  await page.waitForTimeout(4500);
  await page.getByLabel('Search the document').fill('rent');
  await page.keyboard.press('Enter');
  await expect(page.getByRole('alert')).toContainText('Your document has been erased');
  await expect(page.getByLabel('Choose a PDF')).toBeEnabled();
});

test('a service that has to wake up says so, then carries on', async ({ page }) => {
  await page.route('**/api/v1/workspace', async r => { await new Promise(done => setTimeout(done, 2000)); await r.continue(); });
  await page.goto('/read');
  await expect(page.getByText('The service is starting')).toBeVisible();
  await expect(page.getByText('Drop a PDF here')).toBeVisible();
  await expect(page.getByText('No outside specialist has checked its security yet')).toBeVisible();
});

test('when the service cannot be reached, the page says so', async ({ page }) => {
  page.expectsErrors = true;
  await page.route('**/api/v1/workspace', r => r.abort());
  await page.goto('/read');
  await expect(page.getByRole('alert')).toContainText('The service cannot be reached');
  await page.unroute('**/api/v1/workspace');
  await page.getByRole('button', { name: 'Try again' }).click();
  await expect(page.getByText('Drop a PDF here')).toBeVisible();
});
