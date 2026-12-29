import { useEffect, useState } from 'react'
import { Image, StyleSheet, Text, View } from 'react-native'
import { useTranslation } from 'react-i18next'
import { apiRequest } from '../../api/http'
import { isValidAuditionVideoUrl } from '../../domain/videoUrl'
import { colors } from '../../theme/tokens'

type Result = {
  status: string
  thumbnailUrl?: string | null
  title?: string | null
}

export function VideoLinkPreview({ value }: { value: string }) {
  const { t } = useTranslation()
  const [result, setResult] = useState<Result | null>(null)
  const trimmed = value.trim()

  useEffect(() => {
    if (!trimmed || !isValidAuditionVideoUrl(trimmed)) {
      setResult(null)
      return
    }
    const handle = setTimeout(() => {
      void apiRequest<Result>('/me/video-links/validate', { method: 'POST', body: { url: trimmed, purpose: 'AUDITION' } })
        .then(setResult)
        .catch(() => setResult({ status: 'UNVERIFIED' }))
    }, 450)
    return () => clearTimeout(handle)
  }, [trimmed])

  if (!trimmed || !result) return null
  return (
    <View style={styles.box}>
      <Text style={styles.status}>{label(result.status, t)}</Text>
      {result.thumbnailUrl ? <Image source={{ uri: result.thumbnailUrl }} style={styles.thumb} /> : null}
      {result.title ? <Text>{result.title}</Text> : null}
    </View>
  )
}

function label(status: string, t: (key: string) => string) {
  if (status === 'VERIFIED') return t('video.linkVerified')
  if (status === 'UNAVAILABLE') return t('video.linkUnavailable')
  if (status === 'UNSUPPORTED') return t('video.linkUnsupported')
  return t('video.linkUnverified')
}

const styles = StyleSheet.create({
  box: { gap: 8, padding: 8, borderRadius: 8, backgroundColor: colors.surface ?? '#f5f5f5' },
  status: { fontSize: 13 },
  thumb: { width: '100%', aspectRatio: 16 / 9, borderRadius: 8 },
})
