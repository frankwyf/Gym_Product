import { useCallback, useRef, useState } from 'react'
import { Alert, Pressable, StyleSheet, Text } from 'react-native'
import { useFocusEffect } from '@react-navigation/native'
import { ApiError } from '../../api/client'
import { gymApi } from '../../api/gymApi'
import { InfoRow } from '../../components/InfoRow'
import { PrimaryButton } from '../../components/PrimaryButton'
import { Screen } from '../../components/Screen'
import { SectionCard } from '../../components/SectionCard'
import { colors, spacing } from '../../constants/theme'
import { useAppContext } from '../../hooks/useAppContext'
import { useI18n } from '../../hooks/useI18n'
import type { Account, PendingBooking } from '../../types/models'
import { getPendingBooking, setPendingBooking } from '../../utils/storage'

export function OrdersScreen() {
  const { t } = useI18n()
  const { token, cart, clearCart } = useAppContext()
  const [uid, setUid] = useState<number | null>(null)
  const [accounts, setAccounts] = useState<Account[]>([])
  const [selected, setSelected] = useState<number | null>(null)
  const [pending, setPending] = useState<PendingBooking | null>(null)
  const [reservations, setReservations] = useState<Array<Record<string, unknown>>>([])
  const [bills, setBills] = useState<unknown[]>([])
  const [busy, setBusy] = useState(false)
  const [failed, setFailed] = useState(false)
  const lock = useRef(false)
  const [revision, setRevision] = useState(0)

  useFocusEffect(useCallback(() => {
    let active = true
    if (!token) return
    setFailed(false)
    Promise.all([gymApi.userId(token), gymApi.accounts(token), gymApi.paidReservations(token), gymApi.bills(token)])
      .then(async ([user, wallet, paid, bill]) => {
        const saved = await getPendingBooking(user.data)
        if (!active) return
        setUid(user.data); setPending(saved)
        const available = (wallet.data ?? []).filter((a) => (a.active ?? a.isActive) && a.aid != null)
        setAccounts(available); setSelected(available[0]?.aid ?? null)
        setReservations((paid.data ?? []) as Array<Record<string, unknown>>)
        setBills(bill.data ?? [])
      }).catch(() => { if (active) setFailed(true) })
    return () => { active = false }
  }, [token, revision]))

  const submit = async (booking: PendingBooking, owner: number) => {
    if (!token || lock.current) return
    lock.current = true; setBusy(true)
    try {
      await setPendingBooking(owner, booking)
      setPending(booking)
      const result = await gymApi.book(token, booking)
      if (result.code !== 1 || !result.data) throw new Error('Unconfirmed booking')
      await clearCart()
      await setPendingBooking(owner, null)
      setPending(null)
      setRevision((n) => n + 1)
      Alert.alert(t('booking.success'))
    } catch (error) {
      if (error instanceof ApiError && (error.status === 400 ||
          (error.code && ['PRICE_CHANGED', 'SLOT_EXPIRED', 'SLOT_FULL', 'INSUFFICIENT_BALANCE',
            'VENUE_UNAVAILABLE', 'ACCOUNT_UNAVAILABLE'].includes(error.code)))) {
        await setPendingBooking(owner, null)
        setPending(null)
      }
      Alert.alert(t('booking.failed'), pending ? t('booking.resume') : undefined)
    } finally { lock.current = false; setBusy(false) }
  }

  const confirm = async () => {
    if (!token || uid == null || lock.current) return
    if (pending) { await submit(pending, uid); return }
    const item = cart[0]
    if (!item?.venue || !item.date || !item.period || !selected) return
    lock.current = true; setBusy(true)
    try {
      const quote = await gymApi.quoteBooking(token, item.venue, item.date, item.period)
      if (quote.code !== 1 || !quote.data?.requestId) throw new Error('Invalid quote')
      const booking: PendingBooking = { requestId: quote.data.requestId, venueId: item.venue, date: item.date,
        period: item.period, accountId: selected, expectedAmount: quote.data.amount }
      Alert.alert(t('booking.confirm'), quote.data.venueName + ' · ¥' + quote.data.amount, [
        { text: t('common.cancel'), style: 'cancel' },
        { text: t('booking.confirm'), onPress: () => void submit(booking, uid) }
      ], { cancelable: true })
    } catch { Alert.alert(t('booking.failed')) }
    finally { lock.current = false; setBusy(false) }
  }

  return <Screen>
    <SectionCard title={t('orders.unpaid')} subtitle={t('booking.wallet')}>
      {failed && <Text style={styles.text}>{t('booking.failed')}</Text>}
      {cart.map((item, i) => <InfoRow key={i} label={item.name ?? '-'} value={[item.date, item.period].join(' · ')} />)}
      {pending ? <PrimaryButton title={t('booking.resume')} disabled={busy} onPress={() => void confirm()} /> : <>
        {accounts.map((account) => <Pressable key={account.aid} onPress={() => setSelected(account.aid ?? null)}
          style={[styles.account, selected === account.aid && styles.active]}>
          <Text style={styles.text}>#{account.aid} · ¥{account.balance}</Text>
        </Pressable>)}
        <PrimaryButton title={t('booking.confirm')} disabled={busy || failed || uid == null || !cart[0]?.date || !selected}
          onPress={() => void confirm()} />
        {cart.length > 0 && <PrimaryButton title={t('common.cancel')} secondary disabled={busy} onPress={() => void clearCart()} />}
      </>}
    </SectionCard>
    <SectionCard title={t('orders.paidReservations')}>
      {reservations.map((r, i) => <Text key={i} style={styles.text}>{'#' + r.rid + ' · ' + r.rdate + ' · ' + r.period}</Text>)}
    </SectionCard>
    <SectionCard title={t('orders.bills')}>
      {bills.map((b, i) => {
        const bill = b as Record<string, unknown>
        return <Text key={i} style={styles.text}>{'#' + bill.bid + ' · ' + bill.vname + ' · ¥' + bill.figure}</Text>
      })}
    </SectionCard>
  </Screen>
}

const styles = StyleSheet.create({
  text: { color: colors.text },
  account: { padding: spacing.md, borderRadius: 12, borderWidth: 1, borderColor: colors.border, backgroundColor: colors.surfaceAlt },
  active: { borderColor: colors.primary }
})
