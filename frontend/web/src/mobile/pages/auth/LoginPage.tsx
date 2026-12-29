'use client'

import { useState } from 'react'
import { Link, useRouter } from '@/i18n.config'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { useQueryClient } from '@tanstack/react-query'
import { z } from 'zod'
import { useLocale, useTranslations } from 'next-intl'
import { useSearchParams } from 'next/navigation'
import { safeNextPath, withNext } from '@/shared/auth/safeNext'
import { authApi } from '@/shared/api/auth'
import { useLoginSubmitGuard } from '@/shared/auth/loginSubmitGuard'
import { isAdminConsolePath, pathAfterLogin } from '@/shared/auth/roleHome'
import SocialLoginButtons from '@/components/auth/SocialLoginButtons'

function createMobileLoginSchema(emailInvalid: string, passwordRequired: string) {
  return z.object({
    email: z.string().email(emailInvalid),
    password: z.string().min(1, passwordRequired),
  })
}

type LoginFormData = z.infer<ReturnType<typeof createMobileLoginSchema>>

export default function MobileLoginPage() {
  const router = useRouter()
  const locale = useLocale()
  const searchParams = useSearchParams()
  const nextPath = safeNextPath(searchParams?.get('next'))
  const queryClient = useQueryClient()
  const t = useTranslations('auth')
  const tValidation = useTranslations('validation')
  const [error, setError] = useState<string | null>(null)
  const [isLoading, setIsLoading] = useState(false)
  const submitGuard = useLoginSubmitGuard()

  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<LoginFormData>({
    resolver: zodResolver(createMobileLoginSchema(tValidation('emailInvalid'), t('passwordRequired'))),
  })

  const onSubmit = async (data: LoginFormData) => {
    if (!submitGuard.tryBegin()) return
    setIsLoading(true)
    setError(null)
    try {
      const response = await authApi.login(data)

      const token = response.token
      const userRole = response.role

      if (!response || !token) {
        setError(t('loginInvalidResponse'))
        setIsLoading(false)
        submitGuard.end()
        return
      }

      const savedToken = localStorage.getItem('accessToken') || localStorage.getItem('auth_token')

      if (!savedToken) {
        setError(t('tokenSaveFailed'))
        setIsLoading(false)
        submitGuard.end()
        return
      }

      queryClient.invalidateQueries({ queryKey: ['currentUser'] })
      queryClient.invalidateQueries({ queryKey: ['currentUser', savedToken] })

      // 고정 지연 대신 세션 확정(/auth/me 200) 후 이동
      await authApi.me()

      const home = pathAfterLogin(userRole)
      if (nextPath && !isAdminConsolePath(nextPath)) {
        // 공유 링크 등에서 왔으면 같은 화면으로 돌아간다(자동 투표 없음).
        window.location.assign(`/${locale}${nextPath}`)
      } else if (isAdminConsolePath(home)) {
        window.location.assign(home)
      } else if (userRole === 'BUSINESS' || userRole === 'AGENCY') {
        router.push('/my/dashboard')
      } else if (userRole === 'APPLICANT' || userRole === 'USER') {
        router.push('/')
      } else {
        router.push('/')
      }
    } catch (err: unknown) {
      const ax = err as { response?: { data?: { message?: string } }; message?: string }
      const errorMessage = ax.response?.data?.message || ax.message || t('loginFailed')
      setError(errorMessage)
      setIsLoading(false)
      submitGuard.end()
    }
  }

  return (
    <div className="flex min-h-screen items-center justify-center p-4">
      <div className="w-full max-w-md">
        <h1 className="mb-8 text-center text-3xl font-bold">{t('loginTitle')}</h1>

        <form method="post" onSubmit={handleSubmit(onSubmit)} className="space-y-6">
          {error && (
            <div className="rounded border border-red-200 bg-red-50 px-4 py-3 text-red-700">
              {error}
            </div>
          )}

          <div>
            <label className="mb-2 block text-sm font-medium">{t('email')}</label>
            <input
              type="email"
              autoComplete="email"
              {...register('email')}
              className="w-full rounded-lg border px-4 py-2"
              placeholder="email@example.com"
            />
            {errors.email && (
              <p className="mt-1 text-sm text-red-500">{errors.email.message}</p>
            )}
          </div>

          <div>
            <label className="mb-2 block text-sm font-medium">{t('password')}</label>
            <input
              type="password"
              autoComplete="current-password"
              {...register('password')}
              className="w-full rounded-lg border px-4 py-2"
              placeholder={t('password')}
            />
            {errors.password && (
              <p className="mt-1 text-sm text-red-500">{errors.password.message}</p>
            )}
          </div>

          <button
            type="submit"
            disabled={!submitGuard.hydrated || isLoading}
            className="w-full rounded-lg bg-gradient-to-r from-violet-600 to-pink-500 px-6 py-3 font-semibold text-white hover:opacity-95 disabled:opacity-50"
          >
            {isLoading ? t('loggingIn') : t('loginButton')}
          </button>
        </form>

        <SocialLoginButtons nextPath={nextPath} />

        <div className="mt-6 space-y-2 text-center">
          <p className="text-gray-600">
            {t('noAccount')}{' '}
            <Link href={withNext('/register', nextPath)} className="text-primary-600 hover:underline">
              {t('registerButton')}
            </Link>
          </p>
          <div className="flex justify-center gap-4 text-sm">
            <a href="/find-user-id" className="hover:text-primary-600 text-gray-600">
              {t('findId')}
            </a>
            <span className="text-gray-400">|</span>
            <a href="/find-password" className="hover:text-primary-600 text-gray-600">
              {t('findPassword')}
            </a>
          </div>
        </div>
      </div>
    </div>
  )
}
