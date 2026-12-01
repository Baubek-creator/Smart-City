import assert from 'node:assert/strict';
import test from 'node:test';
import { registrationSchema } from '../src/features/auth/registrationSchema.ts';

const valid = {
  fullName: 'Synthetic Resident',
  email: 'resident@example.test',
  password: 'Example123!',
  confirmPassword: 'Example123!',
};
for (const [name, changes, expected] of [
  ['valid registration', {}, true],
  ['invalid email', { email: 'example' }, false],
  ['weak password', { password: 'a', confirmPassword: 'a' }, false],
  ['confirmation mismatch', { confirmPassword: 'SomethingElse123!' }, false],
  ['missing name', { fullName: '' }, false],
]) {
  test(name, () => assert.equal(registrationSchema.safeParse({ ...valid, ...changes }).success, expected));
}
