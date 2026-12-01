import { expect, test } from '@playwright/test';
import ru from '../src/i18n/locales/ru.json' with { type: 'json' };
import kk from '../src/i18n/locales/kk.json' with { type: 'json' };
import en from '../src/i18n/locales/en.json' with { type: 'json' };

for (const [language, messages] of Object.entries({ ru, kk, en })) {
  test('open data titles, frequency, detail and mobile layout in ' + language, async ({ page }) => {
    await page.addInitScript((value) => localStorage.setItem('i18nextLng', value), language);
    await page.setViewportSize({ width: 375, height: 812 });
    await page.goto('/opendata');
    const cards = page.locator('.dataset-card');
    await expect(cards).toHaveCount(5);
    for (const [slug, text] of Object.entries(messages.opendata.datasets)) {
      const card = cards.filter({ has: page.getByRole('heading', { name: text.title, exact: true }) });
      await expect(card.getByText(text.description, { exact: true })).toBeVisible();
      const frequency =
        slug === 'city-districts' ? 'MONTHLY' : slug.startsWith('complaints-') ? 'REALTIME' : 'DAILY';
      await expect(card.locator('.badge')).toHaveText(messages.opendata.frequency[frequency]);
      const clashes = await card.evaluate((element) => {
        const title = element.querySelector('h3')!.getBoundingClientRect();
        const body = element.querySelector('p')!.getBoundingClientRect();
        return title.bottom > body.top + 1 || element.scrollWidth > element.clientWidth + 1;
      });
      expect(clashes).toBe(false);
    }
    await cards
      .filter({
        has: page.getByRole('heading', {
          name: messages.opendata.datasets['city-districts'].title,
          exact: true,
        }),
      })
      .click();
    await expect(page.locator('.data-panel .leaflet-overlay-pane path').first()).toBeVisible();
    const download = page.waitForEvent('download');
    await page.locator('.data-panel-download').click();
    expect((await download).suggestedFilename()).toBe('city-districts.json');
  });
}

test('public map has accessible zoom controls and district-only geometry', async ({ page }) => {
  await page.setViewportSize({ width: 375, height: 812 });
  const data = page.waitForResponse((response) => response.url().includes('/api/gis/map') && response.ok());
  await page.goto('/map');
  const map = await (await data).json();
  expect(map.features.length).toBeGreaterThan(0);
  for (const feature of map.features) {
    expect(feature.properties.layer).toBe('districts');
    expect(Object.keys(feature.properties).sort()).toEqual(['code', 'complaintCount', 'id', 'layer', 'name']);
    expect(['Polygon', 'MultiPolygon']).toContain(feature.geometry.type);
  }
  await expect(page.locator('.leaflet-overlay-pane path').first()).toBeVisible();
  const zoom = page.locator('.leaflet-control-zoom-in');
  await expect(zoom).toBeVisible();
  await zoom.click();
  await page.locator('.leaflet-control-zoom-out').click();
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(375);
});
