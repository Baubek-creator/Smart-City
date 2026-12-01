import { test, expect } from '@playwright/test';
import { randomUUID } from 'node:crypto';

test('resident without bookings sees the appointments page and a way to book', async ({ page, request }) => {
  const email = randomUUID() + '@example.test';
  const password = 'Synthetic-Registration2!';
  const created = await request.post('/api/auth/register', {
    data: { email, password, fullName: 'Test Resident' },
  });
  expect(created.status()).toBe(201);
  await page.goto('/auth/login');
  await page.locator('#email').fill(email);
  await page.locator('#password').fill(password);
  await page.locator('form button[type=submit]').click();
  await expect(page).toHaveURL(/\/$/);
  await page.goto('/appointments/mine');
  await expect(page.locator('main .empty-state a[href="/appointments/book"]')).toBeVisible();
});

test('clicking the map fills in the coordinates of a complaint', async ({ page }) => {
  await page.goto('/complaints/submit');
  await page.locator('.simple-map').click({ position: { x: 150, y: 120 } });
  const coordinates = page.locator('form input[placeholder]');
  await expect(coordinates.first()).toHaveValue(/^43[.]/);
  await expect(coordinates.nth(1)).toHaveValue(/^7[67][.]/);
});

test('two tabs of one resident both stay signed in', async ({ context, page, request }) => {
  const email = randomUUID() + '@example.test';
  const password = 'Synthetic-Registration2!';
  await request.post('/api/auth/register', { data: { email, password, fullName: 'Two Tabs' } });
  await page.goto('/auth/login');
  await page.locator('#email').fill(email);
  await page.locator('#password').fill(password);
  await page.locator('form button[type=submit]').click();
  await expect(page).toHaveURL(/\/$/);
  const second = await context.newPage();
  await Promise.all([page.goto('/complaints/mine'), second.goto('/complaints/mine')]);
  for (const tab of [page, second]) {
    await expect(tab.locator('main h1')).toBeVisible();
    await expect(tab).toHaveURL(/\/complaints\/mine$/);
  }
});
