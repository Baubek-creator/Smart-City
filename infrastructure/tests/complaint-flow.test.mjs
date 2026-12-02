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

const demoPassword = process.env.DEV_STAFF_PASSWORD;
const secrets = {};

const signedIn = {};
async function staffToken(email = 'roads.staff@smartalmaty.kz') {
  return (signedIn[email] ??= await signIn(email));
}

async function signIn(email) {
  assert.ok(demoPassword, 'Set DEV_STAFF_PASSWORD to the password of the demo staff accounts');
  const password = demoPassword;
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
    secrets[email] = enrollment.secret;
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
  const password = 'Kite-lamp-river-42';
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
        latitude: 43.252,
        longitude: 76.9057,
        description: 'A pothole appeared near the intersection.',
      },
    })
  ).json();
  const path = '/complaints/' + complaint.complaintId;
  const form = new FormData();
  form.append('file', new Blob([png], { type: 'image/png' }), 'road.png');
  await request(path + '/attachments', 201, { method: 'POST', token, form });

  const staff = await staffToken();
  for (const [bounds, expected] of [['76,43,77,44', true], ['69,42,70,43', false]]) {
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
  const stored = Buffer.from(await attachment.arrayBuffer());
  assert.deepEqual(stored.subarray(0, 8), png.subarray(0, 8), 'the picture is written anew');
  await verifyBookingRules(token, staff);

});

async function verifyBookingRules(resident, staff) {
  const admin = await staffToken('admin@smartalmaty.kz');
  const [service] = await (await request('/reference-data/services', 200, { token: resident })).json();
  const day = new Date(Date.now() + (2 + Math.floor(Math.random() * 300)) * 86400000).toISOString().slice(0, 10);
  const start = new Date(day + "T09:00:00+05:00").getTime();
  const windowStart = new Date(start).toISOString();
  const windowEnd = new Date(start + 8 * 3600000).toISOString();
  const schedule = { serviceId: service.id, windowStart, windowEnd, capacityPerSlot: 2 };
  await request('/appointments/slots', 403, { method: 'POST', token: staff, json: schedule });
  await request('/appointments/slots', 400, {
    method: 'POST', token: admin, json: { ...schedule, windowStart: day + 'T21:00:00Z', windowEnd: day + 'T22:00:00Z' },
  });
  await request('/appointments/slots', 400, {
    method: 'POST', token: admin,
    json: { ...schedule, windowStart: new Date(Date.now() - 86400000).toISOString() },
  });
  await request('/appointments/slots', 201, { method: 'POST', token: admin, json: schedule });
  const params = new URLSearchParams({ serviceId: service.id, from: windowStart, to: windowEnd });
  const slots = await (await request('/appointments/slots?' + params, 200, { token: resident })).json();
  assert.ok(slots.length >= 4);
  const book = (slot) => fetch(new URL('/api/appointments', base), {
    method: 'POST', headers: { Authorization: 'Bearer ' + resident, 'Content-Type': 'application/json' },
    body: JSON.stringify({ timeSlotId: slot.id }),
  });
  const first = await book(slots[0]);
  assert.equal(first.status, 201);
  assert.equal((await book(slots[0])).status, 409, 'one resident cannot take two seats in one slot');
  const bookings = await Promise.all(slots.slice(1, 4).map(book));
  assert.deepEqual(bookings.map((r) => r.status).sort(), [201, 201, 409]);
  const booking = await first.json();
  const path = '/appointments/' + booking.id;
  const found = await (await request('/appointments/by-reference/' + booking.referenceCode, 200, { token: admin })).json();
  assert.equal(found.id, booking.id);
  for (const action of ['check-in', 'complete', 'no-show']) {
    await request(path + '/' + action, 403, { method: 'POST', token: staff });
  }
  const education = await staffToken('education.staff@smartalmaty.kz');
  for (const action of ['check-in', 'complete', 'no-show']) {
    await request(path + '/' + action, 409, { method: 'POST', token: education });
  }
  const mine = await (await request('/appointments/mine', 200, { token: resident })).json();
  const own = mine.items.find((a) => a.id === booking.id);
  assert.equal(own.startsAt, slots[0].startsAt);
  assert.ok(own.qrCodePngBase64);
  await request(path + '/cancel', 204, { method: 'POST', token: resident });
  await request(path + '/cancel', 409, { method: 'POST', token: resident });
}

