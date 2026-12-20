import { useCallback, useState } from 'react'
import { Alert, StyleSheet, Text, TextInput, View } from 'react-native'
import { useFocusEffect } from '@react-navigation/native'
import { gymApi } from '../../api/gymApi'
import { PrimaryButton } from '../../components/PrimaryButton'
import { Screen } from '../../components/Screen'
import { SectionCard } from '../../components/SectionCard'
import { colors, spacing } from '../../constants/theme'
import { useAppContext } from '../../hooks/useAppContext'
import { useI18n } from '../../hooks/useI18n'
import type { CommunityEntry } from '../../types/models'

export function CommunityScreen({ navigation }: { navigation: any }) {
  const { t } = useI18n()
  const { token } = useAppContext()
  const [entries, setEntries] = useState<CommunityEntry[]>([])
  const [blocked, setBlocked] = useState<number[]>([])
  const [content, setContent] = useState('')
  const [busy, setBusy] = useState(false)
  const [failed, setFailed] = useState(false)
  const [revision, setRevision] = useState(0)
  useFocusEffect(useCallback(() => {
    let active = true
    if (!token) { setEntries([]); setBlocked([]); return }
    Promise.all([gymApi.communityFeed(token), gymApi.blockedAuthors(token)]).then(([feed, list]) => {
      if (active) { setEntries(feed.data ?? []); setBlocked(list.data ?? []); setFailed(false) }
    }).catch(() => { if (active) setFailed(true) })
    return () => { active = false }
  }, [token, revision]))

  const run = async (action: () => Promise<unknown>) => {
    if (busy) return
    setBusy(true)
    try { await action(); setRevision((n) => n + 1) }
    catch { Alert.alert(t('community.actionFailed')) }
    finally { setBusy(false) }
  }
  const send = () => {
    if (!token || !content.trim()) return
    void run(async () => { await gymApi.createCommunityPost(token, content.trim()); setContent('') })
  }
  const report = (id: number) => {
    if (!token) return
    Alert.alert(t('community.report'), t('community.reportPrompt'), [
      { text: t('common.cancel'), style: 'cancel' },
      { text: t('community.reportAbuse'), onPress: () => void run(() => gymApi.reportPost(token, id, 'abuse')) },
      { text: t('community.reportSpam'), onPress: () => void run(() => gymApi.reportPost(token, id, 'spam')) },
      { text: t('community.reportOther'), onPress: () => void run(() => gymApi.reportPost(token, id, 'other')) }
    ])
  }
  const block = (id: number) => {
    if (!token) return
    Alert.alert(t('community.block'), t('community.blockPrompt'), [
      { text: t('common.cancel'), style: 'cancel' },
      { text: t('community.block'), style: 'destructive', onPress: () => void run(() => gymApi.blockPost(token, id)) }
    ])
  }
  return <Screen><SectionCard title={t('community.title')} subtitle={t('community.rules')}>
    {!token ? <PrimaryButton title={t('auth.login')} onPress={() => navigation.navigate('Login')} /> : <>
      <TextInput style={styles.input} value={content} onChangeText={setContent} multiline maxLength={255}
        placeholder={t('community.compose')} placeholderTextColor={colors.textMuted} />
      <PrimaryButton title={t('community.submitReview')} disabled={busy || !content.trim()} onPress={send} />
      {failed && <Text style={styles.text}>{t('community.actionFailed')}</Text>}
      <PrimaryButton title={t('common.refresh')} secondary onPress={() => setRevision((n) => n + 1)} />
      {entries.map((entry) => <View key={entry.id} style={styles.card}>
        {entry.status === 'pending' && <Text style={styles.text}>{t('community.pending')}</Text>}
        <Text style={styles.text}>{entry.content}</Text>
        {!entry.mine && <View style={styles.actions}>
          <PrimaryButton title={t('community.report')} secondary disabled={busy} onPress={() => report(entry.id)} />
          <PrimaryButton title={t('community.block')} secondary disabled={busy} onPress={() => block(entry.id)} />
        </View>}
      </View>)}
      {blocked.map((author) => <PrimaryButton key={author} title={t('community.unblock') + ' #' + author} secondary
        disabled={busy} onPress={() => void run(() => gymApi.unblockAuthor(token, author))} />)}
    </>}
  </SectionCard></Screen>
}
const styles = StyleSheet.create({
  input: { minHeight: 100, padding: spacing.md, color: colors.text, backgroundColor: colors.surfaceAlt,
    borderRadius: 12, textAlignVertical: 'top' },
  card: { padding: spacing.md, gap: 8, borderRadius: 12, backgroundColor: colors.surfaceAlt },
  text: { color: colors.text },
  actions: { flexDirection: 'row', gap: 8, flexWrap: 'wrap' }
})
