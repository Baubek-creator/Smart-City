import { expect, test } from '@playwright/test';
import ru from '../src/i18n/locales/ru.json' with { type: 'json' };
import kk from '../src/i18n/locales/kk.json' with { type: 'json' };
import en from '../src/i18n/locales/en.json' with { type: 'json' };

for (const [language, messages] of Object.entries({ ru, kk, en })) {
  test('mobile sign-in validation in ' + language, async ({ page }) => {
    await page.setViewportSize({ width: 375, height: 812 });
    await page.addInitScript((value) => localStorage.setItem('i18nextLng', value), language);
    await page.route('**/api/auth/refresh', (route) => route.fulfill({ status: 401 }));
    await page.goto('/auth/login');
    await expect(page.getByRole('heading', { name: messages.auth.login.title })).toBeVisible();
    await expect(page.locator('html')).toHaveAttribute('lang', language);
    const email = page.getByLabel(messages.auth.fields.email, { exact: true });
    const validBorder = await email.evaluate((field) => getComputedStyle(field).borderColor);
    await email.focus();
    await page.keyboard.press('Tab');
    await expect(page.getByLabel(messages.auth.fields.password, { exact: true })).toBeFocused();
    await page.locator('form button[type=submit]').click();
    await expect(email).toHaveAttribute('aria-invalid', 'true');
    await expect(email).not.toHaveCSS('border-color', validBorder);
    await expect(email).toHaveAccessibleDescription(messages.auth.errors.invalidEmail);
    expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(375);
  });
}
