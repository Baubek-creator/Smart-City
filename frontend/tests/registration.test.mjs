import assert from 'node:assert/strict';
import test from 'node:test';
import { registrationSchema } from '../src/features/auth/registrationSchema.ts';

const valid = {
  fullName: 'Synthetic Resident',
  email: 'resident@example.test',
  password: 'kite lamp river',
  confirmPassword: 'kite lamp river',
};
for (const [name, changes, expected] of [
  ['valid registration', {}, true],
  ['invalid email', { email: 'example' }, false],
  ['weak password', { password: 'a', confirmPassword: 'a' }, false],
  ['confirmation mismatch', { confirmPassword: 'another lamp river' }, false],
  ['missing name', { fullName: '' }, false],
]) {
  test(name, () => assert.equal(registrationSchema.safeParse({ ...valid, ...changes }).success, expected));
}
