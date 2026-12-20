import { validPassword } from '../src/utils/password'

test('enforces the minimum length and bcrypt byte limit', () => {
  expect(validPassword('short')).toBe(false)
  expect(validPassword('long password')).toBe(true)
  expect(validPassword('汉'.repeat(24))).toBe(true)
  expect(validPassword('汉'.repeat(25))).toBe(false)
  expect(validPassword('😀'.repeat(19))).toBe(false)
})
