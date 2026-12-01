import { test, expect, type Page } from '@playwright/test';
import { createHmac, randomUUID } from 'node:crypto';
function totp(secret: string) {
  const alphabet = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ234567';
  const bits = Array.from(secret.toUpperCase().replace(/=+$/, ''), (char) => {
    const value = alphabet.indexOf(char);
    if (value < 0) throw new Error('Invalid MFA secret');
    return value.toString(2).padStart(5, '0');
  }).join('');
  const key = Buffer.from((bits.match(/.{8}/g) ?? []).map((byte) => parseInt(byte, 2)));
  const counter = Buffer.alloc(8);
  counter.writeBigUInt64BE(BigInt(Math.floor(Date.now() / 30000)));
  const digest = createHmac('sha1', key).update(counter).digest();
  const offset = digest[digest.length - 1]! & 0x0f;
  return String((digest.readUInt32BE(offset) & 0x7fffffff) % 1000000).padStart(6, '0');
}

function staffPassword() {
  const value = process.env.TEST_DEV_STAFF_PASSWORD ?? process.env.DEV_STAFF_PASSWORD;
  if (!value) throw new Error('Set DEV_STAFF_PASSWORD to the password of the demo staff accounts');
  return value;
}

async function login(page: Page, email: string, password: string) {
  await page.goto('/auth/login');
  await page.locator('#email').fill(email);
  await page.locator('#password').fill(password);
  await page.locator('form button[type=submit]').click();
}

test('resident sees the department resolution and can rate it', async ({ page, browser, request }) => {
  test.setTimeout(150000);
  const email = randomUUID() + '@example.test';
  const password = 'Synthetic-Registration2!';
  const registration = await request.post('/api/auth/register', {
    data: { email, password, fullName: 'Test Resident' },
  });
  expect(registration.status()).toBe(201);
  await login(page, email, password);
  await expect(page).toHaveURL(/\/$/);
  await page.goto('/complaints/mine');
  await expect(page.locator('main .empty-state')).toBeVisible();
  await page.goto('/complaints/submit');
  const title = 'Water supply ' + randomUUID().slice(0, 8);
  await page.locator('#title').fill(title);
  await page.locator('#description').fill('Water supply at synthetic address.');
  await page.locator('#category').selectOption('WATER_SUPPLY');
  const coords = page.locator('form input[placeholder]');
  await coords.first().fill('43.252');
  await coords.nth(1).fill('76.9057');
  await page.locator('form button[type=submit]').click();
  await expect(page.locator('.stat-value')).toContainText('CMP-');
  const staff = await browser.newPage({ baseURL: test.info().project.use.baseURL });
  try {
    await login(staff, 'utilities.staff@smartalmaty.kz', staffPassword());
    let secret = process.env.TEST_UTILITIES_TOTP_SECRET;
    if (!secret) {
      await expect(staff).toHaveURL(/mfa-setup$/);
      const code = staff.locator('main code');
      await expect(code).toBeVisible();
      secret = (await code.innerText()).trim();
    }
    await staff.locator('main input[placeholder="123456"]').fill(totp(secret));
    await staff.locator('main button').last().click();
    await expect(staff).toHaveURL(/\/staff$/);
    await staff.goto('/staff/complaints');
    await staff.getByRole('cell', { name: title, exact: true }).click();
    const detail = staff.getByTestId('status-form');
    for (const [status, note] of [
      ['IN_PROGRESS', 'Inspection underway'],
      ['RESOLVED', 'Water restored'],
    ]) {
      await detail.locator('select').selectOption(status);
      await detail.locator('input').fill(note);
      const saved = staff.waitForResponse(
        (r) => r.request().method() === 'PATCH' && r.url().endsWith('/status'),
      );
      await detail.locator('button').click();
      expect((await saved).status()).toBe(204);
      await page.goto('/complaints/mine');
      await page.getByRole('cell', { name: title, exact: true }).click();
      await expect(page.locator('.timeline')).toContainText(note);
      if (status === 'IN_PROGRESS') await expect(page.locator('td[colspan] select')).toHaveCount(0);
      if (status === 'IN_PROGRESS' && !(await detail.locator('select').isVisible())) {
        await staff.getByRole('cell', { name: title, exact: true }).click();
      }
    }
    const own = page.locator('td[colspan]');
    await own.locator('select').selectOption('4');
    await own.locator('button').last().click();
    await expect(own).toContainText('4/5');
    const again = await browser.newPage({ baseURL: test.info().project.use.baseURL });
    try {
      await login(again, 'utilities.staff@smartalmaty.kz', staffPassword());
      // Every one-time code works once, so wait for the next 30-second step.
      await again.waitForTimeout(30500 - (Date.now() % 30000));
      await again.locator('main input[placeholder="123456"]').fill(totp(secret));
      await again.locator('main button').last().click();
      await expect(again).toHaveURL(/\/staff$/);
    } finally {
      await again.close();
    }
  } finally {
    await staff.close();
  }
});
