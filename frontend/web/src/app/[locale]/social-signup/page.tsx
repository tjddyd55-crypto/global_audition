'use client'

import { useMemo, useState } from 'react'
import { useTranslations } from 'next-intl'
import { useRouter } from '@/i18n.config'
import { authApi } from '@/shared/api/auth'
import { clearSocialSignupDraft, readSocialSignupDraft } from '@/shared/auth/socialLogin'
import { EMPTY_SIGNUP_EXTRAS, SignupConsentFields, signupExtrasErrorKey, type SignupExtras } from '@/components/auth/SignupConsentFields'
import { SignupCountrySelect } from '@/components/auth/SignupCountrySelect'
import AuthCardLayout from '@/components/auth/AuthCardLayout'
import { RecoveryCodeNotice } from '@/components/auth/RecoveryCodeNotice'
import { deviceTimezone } from '@/shared/time/deviceTimezone'
import { signupConsentBody } from '@/shared/privacy/model'
import { readRememberedInviteCode } from '@/shared/auth/inviteStorage'

export default function SocialSignupPage() {
  const t = useTranslations('auth')
  const tReg = useTranslations('register')
  const router = useRouter()
  const draft = useMemo(() => readSocialSignupDraft(), [])
  const [role, setRole] = useState<'APPLICANT' | 'AGENCY'>('APPLICANT')
  const [countryCode, setCountryCode] = useState('')
  const [companyName, setCompanyName] = useState('')
  const [legalName, setLegalName] = useState('')
  const [extras, setExtras] = useState<SignupExtras>(EMPTY_SIGNUP_EXTRAS)
  const [error, setError] = useState<string | null>(null)
  const [loading, setLoading] = useState(false)
  const [issuedCode, setIssuedCode] = useState<string | null>(null)

  if (!draft) {
    return (
      <AuthCardLayout title={t('socialSignupTitle')}>
        <p className="text-sm text-neutral-600">{t('socialSignupExpired')}</p>
        <button type="button" className="mt-4 text-sm text-violet-700 underline" onClick={() => router.push('/login')}>
          {t('loginTitle')}
        </button>
      </AuthCardLayout>
    )
  }

  if (issuedCode) {
    return <RecoveryCodeNotice recoveryCode={issuedCode} onAcknowledged={() => router.push('/auditions')} />
  }

  return (
    <AuthCardLayout title={t('socialSignupTitle')}>
      <p className="mb-3 text-sm text-neutral-600">{t('socialSignupHint')}</p>
      <p className="mb-3 text-sm">{draft.email}</p>
      {draft.privateRelay ? <p className="mb-3 text-xs text-neutral-500">{t('socialPrivateRelayHint')}</p> : null}
      <div className="mb-3 flex gap-2">
        <button type="button" className={`rounded border px-3 py-1 text-sm ${role === 'APPLICANT' ? 'bg-violet-600 text-white' : ''}`} onClick={() => setRole('APPLICANT')}>{t('applicant')}</button>
        <button type="button" className={`rounded border px-3 py-1 text-sm ${role === 'AGENCY' ? 'bg-violet-600 text-white' : ''}`} onClick={() => setRole('AGENCY')}>{t('business')}</button>
      </div>
      <SignupCountrySelect id="social-country" label={role === 'AGENCY' ? t('agencyCountry') : tReg('country')} value={countryCode} onChange={setCountryCode} />
      {role === 'AGENCY' ? (
        <>
          <input className="mb-2 mt-2 w-full rounded border px-3 py-2 text-sm" placeholder={tReg('companyName')} value={companyName} onChange={(e) => setCompanyName(e.target.value)} />
          <input className="mb-2 w-full rounded border px-3 py-2 text-sm" placeholder={tReg('legalName')} value={legalName} onChange={(e) => setLegalName(e.target.value)} />
        </>
      ) : (
        <SignupConsentFields value={extras} onChange={setExtras} applicant />
      )}
      {role === 'AGENCY' ? <SignupConsentFields value={extras} onChange={setExtras} applicant={false} /> : null}
      {error ? <p className="mt-2 text-sm text-red-600">{error}</p> : null}
      <button
        type="button"
        disabled={loading}
        className="mt-4 w-full rounded-md bg-violet-600 py-2 text-sm font-medium text-white disabled:opacity-60"
        onClick={async () => {
          const extrasError = signupExtrasErrorKey(extras, role === 'APPLICANT')
          if (extrasError) {
            setError(extrasError)
            return
          }
          setLoading(true)
          setError(null)
          try {
            const response = await authApi.socialSignup(draft.signupTicket, {
              email: draft.email,
              password: 'social-signup',
              role,
              name: draft.name ?? undefined,
              countryCode,
              timezone: deviceTimezone(),
              companyName: role === 'AGENCY' ? companyName : undefined,
              legalName: role === 'AGENCY' ? legalName : undefined,
              birthDate: extras.birthDate,
              gender: extras.gender,
              ...signupConsentBody(role === 'AGENCY' ? { ...extras.consents, privacyDisclosure: false } : extras.consents),
              inviteCode: role === 'APPLICANT' ? readRememberedInviteCode() : undefined,
            })
            clearSocialSignupDraft()
            if (response.recoveryCode) setIssuedCode(response.recoveryCode)
            else router.push('/auditions')
          } catch {
            setError(t('registerError'))
          } finally {
            setLoading(false)
          }
        }}
      >
        {loading ? t('processing') : t('completeSocialSignup')}
      </button>
    </AuthCardLayout>
  )
}