test('complaint, task and deadline stay consistent', async () => {
  const submit = async (extra, expected = 201) =>
    (await request('/complaints', expected, {
      method: 'POST', token: resident,
      json: { categoryCode: 'ROAD_SURFACE', title: 'Road', description: 'Road needs repair', latitude: 43.252, longitude: 76.9057, ...extra },
    })).json();
  const email = 'process-' + randomUUID() + '@example.com';
  const password = 'Kite-lamp-river-42';
  await request('/auth/register', 201, { method: 'POST', json: { email, password, fullName: 'Process Resident' } });
  const session = await request('/auth/login', 200, { method: 'POST', json: { email, password } });
  const cookie = session.headers.get('set-cookie').split(';')[0];
  const resident = (await session.json()).accessToken;
  const head = await staffToken('roads.head@smartalmaty.kz');
  const status = (id, value, expected, note = 'Comment') =>
    request('/complaints/' + id + '/status', expected, { method: 'PATCH', token: head, json: { status: value, note } });
  const detail = async (id) => (await request('/complaints/' + id, 200, { token: head })).json();
  const taskOf = async (id) => {
    const page = await (await request('/tasks?size=100', 200, { token: head })).json();
    return page.items.find((t) => t.complaintId === id);
  };

  await submit({ latitude: 42.315, longitude: 69.59 }, 400);
  await submit({ latitude: 51.5, longitude: -0.12 }, 400);
  await submit({ latitude: 999, longitude: 999 }, 400);
  await submit({ latitude: undefined, longitude: undefined, categoryCode: 'OTHER', districtId: randomUUID() }, 400);

  const road = (await submit({})).complaintId;
  const created = await detail(road);
  assert.ok(created.districtId, 'district comes from the coordinates');
  const hours = (new Date(created.slaDueAt) - new Date(created.createdAt)) / 3600000;
  assert.ok(Math.abs(hours - 120) < 0.1, 'road surface deadline is 120 hours, got ' + hours);
  await status(road, 'CLOSED', 409);
  await status(road, 'ASSIGNED', 409);
  await status(road, 'IN_PROGRESS', 409);
  await status(road, 'RESOLVED', 409);

  const task = await taskOf(road);
  const staff = await (await request('/users/staff', 200, { token: head })).json();
  const worker = staff.find((s) => s.role === 'DEPARTMENT_STAFF');
  await request('/tasks/' + task.id + '/assign', 204, { method: 'PATCH', token: head, json: { assigneeId: worker.userId } });
  assert.equal((await detail(road)).status, 'ASSIGNED');
  const move = (value, expected, reason) =>
    request('/tasks/' + task.id + '/status', expected, { method: 'PATCH', token: head, json: { status: value, reason } });
  await move('IN_PROGRESS', 204);
  assert.equal((await detail(road)).status, 'IN_PROGRESS');
  await move('RESOLVED', 400);
  await move('RESOLVED', 204, 'Repaired');
  const resolved = await detail(road);
  assert.equal(resolved.status, 'RESOLVED');
  assert.equal(resolved.resolutionNote, 'Repaired');
  await move('ASSIGNED', 409, 'x');
  await status(road, 'REJECTED', 409);
  await request('/complaints/' + road + '/rating', 204, { method: 'POST', token: resident, json: { rating: 5 } });
  await request('/complaints/' + road + '/rating', 409, { method: 'POST', token: resident, json: { rating: 1 } });
  await status(road, 'CLOSED', 204);
  const late = new FormData();
  late.append('file', new Blob([png], { type: 'image/png' }), 'late.png');
  await request('/complaints/' + road + '/attachments', 409, { method: 'POST', token: resident, form: late });
  assert.equal((await taskOf(road)).status, 'CLOSED');

  const rejected = (await submit({})).complaintId;
  await status(rejected, 'REJECTED', 400, '');
  await status(rejected, 'REJECTED', 204);
  await status(rejected, 'RESOLVED', 409);
  assert.equal((await taskOf(rejected)).status, 'CLOSED');

  const contested = (await submit({})).complaintId;
  const contestedTask = await taskOf(contested);
  const race = await Promise.all([
    fetch(new URL('/api/tasks/' + contestedTask.id + '/assign', base), { method: 'PATCH', headers: { Authorization: 'Bearer ' + head, 'Content-Type': 'application/json' }, body: JSON.stringify({ assigneeId: worker.userId }) }),
    fetch(new URL('/api/complaints/' + contested + '/status', base), { method: 'PATCH', headers: { Authorization: 'Bearer ' + head, 'Content-Type': 'application/json' }, body: JSON.stringify({ status: 'REJECTED', note: 'x' }) }),
  ]);
  assert.ok(race.every((r) => r.status === 204 || r.status === 409), 'race: ' + race.map((r) => r.status));
  const own = await (await request('/complaints/mine', 200, { token: resident })).json();
  assert.ok(own.items.every((c) => c.possibleDuplicate === false && c.urgency === null), 'triage data stays with staff');
  await request('/complaints/mine?page=2147483647', 200, { token: resident });

  const transferred = (await submit({})).complaintId;
  const transferredTask = await taskOf(transferred);
  const departments = await (await request('/reference-data/departments', 200)).json();
  const utilities = departments.find((d) => d.code === 'UTILITIES').id;
  const reassign = (departmentId, expected) =>
    request('/complaints/' + transferred + '/reassign', expected, { method: 'PATCH', token: head, json: { departmentId } });
  await reassign(randomUUID(), 400);
  await reassign(utilities, 204);
  await request('/tasks/' + transferredTask.id, 403, { token: head });

  await request('/complaints?status=FOO', 400, { token: head });
  await request('/auth/mfa/enroll', 400, { method: 'POST', token: head, json: { password: 'wrong' } });
  await request('/auth/mfa/enroll', 409, { method: 'POST', token: head, json: { password: demoPassword } });

  const refresh = () => fetch(new URL('/api/auth/refresh', base), { method: 'POST', headers: { Cookie: cookie } });
  const tabs = await Promise.all([refresh(), refresh()]);
  assert.deepEqual(tabs.map((r) => r.status).sort(), [200, 409]);
  const winner = await tabs.find((r) => r.status === 200).json();
  await request('/users/me', 200, { token: winner.accessToken });
  await request('/users/me', 200, { token: resident });
  await request('/auth/password', 400, { method: 'POST', token: resident, json: { currentPassword: 'wrong', newPassword: 'Another-kite-river-43' } });
  await request('/auth/password', 400, { method: 'POST', token: resident, json: { currentPassword: password, newPassword: 'SmartAlmaty2026!' } });
  await request('/auth/password', 204, { method: 'POST', token: resident, json: { currentPassword: password, newPassword: 'Another-kite-river-43' } });
  await request('/auth/logout', 204, { method: 'POST', token: resident });
  await request('/users/me', 401, { token: resident });
});

