import { useEffect, useState } from 'react'
import { Text } from 'react-native'
import { gymApi } from '../../api/gymApi'
import { InfoRow } from '../../components/InfoRow'
import { Screen } from '../../components/Screen'
import { SectionCard } from '../../components/SectionCard'
import { colors } from '../../constants/theme'
import { useAppContext } from '../../hooks/useAppContext'
import { useI18n } from '../../hooks/useI18n'
import type { Account } from '../../types/models'

export function WalletScreen() {
  const { t } = useI18n()
  const { token } = useAppContext()
  const [accounts, setAccounts] = useState<Account[]>([])
  const [failed, setFailed] = useState(false)
  useEffect(() => {
    let active = true
    if (token) gymApi.accounts(token).then((res) => {
      if (active) { setAccounts(res.data ?? []); setFailed(false) }
    }).catch(() => { if (active) setFailed(true) })
    return () => { active = false }
  }, [token])
  return <Screen><SectionCard title={t('wallet.title')} subtitle={t('booking.wallet')}>
    {failed ? <Text style={{ color: colors.textMuted }}>{t('booking.failed')}</Text> : null}
    {accounts.map((account, index) => <SectionCard key={account.aid ?? index} title={'#' + account.aid}>
      <InfoRow label={t('wallet.balance')} value={'¥' + (account.balance ?? 0)} />
      <InfoRow label={t('wallet.method')} value={account.method} />
    </SectionCard>)}
  </SectionCard></Screen>
}
