'use client'

import { useEffect, useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useLocale, useTranslations } from 'next-intl'
import { Link, usePathname, useRouter } from '../../i18n.config'
import { authApi } from '@/shared/api/auth'
import { userApi } from '@/shared/api/user'
import { useAuthStore } from '@/shared/auth/authStore'
import { getDisplayNickname } from '@/shared/user/getDisplayNickname'
import { BTN_PRIMARY, DROPDOWN_ITEM } from '@/shared/ui/specClasses'
import { DeviceToggle } from '@/shared/device/DeviceToggle'
import {
  isUiLocale,
  localeSwitchTarget,
  PUBLIC_SELECTOR,
  UI_LOCALE_NATIVE_NAMES,
} from '@/shared/i18n/uiLocales'

/** 언어 이름은 항상 그 언어 자체로 쓴다(한국어 / English / Монгол / ខ្មែរ / Oʻzbekcha). */
function nativeLanguageName(code: string): string {
  return isUiLocale(code) ? UI_LOCALE_NATIVE_NAMES[code] : code.toUpperCase()
}

export default function MainHeader() {
  const t = useTranslations('common')
  const tFallback = useTranslations('fallback')
  const tNav = useTranslations('nav')
  const tAgency = useTranslations('agency')
  const tChannel = useTranslations('channel')
  const tVault = useTranslations('vault')
  const tSaved = useTranslations('savedAuditions')
  const locale = useLocale()
  const router = useRouter()
  const pathname = usePathname()
  const queryClient = useQueryClient()
  const accessToken = useAuthStore((s) => s.accessToken)
  const userRole = useAuthStore((s) => s.role)
  const [isMobileOpen, setIsMobileOpen] = useState(false)
  const [isLanguageOpen, setIsLanguageOpen] = useState(false)
  const [isUserMenuOpen, setIsUserMenuOpen] = useState(false)

  useEffect(() => {
    if (!accessToken) {
      queryClient.removeQueries({ queryKey: ['currentUser'] })
    }
  }, [accessToken, queryClient])

  useEffect(() => {
    useAuthStore.getState().syncFromStorage()
  }, [accessToken])

  const { data: user, isLoading: meLoading } = useQuery({
    queryKey: ['currentUser', accessToken],
    queryFn: () => userApi.getCurrentUser(),
    enabled: Boolean(accessToken),
    retry: false,
    refetchOnWindowFocus: false,
    refetchOnMount: false,
    refetchOnReconnect: false,
    staleTime: Infinity,
    gcTime: 30 * 60 * 1000,
  })

  useEffect(() => {
    setIsLanguageOpen(false)
    setIsMobileOpen(false)
  }, [pathname])

  useEffect(() => {
    if (!isLanguageOpen) return
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setIsLanguageOpen(false)
    }
    const onPointer = (e: PointerEvent) => {
      const el = e.target as Element | null
      if (!el?.closest('[data-language-menu],[data-language-toggle]')) setIsLanguageOpen(false)
    }
    document.addEventListener('keydown', onKey)
    document.addEventListener('pointerdown', onPointer)
    return () => {
      document.removeEventListener('keydown', onKey)
      document.removeEventListener('pointerdown', onPointer)
    }
  }, [isLanguageOpen])

  const locales = PUBLIC_SELECTOR

  const changeLocale = (nextLocale: string) => {
    const target = localeSwitchTarget(pathname, nextLocale)
    if (target.locale !== locale) {
      router.push(target.href + window.location.search + window.location.hash, { locale: target.locale })
    }
    setIsLanguageOpen(false)
    setIsMobileOpen(false)
  }

  const handleLogout = async () => {
    await authApi.logout()
    queryClient.removeQueries({ queryKey: ['currentUser'] })
    setIsUserMenuOpen(false)
    setIsMobileOpen(false)
    router.push('/')
  }

  const closeUserMenu = () => setIsUserMenuOpen(false)

  const displayName = user
    ? getDisplayNickname(
        {
          nickname: user.nickname,
          legalName: user.legalName,
          email: user.email,
          displayName: user.displayName,
        },
        tFallback('userName'),
      )
    : t('myAccount')
  const loggedIn = Boolean(accessToken)
  const showUserChrome = loggedIn && (!meLoading || !!user)

  const navLinkClass =
    'text-sm text-[#555555] no-underline transition-opacity hover:opacity-90 hover:text-black'

  return (
    <header className="fixed inset-x-0 top-0 z-50 border-b border-[#eeeeee] bg-white">
      <div className="flex h-16 items-center justify-between gap-2 px-6 max-lg:h-14 max-lg:px-3" data-testid="site-header-bar">
        <div className="flex min-w-0 items-center gap-0.5 lg:contents">
          <button
            type="button"
            onClick={() => { setIsLanguageOpen(false); setIsMobileOpen((p) => !p) }}
            className="flex h-9 w-9 shrink-0 items-center justify-center rounded border-0 bg-transparent lg:hidden"
            data-testid="mobile-menu-button"
            aria-label={tNav('menu')}
          >
            <svg className="h-5 w-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              {isMobileOpen ? (
                <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M6 18L18 6M6 6l12 12" />
              ) : (
                <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M4 6h16M4 12h16M4 18h16" />
              )}
            </svg>
          </button>
          <Link href="/" className="flex min-w-0 items-center gap-2 no-underline lg:shrink-0" data-testid="brand-link">
            {/* 모바일은 로고 마크 없이 서비스명만, PC(lg 이상)는 별 트로피 마크 + 서비스명. */}
            {/* eslint-disable-next-line @next/next/no-img-element */}
            <img src="/icons/brand-mark.png" alt="" aria-hidden width={36} height={36} className="h-9 w-9 shrink-0 rounded-xl max-lg:hidden" data-testid="brand-mark" />
            <span className="truncate text-base font-semibold text-black max-lg:text-[17px] max-lg:font-extrabold max-lg:tracking-tight">{t('appName')}</span>
          </Link>
        </div>

        <nav className="hidden gap-8 lg:flex">
          <Link href="/auditions" className={navLinkClass}>
            {t('auditions')}
          </Link>
          <Link href="/channels" className={navLinkClass}>
            {t('channels')}
          </Link>
          <Link href="/videos" className={navLinkClass}>
            {t('videos')}
          </Link>
          <Link href="/agencies" className={navLinkClass}>
            {t('agencies')}
          </Link>
        </nav>

        <div className="hidden items-center gap-4 lg:flex">
          <div className="relative">
            <button
              type="button"
              onClick={() => { setIsMobileOpen(false); setIsLanguageOpen((p) => !p) }}
              data-language-toggle
              className="flex cursor-pointer items-center gap-1 border-0 bg-transparent text-sm text-[#555555]"
              data-testid="language-current"
              aria-haspopup="listbox"
              aria-expanded={isLanguageOpen}
              aria-label={t('language')}
            >
              <span className="whitespace-nowrap leading-normal">{nativeLanguageName(locale)}</span>
              <span aria-hidden>▾</span>
            </button>
            {isLanguageOpen && (
              <div data-language-menu role="listbox" className="absolute right-0 top-full z-50 mt-1 min-w-[160px] rounded-lg border border-gray-200 bg-white py-1 shadow-lg">
                {locales.map((item) => (
                  <button
                    key={item}
                    type="button"
                    lang={item}
                    role="option"
                    aria-selected={item === locale}
                    onClick={() => changeLocale(item)}
                    aria-current={item === locale ? 'true' : undefined}
                    data-testid={`language-option-${item}`}
                    className={`flex w-full items-center justify-between gap-3 whitespace-nowrap px-3 py-2 text-left text-sm leading-normal hover:bg-gray-100 ${item === locale ? 'bg-[#f5f3ff] font-semibold text-[#7c3aed]' : ''}`}
                  >
                    <span>{nativeLanguageName(item)}</span>
                    {item === locale ? <span aria-hidden>✓</span> : null}
                  </button>
                ))}
              </div>
            )}
          </div>
          {!showUserChrome ? (
            <>
              <Link href="/login" className="text-sm text-black no-underline">
                {t('login')}
              </Link>
              <Link
                href="/register"
                className="inline-flex h-9 items-center justify-center rounded-lg bg-gradient-to-r from-[#7c3aed] to-[#ec4899] px-4 text-sm font-medium text-white no-underline"
              >
                {t('register')}
              </Link>
            </>
          ) : (
            <div className="relative">
              <button
                type="button"
                onClick={() => setIsUserMenuOpen((p) => !p)}
                className="flex max-w-[200px] items-center gap-2 rounded-full border-0 bg-transparent p-0"
              >
                <div className="flex h-7 w-7 shrink-0 items-center justify-center rounded-full bg-gradient-to-r from-[#7c3aed] to-[#ec4899] text-sm font-semibold text-white">
                  {displayName.charAt(0) || '?'}
                </div>
                <span className="truncate text-sm text-gray-900">{displayName}</span>
              </button>
              {isUserMenuOpen && (
                <div className="absolute right-0 top-full z-50 mt-1 min-w-[200px] rounded-lg border border-gray-200 bg-white py-1 shadow-lg">
                  <Link href="/profile" className={DROPDOWN_ITEM} onClick={closeUserMenu}>
                    {t('profile')}
                  </Link>
                  {userRole === 'SUPER_ADMIN' ? (
                    <Link href="/admin/super" className={DROPDOWN_ITEM} onClick={closeUserMenu}>
                      {tNav('adminConsole')}
                    </Link>
                  ) : null}
                  {userRole === 'AGENCY' || userRole === 'ADMIN' ? (
                    <Link href="/my/dashboard" className={DROPDOWN_ITEM} onClick={closeUserMenu}>
                      {tAgency('dashboard')}
                    </Link>
                  ) : userRole === 'APPLICANT' ? (
                    <Link href="/my/applications" className={DROPDOWN_ITEM} onClick={closeUserMenu}>
                      {tNav('applications')}
                    </Link>
                  ) : null}
                  {accessToken ? (
                    <Link href="/my/saved-auditions" className={DROPDOWN_ITEM} onClick={closeUserMenu}>
                      {tSaved('menu')}
                    </Link>
                  ) : null}
                  <Link href="/channel" className={DROPDOWN_ITEM} onClick={closeUserMenu}>
                    {tChannel('manageMine')}
                  </Link>
                  <Link href="/vault" className={DROPDOWN_ITEM} onClick={closeUserMenu}>
                    {tVault('title')}
                  </Link>
                  <div className="my-1 border-t border-gray-100" />
                  <DeviceToggle className={DROPDOWN_ITEM} onToggled={closeUserMenu} />
                  <button type="button" onClick={handleLogout} className={`${DROPDOWN_ITEM} text-red-600`}>
                    {t('logout')}
                  </button>
                </div>
              )}
            </div>
          )}
        </div>

        <div className="flex shrink-0 items-center gap-1.5 lg:hidden" data-testid="mobile-header-actions">
          <div className="relative">
            <button
              type="button"
              onClick={() => { setIsMobileOpen(false); setIsLanguageOpen((p) => !p) }}
              data-language-toggle
              className="flex h-9 items-center gap-1 rounded-lg border border-gray-200 bg-white px-2 text-xs text-gray-800"
              data-testid="mobile-language-current"
              aria-label={t('language')}
            >
              <svg aria-hidden className="h-4 w-4 shrink-0" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <circle cx="12" cy="12" r="9" strokeWidth={1.8} />
                <path strokeWidth={1.8} d="M3 12h18M12 3c2.5 2.7 2.5 15.3 0 18M12 3c-2.5 2.7-2.5 15.3 0 18" />
              </svg>
              <span className="hidden whitespace-nowrap leading-normal min-[375px]:inline">{nativeLanguageName(locale)}</span>
              <span className="whitespace-nowrap uppercase min-[375px]:hidden">{locale}</span>
              <span aria-hidden>▾</span>
            </button>
            {isLanguageOpen && (
              <div data-language-menu role="listbox" className="absolute right-0 top-full z-50 mt-1 min-w-[150px] rounded-lg border border-gray-200 bg-white py-1 shadow-lg">
                {locales.map((item) => (
                  <button
                    key={item}
                    type="button"
                    lang={item}
                    role="option"
                    aria-selected={item === locale}
                    onClick={() => changeLocale(item)}
                    aria-current={item === locale ? 'true' : undefined}
                    data-testid={`mobile-language-option-${item}`}
                    className={`flex w-full items-center justify-between gap-3 whitespace-nowrap px-3 py-2.5 text-left text-sm leading-normal hover:bg-gray-100 ${item === locale ? 'bg-[#f5f3ff] font-semibold text-[#7c3aed]' : ''}`}
                  >
                    <span>{nativeLanguageName(item)}</span>
                    {item === locale ? <span aria-hidden>✓</span> : null}
                  </button>
                ))}
              </div>
            )}
          </div>
          {!showUserChrome ? (
            <Link
              href="/login"
              data-testid="mobile-login-button"
              className="inline-flex h-9 items-center whitespace-nowrap rounded-lg bg-gradient-to-r from-[#7c3aed] to-[#ec4899] px-3 text-xs font-semibold text-white no-underline"
            >
              {t('login')}
            </Link>
          ) : (
            <button
              type="button"
              onClick={() => { setIsLanguageOpen(false); setIsMobileOpen((p) => !p) }}
              aria-label={displayName}
              data-testid="mobile-account-button"
              className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full border-0 bg-gradient-to-r from-[#7c3aed] to-[#ec4899] text-sm font-semibold text-white"
            >
              {displayName.charAt(0) || '?'}
            </button>
          )}
        </div>
      </div>

      {isMobileOpen && (
        <div className="border-t border-gray-200 bg-white px-4 py-4 shadow-md lg:hidden">
          <div className="flex flex-col gap-1">
            <Link href="/auditions" onClick={() => setIsMobileOpen(false)} className="py-2 text-sm text-gray-900">
              {t('auditions')}
            </Link>
            <Link href="/channels" onClick={() => setIsMobileOpen(false)} className="py-2 text-sm text-gray-900">
              {t('channels')}
            </Link>
            <Link href="/videos" onClick={() => setIsMobileOpen(false)} className="py-2 text-sm text-gray-900">
              {t('videos')}
            </Link>
            <Link href="/agencies" onClick={() => setIsMobileOpen(false)} className="py-2 text-sm text-gray-900">
              {t('agencies')}
            </Link>
          </div>
          <div className="mt-3 border-t border-gray-200 pt-3">
            <div className="mb-2 text-sm text-gray-600">{t('language')}</div>
            <div className="flex flex-wrap gap-2">
              {locales.map((item) => (
                <button
                  key={item}
                  type="button"
                  onClick={() => changeLocale(item)}
                  lang={item}
                  aria-current={item === locale ? 'true' : undefined}
                  className={`rounded border px-2 py-1 text-sm leading-normal ${item === locale ? 'border-[#7c3aed] text-[#7c3aed]' : 'border-gray-200'}`}
                >
                  {nativeLanguageName(item)}
                </button>
              ))}
            </div>
          </div>
          <div className="mt-4 flex flex-col gap-2 border-t border-gray-200 pt-4">
            <DeviceToggle
              className="w-full rounded-lg border border-[#E5E7EB] py-3 text-center text-sm text-gray-900"
              onToggled={() => setIsMobileOpen(false)}
            />
            {showUserChrome ? (
              <>
                <div className="truncate py-1 text-sm font-medium text-gray-900">{displayName}</div>
                <Link
                  href="/profile"
                  onClick={() => setIsMobileOpen(false)}
                  className="w-full rounded-lg border border-[#E5E7EB] py-3 text-center text-sm text-gray-900"
                >
                  {t('profile')}
                </Link>
                {userRole === 'SUPER_ADMIN' ? (
                  <Link
                    href="/admin/super"
                    onClick={() => setIsMobileOpen(false)}
                    className="w-full rounded-lg border border-[#E5E7EB] py-3 text-center text-sm font-medium text-violet-700"
                  >
                    {tNav('adminConsole')}
                  </Link>
                ) : null}
                {userRole === 'AGENCY' || userRole === 'ADMIN' ? (
                  <Link
                    href="/my/dashboard"
                    onClick={() => setIsMobileOpen(false)}
                    className="w-full rounded-lg border border-[#E5E7EB] py-3 text-center text-sm text-gray-900"
                  >
                    {tAgency('dashboard')}
                  </Link>
                ) : userRole === 'APPLICANT' ? (
                  <Link
                    href="/my/applications"
                    onClick={() => setIsMobileOpen(false)}
                    className="w-full rounded-lg border border-[#E5E7EB] py-3 text-center text-sm text-gray-900"
                  >
                    {tNav('applications')}
                  </Link>
                ) : null}
                {accessToken ? (
                  <Link
                    href="/my/saved-auditions"
                    onClick={() => setIsMobileOpen(false)}
                    className="w-full rounded-lg border border-[#E5E7EB] py-3 text-center text-sm text-gray-900"
                  >
                    {tSaved('menu')}
                  </Link>
                ) : null}
                <Link
                  href="/channel"
                  onClick={() => setIsMobileOpen(false)}
                  className="w-full rounded-lg border border-[#E5E7EB] py-3 text-center text-sm text-gray-900"
                >
                  {tChannel('manageMine')}
                </Link>
                <Link
                  href="/vault"
                  onClick={() => setIsMobileOpen(false)}
                  className="w-full rounded-lg border border-[#E5E7EB] py-3 text-center text-sm text-gray-900"
                >
                  {tVault('title')}
                </Link>
                <button
                  type="button"
                  onClick={() => handleLogout()}
                  className="w-full rounded-lg border border-red-100 py-3 text-center text-sm text-red-600"
                >
                  {t('logout')}
                </button>
              </>
            ) : (
              <>
                <Link
                  href="/login"
                  onClick={() => setIsMobileOpen(false)}
                  className="w-full rounded-lg border border-[#E5E7EB] py-3 text-center text-sm text-gray-900"
                >
                  {t('login')}
                </Link>
                <Link
                  href="/register"
                  onClick={() => setIsMobileOpen(false)}
                  className={`${BTN_PRIMARY} w-full justify-center py-3`}
                >
                  {t('register')}
                </Link>
              </>
            )}
          </div>
        </div>
      )}
    </header>
  )
}
