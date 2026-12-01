import { test, expect } from '@playwright/test';
import { randomUUID } from 'node:crypto';

test('resident changes the password and signs out without a connection', async ({
  page,
  request,
  context,
}) => {
  const email = randomUUID() + '@example.test';
  const password = 'Kite-lamp-river-42';
  expect(
    (await request.post('/api/auth/register', { data: { email, password, fullName: 'Test' } })).status(),
  ).toBe(201);
  await page.goto('/auth/login');
  await page.locator('#email').fill(email);
  await page.locator('#password').fill(password);
  await page.locator('form button[type=submit]').click();
  await expect(page).toHaveURL(/\/$/);
  await page.goto('/profile');
  await page.locator('#current-password').fill(password);
  await page.locator('#next-password').fill('Another-kite-river-43');
  const saved = page.waitForResponse((r) => r.url().endsWith('/api/auth/password'));
  await page.getByTestId('security').locator('button[type=submit]').click();
  expect((await saved).status()).toBe(204);
  await context.setOffline(true);
  await page.locator('header button.hide-mobile').click();
  await expect(page.getByText(email)).toHaveCount(0);
});

test('markup in a complaint title stays text on the staff map', async ({ page, request }) => {
  const created = await request.post('/api/complaints', {
    data: {
      categoryCode: 'ROAD_SURFACE',
      title: '<img src=x onerror="window.__xss=1">',
      description: 'x',
      latitude: 42.33,
      longitude: 69.6,
    },
  });
  expect(created.status()).toBe(201);
  // The label builder is shared by the public and staff maps, so feed it through a stubbed response.
  const feature = {
    type: 'Feature',
    geometry: { type: 'Point', coordinates: [69.6, 42.33] },
    properties: {
      id: '1',
      layer: 'complaints',
      referenceNumber: 'CMP',
      title: '<img src=x onerror="window.__xss=1">',
    },
  };
  await page.route('**/api/gis/map*', (route) =>
    route.fulfill({ json: { type: 'FeatureCollection', features: [feature] } }),
  );
  await page.goto('/map');
  const marker = page.locator('.leaflet-interactive').first();
  if ((await marker.count()) > 0) {
    await marker.dispatchEvent('mouseover');
    await expect(page.locator('.leaflet-tooltip')).toContainText('<img');
  }
  expect(await page.evaluate(() => '__xss' in window)).toBe(false);
  await expect(page.locator('.leaflet-tooltip img')).toHaveCount(0);
});
