import { test, expect } from '@playwright/test';
import { randomUUID } from 'node:crypto';

test('register, reject an incorrect password and sign in through the UI', async ({ page }) => {
  const email = 'ui-' + randomUUID() + '@example.test';
  const password = 'Synthetic-' + randomUUID() + 'Aa1';
  await page.goto('/auth/register');
  await page.locator('#fullName').fill('Synthetic Resident');
  await page.locator('#email').fill(email);
  await page.locator('#password').fill(password);
  await page.locator('#confirmPassword').fill(password);
  const registered = page.waitForResponse((resp) => resp.url().endsWith('/api/auth/register'));
  await page.locator('form button[type=submit]').click();
  expect((await registered).status()).toBe(201);
  await expect(page.locator('main a[href="/auth/login"]')).toBeVisible();
  await page.locator('main a[href="/auth/login"]').click();
  await page.locator('#email').fill(email);
  await page.locator('#password').fill(password + 'wrong');
  await page.locator('form button[type=submit]').click();
  await expect(page.locator('form [role=alert]')).toBeVisible();
  await page.locator('#password').fill(password);
  await page.locator('form button[type=submit]').click();
  await expect(page).toHaveURL(/\/$/);
  await page.goto('/complaints/mine');
  await expect(page.locator('main h1')).toBeVisible();
  await expect(page).toHaveURL(/\/complaints\/mine$/);
});

test('assistant preserves one session across two local answers', async ({ page }) => {
  await page.goto('/assistant');
  let session = '';
  for (const prompt of ['Как подать обращение?', 'Как узнать статус?']) {
    await page.locator('.chat-form input').fill(prompt);
    const response = page.waitForResponse(
      (resp) => resp.url().endsWith('/api/ai/chat') && resp.request().method() === 'POST',
    );
    await page.locator('.chat-form button[type=submit]').click();
    const reply = await response;
    expect(reply.status()).toBe(200);
    const result = await reply.json();
    expect(result.answer.length).toBeGreaterThan(5);
    if (session) expect(result.sessionId).toBe(session);
    session = result.sessionId;
    await expect(page.locator('.chat-bubble-bot').last()).toContainText(result.answer.slice(0, 15));
  }
});

test('submit an anonymous road complaint, then track it with its secret', async ({ page }) => {
  await page.goto('/complaints/submit');
  const title = 'Pothole near a crossing';
  await page.locator('#title').fill(title);
  await page.locator('#description').fill('Road surface needs repair after the rain.');
  await page.locator('#address').fill('Synthetic crossing 12');
  const coordinates = page.locator('form input[placeholder]').filter({ visible: true });
  await coordinates.first().fill('43.252');
  await coordinates.nth(1).fill('76.9057');
  const saved = page.waitForResponse(
    (resp) => resp.url().endsWith('/api/complaints') && resp.request().method() === 'POST',
  );
  await page.locator('form button[type=submit]').click();
  const response = await saved;
  expect(response.status()).toBe(201);
  const result = await response.json();
  expect(result.categoryCode).toBe('ROAD_SURFACE');
  await expect(page.locator('.stat-value')).toHaveText(result.referenceNumber);
  await page.goto('/complaints/track');
  await page.locator('#trackValue').fill(result.referenceNumber);
  await page.locator('form button[type=submit]').click();
  await expect(page.locator('#trackingSecret')).toBeFocused();
  await expect(page.getByRole('heading', { name: title })).toHaveCount(0);
  await page.locator('#trackingSecret').fill(result.anonymousTrackingToken);
  await page.locator('form button[type=submit]').click();
  await expect(page.getByRole('heading', { name: title })).toBeVisible();
  await expect(page.locator('.detail-list')).toContainText('Synthetic crossing 12');
});
