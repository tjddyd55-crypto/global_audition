import { useEffect, useState } from 'react'
import { Image, StyleSheet, Text, View } from 'react-native'
import { colors, radius } from '../theme/tokens'
import { detailCoverAspect, isRenderablePosterUri, POSTER_ASPECT } from '../domain/auditionImages'

/**
 * Never show a silent blank frame for missing or broken Development poster URLs.
 * natural: 상세 커버. 원본 비율 그대로(자르지 않음) 보여 준다.
 */
export function PosterImage({ uri, compact, natural }: { uri?: string | null; compact?: boolean; natural?: boolean }) {
  const [failed, setFailed] = useState(false)
  const [aspect, setAspect] = useState(POSTER_ASPECT)
  const source = uri?.trim() || ''
  useEffect(() => {
    setFailed(false)
    setAspect(POSTER_ASPECT)
  }, [source])
  // 상대 경로·SVG 는 RN Image 가 못 그려 빈 회색 칸이 되므로 바로 placeholder.
  const showImage = isRenderablePosterUri(source) && !failed

  return (
    <View style={[styles.frame, compact && styles.compact, natural && { aspectRatio: aspect }]}>
      {showImage ? (
        <Image
          source={{ uri: source }}
          style={styles.image}
          resizeMode={natural ? 'contain' : 'cover'}
          accessibilityIgnoresInvertColors
          onLoad={natural ? (e) => setAspect(detailCoverAspect(e.nativeEvent.source?.width, e.nativeEvent.source?.height)) : undefined}
          onError={() => setFailed(true)}
        />
      ) : (
        <View style={styles.placeholder} accessibilityLabel="Audition image unavailable">
          <Text style={styles.placeholderTitle}>GLOBAL AUDITION</Text>
          <Text style={styles.placeholderHint}>IMAGE UNAVAILABLE</Text>
        </View>
      )}
    </View>
  )
}

const styles = StyleSheet.create({
  frame: {
    width: '100%',
    aspectRatio: POSTER_ASPECT,
    borderRadius: radius.card,
    overflow: 'hidden',
    backgroundColor: '#f3f4f6',
  },
  compact: { aspectRatio: 16 / 9 },
  image: { width: '100%', height: '100%' },
  placeholder: {
    flex: 1,
    backgroundColor: colors.heroStart,
    alignItems: 'center',
    justifyContent: 'center',
    gap: 6,
  },
  placeholderTitle: { color: colors.purple, fontWeight: '800', fontSize: 16, letterSpacing: 0.6 },
  placeholderHint: { color: colors.muted, fontSize: 11, letterSpacing: 0.4 },
})
