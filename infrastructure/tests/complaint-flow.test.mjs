import assert from 'node:assert/strict';
import { createHmac, randomUUID } from 'node:crypto';
import test from 'node:test';

const base = process.env.BASE_URL ?? 'http://localhost:8080';
const png = Buffer.from(
  'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/l2kAAAAASUVORK5CYII=',
  'base64',
);

async function request(path, expected, { method = 'GET', token, json, form } = {}) {
  const headers = {};
  if (token) headers.Authorization = 'Bearer ' + token;
  if (json) headers['Content-Type'] = 'application/json';
  const response = await fetch(new URL('/api' + path, base), {
    method,
    headers,
    body: json ? JSON.stringify(json) : form,
    signal: AbortSignal.timeout(15000),
  });
  assert.equal(response.status, expected, method + ' ' + path + ' returned ' + response.status);
  return response;
}

function totp(secret) {
  const alphabet = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ234567';
  const bits = Array.from(secret.toUpperCase().replace(/=+$/, ''), (char) => {
    const value = alphabet.indexOf(char);
    assert.ok(value >= 0, 'MFA secret must use Base32');
    return value.toString(2).padStart(5, '0');
  }).join('');
  const key = Buffer.from((bits.match(/.{8}/g) ?? []).map((byte) => parseInt(byte, 2)));
  const counter = Buffer.alloc(8);
  counter.writeBigUInt64BE(BigInt(Math.floor(Date.now() / 30000)));
  const digest = createHmac('sha1', key).update(counter).digest();
  const offset = digest.at(-1) & 0x0f;
  return String((digest.readUInt32BE(offset) & 0x7fffffff) % 1000000).padStart(6, '0');
}

async function staffToken() {
  const email = 'roads.staff@smartshymkent.kz';
  const password = 'Passw0rd!2026';
  const login = await (await request('/auth/login', 200, { method: 'POST', json: { email, password } })).json();
  if (login.status === 'MFA_SETUP_REQUIRED') {
    const enrollment = await (
      await request('/auth/mfa/enroll', 200, { method: 'POST', token: login.accessToken })
    ).json();
    const verified = await (
      await request('/auth/mfa/verify', 200, {
        method: 'POST',
        token: login.accessToken,
        json: { code: totp(enrollment.secret) },
      })
    ).json();
    return verified.accessToken;
  }
  assert.equal(login.status, 'MFA_REQUIRED');
  assert.ok(process.env.TEST_STAFF_TOTP_SECRET, 'Use a fresh dev database or provide TEST_STAFF_TOTP_SECRET');
  const authenticated = await (
    await request('/auth/login', 200, {
      method: 'POST',
      json: { email, password, mfaCode: totp(process.env.TEST_STAFF_TOTP_SECRET) },
    })
  ).json();
  assert.equal(authenticated.status, 'SUCCESS');
  return authenticated.accessToken;
}

test('resident submits a complaint with a photo and sees the staff status change', async () => {
  const email = 'complaint-' + randomUUID() + '@example.com';
  const password = 'Test-pass42!';
  await request('/auth/register', 201, {
    method: 'POST',
    json: { email, password, fullName: 'Complaint Flow Resident', preferredLanguage: 'en' },
  });
  const citizen = await (await request('/auth/login', 200, { method: 'POST', json: { email, password } })).json();
  assert.equal(citizen.status, 'SUCCESS');
  const token = citizen.accessToken;

  const complaint = await (
    await request('/complaints', 201, {
      method: 'POST',
      token,
      json: {
        categoryCode: 'ROAD_SURFACE',
        title: 'Pothole on the road',
        latitude: 42.315,
        longitude: 69.59,
        description: 'A pothole appeared near the intersection.',
      },
    })
  ).json();
  const path = '/complaints/' + complaint.complaintId;
  const form = new FormData();
  form.append('file', new Blob([png], { type: 'image/png' }), 'road.png');
  await request(path + '/attachments', 201, { method: 'POST', token, form });

  const staff = await staffToken();
  for (const [bounds, expected] of [['69,42,70,43', true], ['70,44,71,45', false]]) {
    const map = await (await request('/gis/map/internal?bounds=' + bounds, 200, { token: staff })).json();
    assert.equal(map.features.some((feature) => feature.properties.id === complaint.complaintId), expected);
  }
  await request(path + '/status', 204, {
    method: 'PATCH',
    token: staff,
    json: { status: 'UNDER_REVIEW', note: 'Road inspection requested.' },
  });

  const tracked = await (await request(path, 200, { token })).json();
  assert.equal(tracked.referenceNumber, complaint.referenceNumber);
  assert.equal(tracked.status, 'UNDER_REVIEW');
  assert.ok(tracked.history.some((entry) => entry.toStatus === 'UNDER_REVIEW'));
  assert.equal(tracked.attachments.length, 1);
  const attachment = await request('/complaints/attachments/' + tracked.attachments[0].id, 200, { token });
  assert.deepEqual(Buffer.from(await attachment.arrayBuffer()), png);
  await verifyBookingRules(token, staff);

});

async function verifyBookingRules(resident, staff) {
  const [service] = await (await request('/reference-data/services', 200, { token: resident })).json();
  const start = Date.now() + 86400000;
  const windowStart = new Date(start).toISOString();
  const windowEnd = new Date(start + 8 * 3600000).toISOString();
  await request('/appointments/slots', 201, {
    method: 'POST', token: staff,
    json: { serviceId: service.id, windowStart, windowEnd, capacityPerSlot: 1 },
  });
  const params = new URLSearchParams({ serviceId: service.id, from: windowStart, to: windowEnd });
  const slots = await (await request('/appointments/slots?' + params, 200, { token: resident })).json();
  assert.ok(slots.length >= 4);
  const bookings = await Promise.all(slots.slice(0, 4).map(slot => fetch(new URL('/api/appointments', base), {
    method: 'POST', headers: { Authorization: 'Bearer ' + resident, 'Content-Type': 'application/json' },
    body: JSON.stringify({ timeSlotId: slot.id }),
  })));
  assert.deepEqual(bookings.map(r => r.status).sort(), [201, 201, 201, 409]);
  const booking = await bookings.find(r => r.status === 201).json();
  const path = '/appointments/' + booking.id;
  await request(path + '/check-in', 204, { method: 'POST', token: staff });
  await request(path + '/complete', 204, { method: 'POST', token: staff });
  await request(path + '/cancel', 409, { method: 'POST', token: resident });
}
