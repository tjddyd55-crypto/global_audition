import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import {
  ActivityIndicator,
  BackHandler,
  Linking,
  Platform,
  StyleSheet,
  Text,
  View,
} from 'react-native'
import { SafeAreaView, type Edge } from 'react-native-safe-area-context'
import { StatusBar } from 'expo-status-bar'
import type { WebView as WebViewType } from 'react-native-webview'
import { WebView } from 'react-native-webview'
import type {
  ShouldStartLoadRequest,
  WebViewNavigation,
} from 'react-native-webview/lib/WebViewTypes'

import { WEB_URL, isInternalUrl } from '../config/env'
import { SHELL_BUILD_TAG } from '../config/shellBuild'
import { OfflineScreen } from './OfflineScreen'
import { buildWebSessionBootstrap, type WebSession } from './webSessionBootstrap'

type Props = {
  /** 웹 전용 화면으로 바로 열 경로. 예: /ko/my/auditions */
  initialPath?: string
  /**
   * 앱 로그인 세션. 넘기면 웹 저장소에 같은 세션을 심어 웹 화면에서 다시 로그인하지 않는다.
   * null 이면 웹에 남은 세션을 지운다. undefined 면 웹 저장소를 건드리지 않는다(전체 화면 셸).
   */
  session?: WebSession | null
  /** 네이티브 헤더 아래에 끼울 때는 위쪽 안전 영역을 헤더가 이미 처리하므로 ['bottom'] 만 준다. */
  safeAreaEdges?: Edge[]
}

function resolveStartUrl(initialPath?: string): string {
  if (!initialPath) return WEB_URL
  try {
    return new URL(initialPath, WEB_URL.endsWith('/') ? WEB_URL : `${WEB_URL}/`).toString()
  } catch {
    return WEB_URL
  }
}

/**
 * 앱 본체.
 *
 * 구조
 * - WebView: 기존 PWA를 그대로 렌더.
 * - 외부 URL 가로채기: onShouldStartLoadWithRequest 훅에서 외부 링크를 판별해
 *   시스템 브라우저/메일/전화앱 등으로 위임한다.
 * - 뒤로가기: Android 하드웨어 백 버튼은 WebView 히스토리를 먼저 소모하고,
 *   루트에 도달하면 기본 동작(앱 종료)을 허용한다.
 * - 에러 복구: 로드 실패 시 OfflineScreen을 렌더하여 재시도 UX 제공.
 * - 앱 컨텍스트 식별: UserAgent에 GlobalAuditionApp 마커를 주입해 웹에서 PWA 설치
 *   프롬프트처럼 앱 환경과 충돌하는 UI를 숨길 수 있게 한다.
 */
const DEFAULT_EDGES: Edge[] = ['top', 'bottom']

export function WebViewApp({ initialPath, session, safeAreaEdges = DEFAULT_EDGES }: Props = {}) {
  const webviewRef = useRef<WebViewType>(null)
  const [canGoBack, setCanGoBack] = useState(false)
  const [loadError, setLoadError] = useState(false)

  const sessionBootstrap = useMemo(
    () => (session === undefined ? undefined : buildWebSessionBootstrap(session, WEB_URL)),
    [session],
  )

  const userAgentSuffix = useMemo(
    () => `GlobalAuditionApp/1.0 (${Platform.OS})`,
    [],
  )

  useEffect(() => {
    if (Platform.OS !== 'android') return
    const onBack = () => {
      if (canGoBack && webviewRef.current) {
        webviewRef.current.goBack()
        return true
      }
      return false
    }
    const sub = BackHandler.addEventListener('hardwareBackPress', onBack)
    return () => sub.remove()
  }, [canGoBack])

  const handleNavChange = useCallback((e: WebViewNavigation) => {
    setCanGoBack(e.canGoBack)
  }, [])

  const handleShouldStart = useCallback(
    (req: ShouldStartLoadRequest): boolean => {
      const url = req.url
      if (!url || url === 'about:blank') return true
      if (isInternalUrl(url)) return true
      Linking.openURL(url).catch(() => {
        // 외부 앱이 설치되어 있지 않을 수 있으므로 실패는 무시한다.
      })
      return false
    },
    [],
  )

  const handleRetry = useCallback(() => {
    setLoadError(false)
    webviewRef.current?.reload()
  }, [])

  if (loadError) {
    return (
      <SafeAreaView style={styles.root} edges={safeAreaEdges}>
        <StatusBar style="dark" />
        <OfflineScreen onRetry={handleRetry} />
      </SafeAreaView>
    )
  }

  return (
    <SafeAreaView style={styles.root} edges={safeAreaEdges}>
      <StatusBar style="dark" />
      <WebView
        ref={webviewRef}
        source={{ uri: resolveStartUrl(initialPath) }}
        originWhitelist={['http://*', 'https://*']}
        applicationNameForUserAgent={userAgentSuffix}
        injectedJavaScriptBeforeContentLoaded={sessionBootstrap}
        injectedJavaScriptForMainFrameOnly
        // 세션은 저장소로 넘긴다. 메모·필터 입력을 로그인 폼으로 오인해 비밀번호 저장(삼성 패스) 창이 뜨지 않게 한다.
        saveFormDataDisabled
        onNavigationStateChange={handleNavChange}
        onShouldStartLoadWithRequest={handleShouldStart}
        onError={() => setLoadError(true)}
        onHttpError={(e) => {
          const status = e.nativeEvent.statusCode
          if (status >= 500) setLoadError(true)
        }}
        startInLoadingState
        renderLoading={renderLoader}
        javaScriptEnabled
        domStorageEnabled
        allowsBackForwardNavigationGestures
        pullToRefreshEnabled
        mediaPlaybackRequiresUserAction={false}
        allowsInlineMediaPlayback
        setSupportMultipleWindows={false}
        style={styles.webview}
      />
    </SafeAreaView>
  )
}

function renderLoader() {
  return (
    <View style={styles.loader}>
      <ActivityIndicator size="large" color="#0a0a0a" />
      <Text style={styles.buildTag}>build {SHELL_BUILD_TAG}</Text>
    </View>
  )
}

const styles = StyleSheet.create({
  root: {
    flex: 1,
    backgroundColor: '#ffffff',
  },
  webview: {
    flex: 1,
    backgroundColor: '#ffffff',
  },
  loader: {
    ...StyleSheet.absoluteFillObject,
    alignItems: 'center',
    justifyContent: 'center',
    backgroundColor: '#ffffff',
  },
  buildTag: {
    marginTop: 12,
    fontSize: 11,
    color: '#9ca3af',
    letterSpacing: 0.5,
  },
})
