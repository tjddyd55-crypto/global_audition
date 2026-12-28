import { useQueryClient } from '@tanstack/react-query'
import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState, type ReactNode } from 'react'
import { AppState } from 'react-native'
import { authApi } from '../api/endpoints'
import type { AuthMe, AuthResponse, UserRole } from '../api/types'
import { ApiError } from '../api/http'
import { clearSession, readSession, writeSession } from './secureSession'
import { disableAndroidPush } from '../features/notifications/androidPush'
import { disableIosPush } from '../features/notifications/iosPush'
import { isOpenAgencyApplication, needsRoleRefresh } from '../features/agency/applicationStatus'

type SignupInput = {
  inviteCode?: string
  email: string
  password: string
  /** 선택. 비우면 서버가 만든다(로그인 아이디는 이메일). */
  nickname?: string
  role: 'APPLICANT' | 'AGENCY'
  name?: string
  countryCode?: string
  companyName?: string
  legalName?: string
  businessRegistrationNumber?: string
  representativeName?: string
  contactPhone?: string
  businessCity?: string
  timezone?: string
  birthDate?: string
  gender?: string
  agreeTerms?: boolean
  agreePrivacyCollection?: boolean
  agreePrivacyDisclosure?: boolean
  agreeMarketing?: boolean
}

type AuthContextValue = {
  ready: boolean
  session: AuthMe | null
  isAuthenticated: boolean
  login: (email: string, password: string) => Promise<AuthMe>
  signup: (input: SignupInput) => Promise<{ recoveryCode: string | null; guardianRequired: boolean }>
  acceptSession: (response: AuthResponse) => Promise<AuthMe>
  logout: () => Promise<void>
  /** 서버 DB 역할로 토큰을 다시 받고 /auth/me 를 갱신한다(기획사 승인·정지 반영). */
  refreshSession: () => Promise<AuthMe | null>
}

const AuthContext = createContext<AuthContextValue | null>(null)

export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient()
  const [ready, setReady] = useState(false)
  const [session, setSession] = useState<AuthMe | null>(null)

  const hydrate = useCallback(async () => {
    try {
      const stored = await readSession()
      if (!stored) {
        setSession(null)
        return
      }
      try {
        const me = await authApi.me()
        setSession(me)
      } catch (error) {
        if (error instanceof ApiError && error.status === 401) {
          await clearSession()
          setSession(null)
        } else {
          setSession({
            userId: stored.userId,
            email: stored.email ?? '',
            role: (stored.role || 'APPLICANT') as UserRole,
            nickname: stored.nickname ?? null,
          })
        }
      }
    } catch {
      // 세션 저장소를 읽지 못하면 로그아웃 상태로 두고, 화면이 준비 완료를 기다리게 한다.
      setSession(null)
    } finally {
      setReady(true)
    }
  }, [])

  useEffect(() => {
    void hydrate()
  }, [hydrate])

  const persist = useCallback(
    async (response: { token: string; role: string; userId: string; email?: string; nickname?: string }) => {
      await writeSession({
        token: response.token,
        role: response.role,
        userId: response.userId,
        email: response.email,
        nickname: response.nickname,
      })
      const me = await authApi.me()
      setSession(me)
      return me
    },
    [],
  )

  const login = useCallback(
    async (email: string, password: string) => {
      const response = await authApi.login(email, password)
      if (!response?.token || !response.userId || !response.role) {
        throw new Error('invalid login response')
      }
      return persist(response)
    },
    [persist],
  )

  const signup = useCallback(
    async (input: SignupInput) => {
      const response = await authApi.signup(input)
      await persist(response)
      return { recoveryCode: response.recoveryCode ?? null, guardianRequired: response.guardianRequired === true }
    },
    [persist],
  )

  const refreshSession = useCallback(async (): Promise<AuthMe | null> => {
    const stored = await readSession()
    if (!stored) return null
    try {
      const response = await authApi.session()
      return await persist(response)
    } catch (error) {
      if (error instanceof ApiError && error.status === 401) {
        await clearSession()
        setSession(null)
      }
      return null
    }
  }, [persist])

  // 기획사 신청 중이면 앱이 앞으로 올 때 상태를 다시 읽어, 승인되면 역할을 바로 반영한다.
  const sessionRef = useRef(session)
  sessionRef.current = session
  useEffect(() => {
    const sub = AppState.addEventListener('change', (state) => {
      const current = sessionRef.current
      if (state !== 'active' || !current) return
      const state0 = current.agencyApplicationState
      if (!isOpenAgencyApplication(state0) && !needsRoleRefresh(current)) return
      void authApi
        .me()
        .then((me) => (needsRoleRefresh(me) ? refreshSession() : (setSession(me), me)))
        .catch(() => undefined)
    })
    return () => sub.remove()
  }, [refreshSession])

  const acceptSession = useCallback(
    async (response: AuthResponse) => {
      if (!response?.token || !response.userId || !response.role) {
        throw new Error('invalid login response')
      }
      return persist(response)
    },
    [persist],
  )

  const logout = useCallback(async () => {
    await disableAndroidPush().catch(() => undefined)
    await disableIosPush().catch(() => undefined)
    try {
      await authApi.logout()
    } catch {
      // 서버 쿠키 정리 실패해도 로컬 세션은 지운다.
    }
    await clearSession()
    queryClient.clear()
    setSession(null)
  }, [queryClient])

  const value = useMemo<AuthContextValue>(
    () => ({
      ready,
      session,
      isAuthenticated: Boolean(session),
      login,
      signup,
      acceptSession,
      logout,
      refreshSession,
    }),
    [ready, session, login, signup, acceptSession, logout, refreshSession],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext)
  if (!ctx) throw new Error('useAuth는 AuthProvider 안에서만 사용할 수 있습니다.')
  return ctx
}
