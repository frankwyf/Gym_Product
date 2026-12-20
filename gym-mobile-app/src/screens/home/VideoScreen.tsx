import { VideoView, useVideoPlayer } from 'expo-video'
import { Alert, Linking, StyleSheet, Text, View } from 'react-native'
import { PrimaryButton } from '../../components/PrimaryButton'
import { Screen } from '../../components/Screen'
import { SectionCard } from '../../components/SectionCard'
import { API_BASE_URL } from '../../constants/config'
import { colors, spacing } from '../../constants/theme'
import { useI18n } from '../../hooks/useI18n'

const VIDEO_URL = `${API_BASE_URL}Environment/About.mp4`

export function VideoScreen() {
  const { t } = useI18n()
  const player = useVideoPlayer(VIDEO_URL)

  const play = async () => {
    try {
      player.play()
    } catch (error) {
      Alert.alert(t('video.unavailable'), String(error))
    }
  }

  const openInBrowser = async () => {
    await Linking.openURL(VIDEO_URL)
  }

  return (
    <Screen>
      <SectionCard title={t('stack.video')} subtitle={t('video.subtitle')}>
        <Text style={styles.text}>{t('video.networkTip')}</Text>
        <VideoView
          player={player}
          style={styles.video}
          nativeControls
          contentFit="contain"
        />
        <View style={styles.actions}>
          <PrimaryButton title={t('video.play')} onPress={() => void play()} />
          <PrimaryButton title={t('video.openUrl')} secondary onPress={() => void openInBrowser()} />
        </View>
      </SectionCard>
    </Screen>
  )
}

const styles = StyleSheet.create({
  text: {
    color: colors.textMuted,
    lineHeight: 20
  },
  video: {
    width: '100%',
    height: 220,
    borderRadius: 14,
    backgroundColor: '#000'
  },
  actions: {
    flexDirection: 'row',
    gap: spacing.sm,
    flexWrap: 'wrap'
  }
})
