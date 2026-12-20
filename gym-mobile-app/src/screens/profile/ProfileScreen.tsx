import { useEffect, useState } from 'react'
import { Alert, StyleSheet, Text, TextInput, View } from 'react-native'
import { gymApi } from '../../api/gymApi'
import { InfoRow } from '../../components/InfoRow'
import { PrimaryButton } from '../../components/PrimaryButton'
import { Screen } from '../../components/Screen'
import { SectionCard } from '../../components/SectionCard'
import { colors } from '../../constants/theme'
import { useAppContext } from '../../hooks/useAppContext'
import { useI18n } from '../../hooks/useI18n'
import { getPendingBooking } from '../../utils/storage'
import type { Account, CustomerProfile } from '../../types/models'

export function ProfileScreen({ navigation }: { navigation: any }) {
  const { token, setToken, cart, locale, setLocale } = useAppContext()
  const { t } = useI18n()
  const [profile, setProfile] = useState<CustomerProfile | null>(null)
  const [accounts, setAccounts] = useState<Account[]>([])
  const [deletionPassword, setDeletionPassword] = useState('')
  const [deleting, setDeleting] = useState(false)

  const requestDeletion = () => {
    if (!token || !deletionPassword || deleting) return
    Alert.alert(t('profile.deleteRequest'), t('profile.deleteConfirm'), [
      { text: t('common.cancel'), style: 'cancel' },
      { text: t('profile.deleteRequest'), style: 'destructive', onPress: () => void (async () => {
        setDeleting(true)
        try {
          const uid = (await gymApi.userId(token)).data
          if (await getPendingBooking(uid)) {
            Alert.alert(t('booking.resume'))
            navigation.navigate('Orders')
            return
          }
          const result = await gymApi.requestDeletion(token, deletionPassword)
          if (result.code !== 1) { Alert.alert(t('profile.deleteFailed')); return }
          setDeletionPassword('')
          await setToken(null)
          Alert.alert(t('profile.deleteReceived'))
        } catch { Alert.alert(t('profile.deleteFailed')) }
        finally { setDeleting(false) }
      })() }
    ])
  }

  useEffect(() => {
    if (!token) {
      return
    }
    Promise.all([gymApi.customerInfo(token), gymApi.accounts(token)])
      .then(([profileRes, accountRes]) => {
        setProfile(profileRes.data.customer)
        setAccounts(accountRes.data ?? [])
      })
      .catch(() => {
        setProfile(null)
      })
  }, [token])

  const handleLogout = async () => {
    if (token) {
      try {
        await gymApi.logout(token)
      } catch {
        // ignore network failure for local logout
      }
    }
    await setToken(null)
  }

  return (
    <Screen>
      <SectionCard title={t('profile.title')} subtitle={t('profile.subtitle')}>
        <View style={styles.languageRow}>
          <Text style={styles.languageLabel}>{t('language.title')}</Text>
          <View style={styles.languageActions}>
            <PrimaryButton title={t('language.en')} secondary onPress={() => void setLocale('en')} disabled={locale === 'en'} />
            <PrimaryButton title={t('language.zh')} secondary onPress={() => void setLocale('zh')} disabled={locale === 'zh'} />
            <PrimaryButton title={t('language.ja')} secondary onPress={() => void setLocale('ja')} disabled={locale === 'ja'} />
          </View>
        </View>
        {token ? (
          <>
            <InfoRow label="Username" value={profile?.username} />
            <InfoRow label="Membership" value={profile?.membership} />
            <InfoRow label="Cart Items" value={cart.length} />
            <View style={styles.actions}>
              <PrimaryButton title={t('profile.wallet')} onPress={() => navigation.navigate('Wallet')} />
              <PrimaryButton title={t('profile.orders')} secondary onPress={() => navigation.navigate('Orders')} />
              <PrimaryButton title={t('profile.checkin')} secondary onPress={() => navigation.navigate('CheckIn')} />
              <PrimaryButton title={t('profile.addresses')} secondary onPress={() => navigation.navigate('Addresses')} />
              <TextInput style={styles.input} value={deletionPassword} onChangeText={setDeletionPassword}
                secureTextEntry placeholder={t('profile.deletePassword')} placeholderTextColor={colors.textMuted} />
              <PrimaryButton title={t('profile.deleteRequest')} secondary disabled={!deletionPassword || deleting} onPress={requestDeletion} />
              <PrimaryButton title={t('profile.logout')} secondary onPress={() => void handleLogout()} />
            </View>
          </>
        ) : (
          <>
            <Text style={styles.emptyText}>{t('profile.notLoggedIn')}</Text>
            <PrimaryButton title={t('profile.goLogin')} onPress={() => navigation.navigate('Login')} />
          </>
        )}
      </SectionCard>

      <SectionCard title="Accounts" subtitle="Existing wallet accounts.">
        {accounts.map((account, index) => (
          <View key={`${account.aid ?? index}`} style={styles.accountCard}>
            <InfoRow label="Account" value={account.aid} />
            <InfoRow label="Balance" value={`¥${account.balance ?? 0}`} />
            <InfoRow label="Method" value={account.method ?? 'Unknown'} />
          </View>
        ))}
      </SectionCard>
    </Screen>
  )
}

const styles = StyleSheet.create({
  input: { padding: 12, color: colors.text, borderWidth: 1, borderColor: colors.border, borderRadius: 12 },
  languageRow: {
    gap: 8
  },
  languageLabel: {
    color: colors.text,
    fontWeight: '700'
  },
  languageActions: {
    flexDirection: 'row',
    gap: 8,
    flexWrap: 'wrap'
  },
  actions: {
    gap: 12
  },
  emptyText: {
    color: colors.textMuted,
    fontSize: 14
  },
  accountCard: {
    gap: 8,
    backgroundColor: colors.surfaceAlt,
    borderRadius: 16,
    padding: 16
  }
})
