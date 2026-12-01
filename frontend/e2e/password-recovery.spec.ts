import { test, expect } from '@playwright/test';
import { randomUUID } from 'node:crypto';

test('restore access using a verification link delivered to the local test mailbox', async ({
  page,
  request,
}) => {
  const mailpit = process.env.TEST_MAILPIT_URL;
  test.skip(!mailpit, 'Requires a separate Mailpit test inbox and enabled SMTP.');
  const email = 'recovery-' + randomUUID() + '@example.test';
  const password = 'Synthetic-New2!' + randomUUID();
  expect(
    (
      await request.post('/api/auth/register', {
        data: { email, fullName: 'Recovery Test', password: 'Synthetic-Old2!' + randomUUID() },
      })
    ).status(),
  ).toBe(201);
  await page.goto('/auth/forgot-password');
  await page.locator('#email').fill(email);
  await page.locator('form button[type=submit]').click();
  await expect(page.locator('main form')).toHaveCount(0);
  let id = '';
  await expect
    .poll(async () => {
      const inbox = await (await request.get(new URL('/api/v1/messages', mailpit).href)).json();
      id =
        inbox.messages.find((m: { To: { Address: string }[] }) => m.To.some((to) => to.Address === email))
          ?.ID ?? '';
      return Boolean(id);
    })
    .toBe(true);
  const letter = await (await request.get(new URL('/api/v1/message/' + id, mailpit).href)).json();
  const link = new URL(letter.Text.match(/https?:\/\/\S+/)[0]);
  expect(link.pathname).toBe('/auth/reset-password');
  await page.goto(link.pathname + link.search);
  await page.locator('#newPassword').fill(password);
  await page.locator('form button[type=submit]').click();
  await expect(page).toHaveURL(/\/auth\/login$/);
  await page.locator('#email').fill(email);
  await page.locator('#password').fill(password);
  await page.locator('form button[type=submit]').click();
  await expect(page).toHaveURL(/\/$/);
});
