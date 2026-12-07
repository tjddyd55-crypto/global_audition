import { useLocalSearchParams } from 'expo-router'
import { useEffect, useState } from 'react'
import { StyleSheet, View } from 'react-native'
import { useTranslation } from 'react-i18next'
import { isAgencyRole } from '../src/api/endpoints'
import { useAuth } from '../src/auth/AuthProvider'
import { AGENCY_UI_LOCALE } from '../src/i18n/agencyCopy'
import { PRIMARY_LOCALES } from '../src/i18n/runtime'
import { localizeWebPath, webLocaleFor } from '../src/components/webLocalePath'
import { readSession } from '../src/auth/secureSession'
import { WebViewApp } from '../src/components/WebViewApp'
import type { WebSession } from '../src/components/webSessionBootstrap'

/**
 * 복잡한 오디션 생성 등 웹 전용 흐름을 기존 PWA 셸로 연다.
 * PC/웹을 삭제하지 않고, 네이티브에서 가치 낮은 관리 화면만 위임한다.
 * - 앱 로그인 세션을 웹에 넘겨 다시 로그인하지 않게 한다.
 * - 위쪽 안전 영역은 네이티브 헤더가 처리하므로 WebView 는 아래쪽만 맞춘다.
 *   (웹은 앱 UA 마커를 보고 자체 사이트 헤더를 그리지 않는다.)
 * - 웹 언어 선택이 없으므로 경로 로케일을 앱 언어(기획사는 기획사 UI 로케일)에 맞추고, 언어를 바꾸면 다시 연다.
 */
export default function WebFallbackScreen() {
  const { path } = useLocalSearchParams<{ path?: string }>()
  const { session } = useAuth()
  const { i18n } = useTranslation()
  const webLocale = webLocaleFor(isAgencyRole(session?.role), i18n.language, AGENCY_UI_LOCALE, PRIMARY_LOCALES)
  const [webSession, setWebSession] = useState<WebSession | null | undefined>(undefined)

  useEffect(() => {
    let alive = true
    void readSession().then((stored) => {
      if (!alive) return
      setWebSession(stored ? { token: stored.token, role: stored.role, userId: stored.userId } : null)
    })
    return () => {
      alive = false
    }
  }, [session?.userId, session?.role])

  return (
    <View style={styles.fill}>
      {webSession === undefined ? null : (
        <WebViewApp
          key={`${webSession?.userId ?? 'guest'}:${webLocale}`}
          initialPath={localizeWebPath(typeof path === 'string' ? path : undefined, webLocale, PRIMARY_LOCALES)}
          session={webSession}
          safeAreaEdges={['bottom']}
        />
      )}
    </View>
  )
}

const styles = StyleSheet.create({
  fill: { flex: 1, backgroundColor: '#ffffff' },
})
