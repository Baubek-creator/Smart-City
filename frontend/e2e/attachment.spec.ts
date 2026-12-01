import { test, expect } from '@playwright/test';
import { readFile } from 'node:fs/promises';

test('download a tracked attachment with its tracking token', async ({ page, request }) => {
  const created = await request.post('/api/complaints', {
    data: {
      title: 'Pothole near a crossing',
      description: 'Road surface needs repair.',
      categoryCode: 'ROAD_SURFACE',
      latitude: 43.252,
      longitude: 76.9057,
    },
  });
  expect(created.status()).toBe(201);
  const { complaintId, referenceNumber, anonymousTrackingToken } = await created.json();
  const png = Buffer.from(
    'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/l2kAAAAASUVORK5CYII=',
    'base64',
  );
  const uploaded = await request.post('/api/complaints/' + complaintId + '/attachments', {
    headers: { 'X-Complaint-Token': anonymousTrackingToken },
    multipart: { file: { name: 'road.png', mimeType: 'image/png', buffer: png } },
  });
  expect(uploaded.status()).toBe(201);
  await page.goto('/complaints/track');
  await page.locator('#trackValue').fill(referenceNumber);
  await page.locator('#trackingSecret').fill(anonymousTrackingToken);
  await page.locator('form button[type=submit]').click();
  const download = page.waitForEvent('download');
  await page.getByRole('button', { name: 'attachment.png' }).click();
  const path = await (await download).path();
  // The server writes the picture anew, so only the format is the same.
  expect((await readFile(path!)).subarray(0, 8)).toEqual(png.subarray(0, 8));
  for (const expected of [201, 201, 201, 201, 409]) {
    const extra = await request.post('/api/complaints/' + complaintId + '/attachments', {
      headers: { 'X-Complaint-Token': anonymousTrackingToken },
      multipart: { file: { name: 'road.png', mimeType: 'image/png', buffer: png } },
    });
    expect(extra.status()).toBe(expected);
  }
});