test('an invited employee chooses the password and loses access when disabled', async () => {
  const admin = await staffToken('admin@smartalmaty.kz');
  const departments = await (await request('/reference-data/departments', 200)).json();
  const email = 'invited-' + randomUUID() + '@example.com';
  const created = await (
    await request('/users/staff', 201, {
      method: 'POST', token: admin,
      json: { email, fullName: 'Invited Employee', role: 'DEPARTMENT_STAFF', departmentId: departments[0].id, orderReference: 'test' },
    })
  ).json();
  await request('/users/staff', 400, {
    method: 'POST', token: admin,
    json: { email: 'x' + email, fullName: 'X', role: 'DEPARTMENT_STAFF', departmentId: departments[0].id, orderReference: 'test', password: 'chosen-by-admin-1' },
  });
  const password = 'Paper-boat-moon-18';
  await request('/auth/password-reset/confirm', 204, { method: 'POST', json: { token: created.developmentToken, newPassword: password } });
  await request('/auth/password-reset/confirm', 400, { method: 'POST', json: { token: created.developmentToken, newPassword: password } });
  const login = await (await request('/auth/login', 200, { method: 'POST', json: { email, password } })).json();
  assert.equal(login.status, 'MFA_SETUP_REQUIRED');
  const enrollment = await (await request('/auth/mfa/enroll', 200, { method: 'POST', token: login.accessToken })).json();
  const verified = await (await request('/auth/mfa/verify', 200, { method: 'POST', token: login.accessToken, json: { code: totp(enrollment.secret) } })).json();
  await request('/users/me', 401, { token: login.accessToken });
  await request('/users/me', 200, { token: verified.accessToken });
  for (const status of ['INACTIVE', 'ACTIVE']) {
    await request('/admin/users/' + created.userId + '/status', 204, { method: 'PATCH', token: admin, json: { status } });
    await request('/users/me', 401, { token: verified.accessToken });
  }
});

test('only an administrator deletes, and only old finished complaints', async () => {
  const admin = await staffToken('admin@smartalmaty.kz');
  const staff = await staffToken();
  const closed = await (await request('/complaints?status=CLOSED&size=100', 200, { token: admin })).json();
  let old;
  for (const item of closed.items) {
    const detail = await (await request('/complaints/' + item.id, 200, { token: admin })).json();
    if (detail.deletableAfter && new Date(detail.deletableAfter) < new Date()) { old = detail; break; }
  }
  assert.ok(old, 'the demo data has closed complaints older than 90 days');
  await request('/complaints/' + old.id, 403, { method: 'DELETE', token: staff });
  await request('/complaints/' + old.id, 204, { method: 'DELETE', token: admin });
  await request('/complaints/' + old.id, 404, { token: admin });
  await request('/complaints/' + old.id, 404, { method: 'DELETE', token: admin });

  const fresh = await (
    await request('/complaints', 201, {
      method: 'POST',
      json: { categoryCode: 'ROAD_SURFACE', title: 'Fresh pothole', description: 'Still being handled', latitude: 43.252, longitude: 76.9057 },
    })
  ).json();
  const active = await (await request('/complaints/' + fresh.complaintId, 200, { token: admin })).json();
  assert.equal(active.deletableAfter, null, 'an active complaint has no deletion date');
  await request('/complaints/' + fresh.complaintId, 409, { method: 'DELETE', token: admin });
});
