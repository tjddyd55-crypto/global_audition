import { Component, type ErrorInfo, type ReactNode } from 'react'
import { Pressable, StyleSheet, Text, View } from 'react-native'
import { getRuntimeLocale } from '../i18n/runtime'
import { colors } from '../theme/tokens'

const COPY = {
  ko: {
    title: '화면을 불러오지 못했습니다',
    body: '결제 기능을 불러오지 못해도 앱의 다른 화면은 계속 사용할 수 있습니다.',
    retry: '다시 시도',
  },
  en: {
    title: 'This screen could not be loaded',
    body: 'If payments fail to load, the rest of the app can still be used.',
    retry: 'Try again',
  },
} as const

type Props = { children: ReactNode }
type State = { failed: boolean }

/**
 * Keeps a render failure (including a missing native IAP module on a credits screen)
 * from blanking the whole app. Home and other routes stay reachable after reset.
 */
export class AppErrorBoundary extends Component<Props, State> {
  state: State = { failed: false }

  static getDerivedStateFromError(): State {
    return { failed: true }
  }

  componentDidCatch(error: Error, info: ErrorInfo) {
    console.warn('[app] render failed', error.message, info.componentStack)
  }

  render() {
    if (!this.state.failed) {
      return this.props.children
    }
    const copy = getRuntimeLocale() === 'ko' ? COPY.ko : COPY.en
    return (
      <View style={styles.wrap}>
        <Text style={styles.title}>{copy.title}</Text>
        <Text style={styles.body}>{copy.body}</Text>
        <Pressable style={styles.button} onPress={() => this.setState({ failed: false })}>
          <Text style={styles.buttonLabel}>{copy.retry}</Text>
        </Pressable>
      </View>
    )
  }
}

const styles = StyleSheet.create({
  wrap: { flex: 1, justifyContent: 'center', padding: 24, backgroundColor: colors.bg, gap: 12 },
  title: { fontSize: 20, fontWeight: '800', color: colors.text },
  body: { fontSize: 15, lineHeight: 22, color: colors.muted },
  button: { alignSelf: 'flex-start', backgroundColor: colors.purple, borderRadius: 10, paddingHorizontal: 14, paddingVertical: 10 },
  buttonLabel: { color: '#fff', fontWeight: '700' },
})
