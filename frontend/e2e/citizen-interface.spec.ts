import { expect, test } from '@playwright/test';
import en from '../src/i18n/locales/en.json' with { type: 'json' };
import kk from '../src/i18n/locales/kk.json' with { type: 'json' };
import ru from '../src/i18n/locales/ru.json' with { type: 'json' };

test('switch the mobile interface language on five public pages', async ({ page }) => {
  await page.setViewportSize({ width: 375, height: 812 });
  const routes = ['/auth/login', '/auth/register', '/complaints/submit', '/map', '/opendata'];
  for (const [i, path] of routes.entries()) {
    await page.goto(path);
    for (const [lang, label, strings] of [
      ['kk', 'ҚАЗ', kk],
      ['ru', 'РУС', ru],
      ['en', 'ENG', en],
    ] as const) {
      await page.locator('header').getByRole('button', { name: label, exact: true }).click();
      await expect(page.locator('html')).toHaveAttribute('lang', lang);
      const headings = [
        strings.auth.login.title,
        strings.auth.register.title,
        strings.placeholders.submitComplaint,
        strings.placeholders.publicMap,
        strings.opendata.title,
      ];
      await expect(page.locator('main h1')).toHaveText(headings[i]);
      await expect(page.locator('footer')).toContainText(strings.app.footer);
      expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(375);
    }
  }
});

test('show a resident an error when submission loses its connection', async ({ page }) => {
  await page.goto('/complaints/submit');
  await page.locator('#title').fill('Synthetic connection check');
  await page.locator('#description').fill('Simulated connection loss during submission.');
  await page.route('**/api/complaints', (route) => route.abort('internetdisconnected'));
  await page.locator('form button[type=submit]').click();
  await expect(page.locator('main [role=alert]')).toBeVisible();
  await expect(page.locator('#title')).toHaveValue('Synthetic connection check');
});
