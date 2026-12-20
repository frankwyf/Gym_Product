import { useEffect, useState } from 'react'
import { Alert, Pressable, StyleSheet, Text, View } from 'react-native'
import { gymApi } from '../../api/gymApi'
import { InfoRow } from '../../components/InfoRow'
import { PrimaryButton } from '../../components/PrimaryButton'
import { Screen } from '../../components/Screen'
import { SectionCard } from '../../components/SectionCard'
import { colors } from '../../constants/theme'
import { useAppContext } from '../../hooks/useAppContext'
import { useI18n } from '../../hooks/useI18n'
import type { Venue } from '../../types/models'
import { getPendingBooking } from '../../utils/storage'

type Availability = { venue: Venue; date: string; cap: number[] }
const slots = ['09:00', '10:00', '11:00', '15:00', '16:00', '17:00', '18:00', '19:00']

export function VenueDetailScreen({ route, navigation }: { route: any; navigation: any }) {
  const { t } = useI18n()
  const { token, setCart } = useAppContext()
  const [days, setDays] = useState<Availability[]>([])
  const [dayIndex, setDayIndex] = useState(0)
  const [period, setPeriod] = useState(0)
  const [busy, setBusy] = useState(false)
  const [failed, setFailed] = useState(false)
  const venueId = Number(route.params?.venueId ?? 0)

  useEffect(() => {
    let active = true
    if (!venueId) return
    gymApi.venueById(venueId).then((res) => {
      if (!active) return
      const valid = (res.data ?? []).filter((day) => /^\d{4}-\d{2}-\d{2}/.test(day.date))
      setDays(valid)
      setDayIndex(0)
      setPeriod(valid[0]?.cap.findIndex((cap) => cap > 0) ?? -1)
      setFailed(false)
    }).catch(() => { if (active) setFailed(true) })
    return () => { active = false }
  }, [venueId])

  const day = days[dayIndex]
  const addReservation = async () => {
    if (!day || period < 0 || day.cap[period] <= 0 || busy) return
    if (!token) { navigation.navigate('Login'); return }
    setBusy(true)
    try {
      const uid = (await gymApi.userId(token)).data
      if (await getPendingBooking(uid)) { navigation.navigate('Orders'); return }
      await setCart([{ venue: venueId, facility: Number(day.venue.fid), date: day.date.slice(0, 10),
        name: day.venue.vname, price: day.venue.price, period: period + 1, amount: 1 }])
      navigation.navigate('Orders')
    } catch {
      Alert.alert(t('booking.failed'))
    } finally { setBusy(false) }
  }

  return <Screen><SectionCard title={route.params?.title ?? t('stack.venueDetail')} subtitle="Asia/Shanghai">
    <InfoRow label={t('venueDetail.venue')} value={day?.venue.vname} />
    <InfoRow label={t('venueDetail.price')} value={day?.venue.price != null ? '¥' + day.venue.price : '-'} />
    {failed ? <Text style={styles.text}>{t('booking.failed')}</Text> : null}
    <Text style={styles.text}>{t('booking.date')}</Text>
    <View style={styles.wrap}>{days.map((item, index) => <Pressable key={item.date} onPress={() => {
      setDayIndex(index); setPeriod(item.cap.findIndex((cap) => cap > 0))
    }} style={[styles.item, index === dayIndex && styles.active]}>
      <Text style={styles.text}>{item.date.slice(0, 10)}</Text>
    </Pressable>)}</View>
    <Text style={styles.text}>{t('booking.slot')}</Text>
    <View style={styles.wrap}>{(day?.cap ?? []).map((cap, index) => <Pressable key={index} disabled={cap <= 0}
      onPress={() => setPeriod(index)} style={[styles.item, period === index && styles.active, cap <= 0 && styles.disabled]}>
      <Text style={styles.text}>{slots[index]} · {cap}</Text>
    </Pressable>)}</View>
    <PrimaryButton title={t('booking.checkout')} disabled={busy || !day || period < 0 || day.cap[period] <= 0}
      onPress={() => void addReservation()} />
    <PrimaryButton title={t('venueDetail.backReservation')} secondary onPress={() => navigation.goBack()} />
  </SectionCard></Screen>
}

const styles = StyleSheet.create({
  text: { color: colors.text },
  wrap: { flexDirection: 'row', flexWrap: 'wrap', gap: 8 },
  item: { padding: 10, borderRadius: 10, backgroundColor: colors.surfaceAlt, borderWidth: 1, borderColor: colors.border },
  active: { borderColor: colors.primary },
  disabled: { opacity: 0.4 }
})
