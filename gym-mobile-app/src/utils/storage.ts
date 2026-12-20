import AsyncStorage from '@react-native-async-storage/async-storage'
import * as SecureStore from 'expo-secure-store'
import { Platform } from 'react-native'
import { STORAGE_KEYS } from '../constants/config'
import type { CartItem, PendingBooking, ShippingAddress } from '../types/models'
import type { Locale } from '../i18n'

const keychainOptions = { keychainAccessible: SecureStore.WHEN_UNLOCKED_THIS_DEVICE_ONLY }
const installationKey = 'gym-mobile-installation'
let webToken: string | null = null

export async function getStoredToken(): Promise<string | null> {
  if (Platform.OS === 'web') return webToken
  const secureToken = await SecureStore.getItemAsync(STORAGE_KEYS.token, keychainOptions)
  const installed = await AsyncStorage.getItem(installationKey)
  if (!installed) {
    const legacy = await AsyncStorage.getItem(STORAGE_KEYS.token)
    // Keychain entries can survive uninstall. Only migrate an existing app's legacy token.
    if (legacy) {
      await SecureStore.setItemAsync(STORAGE_KEYS.token, legacy, keychainOptions)
    } else if (secureToken) {
      await SecureStore.deleteItemAsync(STORAGE_KEYS.token, keychainOptions)
    }
    await AsyncStorage.multiRemove([STORAGE_KEYS.token, STORAGE_KEYS.cart, STORAGE_KEYS.addresses, STORAGE_KEYS.checkin])
    await AsyncStorage.setItem(installationKey, '1')
    return legacy
  }
  if (secureToken) return secureToken

  const legacyToken = await AsyncStorage.getItem(STORAGE_KEYS.token)
  if (!legacyToken) return null
  // Migrate only after the secure write succeeds. Discard unscoped account data.
  await SecureStore.setItemAsync(STORAGE_KEYS.token, legacyToken, keychainOptions)
  await AsyncStorage.multiRemove([STORAGE_KEYS.token, STORAGE_KEYS.cart, STORAGE_KEYS.addresses, STORAGE_KEYS.checkin])
  return legacyToken
}

export async function setStoredToken(token: string | null): Promise<void> {
  if (Platform.OS === 'web') {
    webToken = token
    return
  }
  if (token) {
    await SecureStore.setItemAsync(STORAGE_KEYS.token, token, keychainOptions)
  } else {
    await SecureStore.deleteItemAsync(STORAGE_KEYS.token, keychainOptions)
  }
  await AsyncStorage.removeItem(STORAGE_KEYS.token)
}

export async function clearAccountStorage(): Promise<void> {
  await AsyncStorage.multiRemove([STORAGE_KEYS.cart, STORAGE_KEYS.addresses, STORAGE_KEYS.checkin])
}

function readArray<T>(raw: string | null): T[] {
  if (!raw) return []
  try {
    const value: unknown = JSON.parse(raw)
    return Array.isArray(value) ? value as T[] : []
  } catch {
    return []
  }
}

export async function getStoredCart(): Promise<CartItem[]> {
  return readArray<CartItem>(await AsyncStorage.getItem(STORAGE_KEYS.cart))
}

export async function setStoredCart(items: CartItem[]) {
  await AsyncStorage.setItem(STORAGE_KEYS.cart, JSON.stringify(items))
}

type CheckInStore = Record<string, number[]>

async function getStoredCheckInMap(): Promise<CheckInStore> {
  const raw = await AsyncStorage.getItem(STORAGE_KEYS.checkin)
  if (!raw) return {}
  try {
    const value: unknown = JSON.parse(raw)
    return value && typeof value === 'object' && !Array.isArray(value) ? value as CheckInStore : {}
  } catch {
    return {}
  }
}

export async function getStoredCheckInDays(monthKey: string): Promise<number[]> {
  const days = (await getStoredCheckInMap())[monthKey]
  return Array.isArray(days) ? days : []
}

export async function setStoredCheckInDays(monthKey: string, days: number[]) {
  const map = await getStoredCheckInMap()
  map[monthKey] = days
  await AsyncStorage.setItem(STORAGE_KEYS.checkin, JSON.stringify(map))
}

export async function getStoredAddresses(): Promise<ShippingAddress[]> {
  return readArray<ShippingAddress>(await AsyncStorage.getItem(STORAGE_KEYS.addresses))
}

export async function setStoredAddresses(addresses: ShippingAddress[]) {
  await AsyncStorage.setItem(STORAGE_KEYS.addresses, JSON.stringify(addresses))
}

export async function getStoredLocale(): Promise<Locale | null> {
  const value = await AsyncStorage.getItem(STORAGE_KEYS.locale)
  return value === 'en' || value === 'zh' || value === 'ja' ? value : null
}

export async function setStoredLocale(locale: Locale) {
  await AsyncStorage.setItem(STORAGE_KEYS.locale, locale)
}

export async function getPendingBooking(uid: number): Promise<PendingBooking | null> {
  const raw = await SecureStore.getItemAsync(STORAGE_KEYS.pendingBooking + '-' + uid, keychainOptions)
  if (!raw) return null
  try {
    const value = JSON.parse(raw) as Partial<PendingBooking>
    return typeof value.requestId === 'string' && typeof value.venueId === 'number' &&
      typeof value.date === 'string' && typeof value.period === 'number' &&
      typeof value.accountId === 'number' && typeof value.expectedAmount === 'number'
      ? value as PendingBooking : null
  } catch {
    return null
  }
}

export async function setPendingBooking(uid: number, value: PendingBooking | null): Promise<void> {
  const key = STORAGE_KEYS.pendingBooking + '-' + uid
  if (value) await SecureStore.setItemAsync(key, JSON.stringify(value), keychainOptions)
  else await SecureStore.deleteItemAsync(key, keychainOptions)
}
