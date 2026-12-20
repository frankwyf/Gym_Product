import AsyncStorage from '@react-native-async-storage/async-storage'
import * as SecureStore from 'expo-secure-store'
import { STORAGE_KEYS } from '../src/constants/config'
import { clearAccountStorage, getPendingBooking, getStoredToken, setPendingBooking } from '../src/utils/storage'

jest.mock('@react-native-async-storage/async-storage', () =>
  require('@react-native-async-storage/async-storage/jest/async-storage-mock'))
jest.mock('expo-secure-store', () => ({
  WHEN_UNLOCKED_THIS_DEVICE_ONLY: 6,
  getItemAsync: jest.fn(),
  setItemAsync: jest.fn(),
  deleteItemAsync: jest.fn()
}))

beforeEach(async () => {
  await AsyncStorage.clear()
  jest.clearAllMocks()
  jest.mocked(SecureStore.getItemAsync).mockReset()
  jest.mocked(SecureStore.setItemAsync).mockReset()
  jest.mocked(SecureStore.deleteItemAsync).mockReset()
  jest.mocked(SecureStore.getItemAsync).mockResolvedValue(null)
})

test('migrates a legacy token before removing unscoped account data', async () => {
  await AsyncStorage.setItem(STORAGE_KEYS.token, 'legacy')
  await AsyncStorage.setItem(STORAGE_KEYS.cart, '[{}]')
  expect(await getStoredToken()).toBe('legacy')
  expect(SecureStore.setItemAsync).toHaveBeenCalledWith(STORAGE_KEYS.token, 'legacy', expect.any(Object))
  expect(await AsyncStorage.getItem(STORAGE_KEYS.token)).toBeNull()
  expect(await AsyncStorage.getItem(STORAGE_KEYS.cart)).toBeNull()
})

test('keeps the legacy token if the secure write fails', async () => {
  await AsyncStorage.setItem(STORAGE_KEYS.token, 'legacy')
  jest.mocked(SecureStore.setItemAsync).mockRejectedValueOnce(new Error('keychain unavailable'))
  await expect(getStoredToken()).rejects.toThrow('keychain unavailable')
  expect(await AsyncStorage.getItem(STORAGE_KEYS.token)).toBe('legacy')
})

test('does not restore a keychain token after a fresh installation', async () => {
  jest.mocked(SecureStore.getItemAsync).mockResolvedValueOnce('old-token')
  expect(await getStoredToken()).toBeNull()
  expect(SecureStore.deleteItemAsync).toHaveBeenCalledWith(STORAGE_KEYS.token, expect.any(Object))
})

test('pending bookings use a separate key for each owner and survive account cleanup', async () => {
  const booking = { requestId: 'test-id', venueId: 1, date: '2030-01-01', period: 1, accountId: 2, expectedAmount: 30 }
  await setPendingBooking(42, booking)
  await clearAccountStorage()
  expect(SecureStore.setItemAsync).toHaveBeenCalledWith(STORAGE_KEYS.pendingBooking + '-42', JSON.stringify(booking), expect.any(Object))
  jest.mocked(SecureStore.getItemAsync).mockResolvedValueOnce(JSON.stringify(booking))
  expect(await getPendingBooking(42)).toEqual(booking)
  await getPendingBooking(43)
  expect(SecureStore.getItemAsync).toHaveBeenLastCalledWith(STORAGE_KEYS.pendingBooking + '-43', expect.any(Object))
})
