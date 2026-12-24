import { Component, type ErrorInfo, type ReactNode } from 'react'
import { Pressable, StyleSheet, Text, View } from 'react-native'
import { useRouter } from 'expo-router'
import { getRuntimeLocale } from '../i18n/runtime'
import { colors } from '../theme/tokens'

const COPY = {
  ko: {
    title: '결제 화면을 불러오지 못했습니다',
    body: '결제 화면에서 오류가 나도 홈과 다른 메뉴는 계속 사용할 수 있습니다.',
    retry: '다시 시도',
    home: '홈으로',
  },
  en: {
    title: 'The payment screen could not be loaded',
    body: 'If this payment screen fails, Home and the other tabs stay available.',
    retry: 'Try again',
    home: 'Go to Home',
  },
} as const

type Props = { children: ReactNode }
type State = { failed: boolean }

/**
 * Isolates a credits/payment render failure so the root stack and tabs stay mounted.
 * Retry remounts only the failed payment screen. Home leaves that screen.
 */
export class AppErrorBoundary extends Component<Props, State> {
  state: State = { failed: false }

  static getDerivedStateFromError(): State {
    return { failed: true }
  }

  componentDidCatch(error: Error, info: ErrorInfo) {
    console.warn('[app] payment screen render failed', error.message, info.componentStack)
  }

  render() {
    if (!this.state.failed) {
      return this.props.children
    }
    return <PaymentErrorFallback onRetry={() => this.setState({ failed: false })} />
  }
}

function PaymentErrorFallback({ onRetry }: { onRetry: () => void }) {
  const copy = getRuntimeLocale() === 'ko' ? COPY.ko : COPY.en
  const router = useRouter()
  return (
    <View style={styles.wrap}>
      <Text style={styles.title}>{copy.title}</Text>
      <Text style={styles.body}>{copy.body}</Text>
      <Pressable style={styles.button} onPress={onRetry}>
        <Text style={styles.buttonLabel}>{copy.retry}</Text>
      </Pressable>
      <Pressable style={styles.secondary} onPress={() => router.replace('/')}>
        <Text style={styles.secondaryLabel}>{copy.home}</Text>
      </Pressable>
    </View>
  )
}

const styles = StyleSheet.create({
  wrap: { flex: 1, justifyContent: 'center', padding: 24, backgroundColor: colors.bg, gap: 12 },
  title: { fontSize: 20, fontWeight: '800', color: colors.text },
  body: { fontSize: 15, lineHeight: 22, color: colors.muted },
  button: { alignSelf: 'flex-start', backgroundColor: colors.purple, borderRadius: 10, paddingHorizontal: 14, paddingVertical: 10 },
  buttonLabel: { color: '#fff', fontWeight: '700' },
  secondary: { alignSelf: 'flex-start', paddingHorizontal: 4, paddingVertical: 8 },
  secondaryLabel: { color: colors.purple, fontWeight: '700' },
})
