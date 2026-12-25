import AxeBuilder from '@axe-core/playwright';
import { test, expect, choose, ready, part } from './support.js';

async function check(page, what) {
  await page.waitForTimeout(150);
  const { violations } = await new AxeBuilder({ page }).withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa', 'best-practice']).analyze();
  expect(violations.map(v => `${what}: ${v.id}: ${v.nodes.slice(0, 3).map(n => n.target).join(' ; ')}`)).toEqual([]);
  expect(await page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth), `${what} scrolls sideways`).toBeLessThanOrEqual(0);
}

test.use({ contextOptions: { reducedMotion: 'reduce' } });

test('every screen passes the automated accessibility checks', async ({ page }) => {
  page.expectsErrors = true; // the page that does not exist
  await page.goto('/');
  await check(page, 'introduction');
  await page.goto('/no-such-page');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('This page is not here');
  await check(page, 'missing page');
  await page.goto('/read');
  await expect(page.getByText('Drop a PDF here')).toBeVisible();
  await check(page, 'adding a document');
  await choose(page, 'health-policy.pdf');
  await ready(page);
  await check(page, 'findings');
  await page.getByRole('button', { name: /Conditions you already had/ }).first().click();
  await check(page, 'one finding');
  for (const tab of [/Can’t tell/, /Figures/, 'Check a quote']) {
    await page.getByRole('tab', { name: tab }).click();
    await check(page, String(tab));
  }
  await part(page, 'Contents');
  await check(page, 'contents');
  await part(page, 'Document');
  await check(page, 'document');
  await page.getByRole('button', { name: 'Pages', exact: true }).click();
  await check(page, 'pages');
  await page.getByRole('button', { name: 'Report', exact: true }).click();
  await check(page, 'report');
});

test('the whole journey works with the keyboard alone', async ({ page, isMobile }) => {
  test.skip(isMobile, 'a phone has no keyboard');
  const tabTo = async (locator, most = 60) => {
    for (let i = 0; i < most; i++) {
      await page.keyboard.press('Tab');
      if (await locator.evaluate(e => e === document.activeElement).catch(() => false)) return;
    }
    throw new Error(`not reached with Tab: ${locator}`);
  };
  await page.goto('/');
  await page.keyboard.press('Tab');
  await expect(page.getByRole('link', { name: 'Skip to content' })).toBeFocused();
  await tabTo(page.getByRole('link', { name: 'Read my policy' }).first());
  await page.keyboard.press('Enter');
  await expect(page.getByText('Drop a PDF here')).toBeVisible();
  await tabTo(page.getByRole('button', { name: 'Open the sample policy' }));
  await page.keyboard.press('Enter');
  await ready(page);
  await tabTo(page.getByRole('tab', { selected: true }), 150);
  await page.keyboard.press('ArrowRight');
  await expect(page.getByRole('tab', { name: /Can’t tell/ })).toBeFocused();
  await page.keyboard.press('ArrowLeft');
  await tabTo(page.locator('.ledger button').first());
  await page.keyboard.press('Enter');
  await expect(page.locator('.panel .title')).toBeFocused();
  await expect(page.getByRole('status')).toBeAttached();
});
