'use client'

import { useMemo, useState } from 'react'
import { useTranslations } from 'next-intl'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { authApi } from '@/shared/api/auth'
import { buildAgencySignupPayload } from '@/shared/auth/buildAgencySignupPayload'
import { parseInviteCode } from '@/shared/audition/points'
import { rememberInviteCode } from '@/shared/auth/inviteStorage'
import { buildApplicantSignupPayload } from '@/shared/auth/buildApplicantSignupPayload'
import { useRouter } from '@/i18n.config'
import { useSearchParams } from 'next/navigation'
import { safeNextPath } from '@/shared/auth/safeNext'
import RoleSelectCard from '@/components/auth/RoleSelectCard'
import { SignupCountrySelect } from '@/components/auth/SignupCountrySelect'
import AuthCardLayout from '@/components/auth/AuthCardLayout'
import SocialLoginButtons from '@/components/auth/SocialLoginButtons'
import { RecoveryCodeNotice } from '@/components/auth/RecoveryCodeNotice'
import { EMPTY_SIGNUP_EXTRAS, SignupConsentFields, signupExtrasErrorKey, type SignupExtras } from '@/components/auth/SignupConsentFields'
import { SIGNUP } from '@/shared/design-tokens'
import { deviceTimezone } from '@/shared/time/deviceTimezone'

type RegisterFormData = {
  email: string
  legalName?: string
  password: string
  confirmPassword: string
  companyName?: string
  businessRegistrationNumber?: string
  representativeName?: string
  contactPhone?: string
  businessCity?: string
  applicantCountry?: string
}
type RegisterRole = 'APPLICANT' | 'AGENCY'

const inputStyle: React.CSSProperties = {
  height: SIGNUP.inputHeightPx,
  width: '100%',
  borderRadius: SIGNUP.inputRadiusPx,
  border: `1px solid ${SIGNUP.inputBorderColor}`,
  padding: `0 ${SIGNUP.inputPaddingPx}px`,
  fontSize: SIGNUP.inputFontSizePx,
  boxSizing: 'border-box',
}

function createRegisterSchema(tAuth: (key: string) => string, tReg: (key: string) => string) {
  return z
    .object({
      email: z.string({ required_error: tAuth('requiredValues') }).min(1, tAuth('requiredValues')).email(tReg('emailInvalid')),
      legalName: z.string().max(200).optional().or(z.literal('')),
      companyName: z.string().max(200).optional().or(z.literal('')),
      businessRegistrationNumber: z.string().max(80).optional().or(z.literal('')),
      representativeName: z.string().max(120).optional().or(z.literal('')),
      contactPhone: z.string().max(40).optional().or(z.literal('')),
      businessCity: z.string().max(120).optional().or(z.literal('')),
      applicantCountry: z.string().max(2).optional().or(z.literal('')),
      password: z
        .string({ required_error: tAuth('requiredValues') })
        .min(1, tAuth('requiredValues'))
        .min(6, tReg('passwordMin6')),
      confirmPassword: z
        .string({ required_error: tAuth('requiredValues') })
        .min(1, tAuth('requiredValues'))
        .min(6, tReg('passwordMin6')),
    })
    .refine((data) => data.password === data.confirmPassword, {
      message: tAuth('passwordMismatch'),
      path: ['confirmPassword'],
    })
}

export default function PcRegisterPage() {
  const router = useRouter()
  const tAuth = useTranslations('auth')
  const tReg = useTranslations('register')
  const tVal = useTranslations('validation')
  const [error, setError] = useState<string | null>(null)
  const [isLoading, setIsLoading] = useState(false)
  const [nickname, setNickname] = useState('')
  const [role, setRole] = useState<RegisterRole>('APPLICANT')
  const [countryCode, setCountryCode] = useState('')
  const [issuedCode, setIssuedCode] = useState<string | null>(null)
  const [issuedIntent, setIssuedIntent] = useState<string | null>(null)
  const [extras, setExtras] = useState<SignupExtras>(EMPTY_SIGNUP_EXTRAS)
  const [guardianNext, setGuardianNext] = useState(false)
  const searchParams = useSearchParams()
  const nextPath = safeNextPath(searchParams?.get('next'))
  rememberInviteCode(searchParams?.get('invite'))
  const tConsent = useTranslations('consent')
  const goHome = (intent: string | null | undefined, needsGuardian: boolean) => {
    if (intent === 'AGENCY') router.push('/my/studio/agency-application')
    else if (needsGuardian) router.push('/my/studio/privacy?guardian=1')
    else if (nextPath) router.push(nextPath)
    else router.push('/auditions')
  }
  const registerSchema = useMemo(() => createRegisterSchema(tAuth, tReg), [tAuth, tReg])

  const { register, handleSubmit, watch, setValue, formState: { errors } } = useForm<RegisterFormData>({
    resolver: zodResolver(registerSchema),
  })

  const onSubmit = async (data: RegisterFormData) => {
    setIsLoading(true)
    setError(null)
    const agencyCountry = countryCode.trim().toUpperCase()
    if (role === 'AGENCY') {
      if (!/^[A-Z]{2}$/.test(agencyCountry)) {
        setError(tAuth('agencyCountry'))
        setIsLoading(false)
        return
      }
      if (!data.companyName?.trim()) {
        setError(tVal('companyNameRequired'))
        setIsLoading(false)
        return
      }
      if (!data.legalName?.trim()) {
        setError(tVal('legalNameRequired'))
        setIsLoading(false)
        return
      }
      if (!data.representativeName?.trim()) {
        setError(tVal('representativeNameRequired'))
        setIsLoading(false)
        return
      }
      if (!data.businessRegistrationNumber?.trim()) {
        setError(tVal('businessRegistrationNumberRequired'))
        setIsLoading(false)
        return
      }
      if (!data.businessCity?.trim()) {
        setError(tVal('cityRequired'))
        setIsLoading(false)
        return
      }
    }
    const applicantCountry = (data.applicantCountry ?? '').trim().toUpperCase()
    if (role === 'APPLICANT' && !/^[A-Z]{2}$/.test(applicantCountry)) {
      setError(tVal('countryRequired'))
      setIsLoading(false)
      return
    }
    const extrasError = signupExtrasErrorKey(extras, role === 'APPLICANT')
    if (extrasError) {
      setError(tConsent(extrasError))
      setIsLoading(false)
      return
    }
    try {
      const res = await authApi.signup(
        role === 'AGENCY'
          ? buildAgencySignupPayload({
              email: data.email,
              password: data.password,
              countryCode: agencyCountry,
              companyName: data.companyName!.trim(),
              legalName: data.legalName!.trim(),
              businessRegistrationNumber: data.businessRegistrationNumber!.trim(),
              representativeName: data.representativeName!.trim(),
              contactPhone: data.contactPhone,
              businessCity: data.businessCity!.trim(),
              consents: { ...extras.consents, privacyDisclosure: false },
            })
          : buildApplicantSignupPayload({
              inviteCode: parseInviteCode(searchParams?.get('invite')),
              email: data.email,
              password: data.password,
              name: data.legalName?.trim() ? data.legalName.trim() : undefined,
              countryCode: applicantCountry,
              nickname: nickname.trim() || undefined,
              timezone: deviceTimezone(),
              birthDate: extras.birthDate,
              gender: extras.gender,
              consents: extras.consents,
            }),
      )
      setGuardianNext(res.guardianRequired === true)
      if (res.recoveryCode) {
        setIssuedIntent(res.signupIntent ?? role)
        setIssuedCode(res.recoveryCode)
        return
      }
      goHome(res.signupIntent, res.guardianRequired === true)
    } catch (err: unknown) {
      const ax = err as { response?: { status?: number; data?: { message?: string } } }
      if (!ax.response) setError(tAuth('serverUnreachable'))
      else if (ax.response.status === 400) setError(tAuth('requiredValues'))
      else if (ax.response.status === 409) setError(tAuth('emailTaken'))
      else setError(ax.response?.data?.message || tAuth('registerError'))
    } finally {
      setIsLoading(false)
    }
  }

  if (issuedCode) {
    return (
      <AuthCardLayout title={tAuth('recoveryCode')}>
        <RecoveryCodeNotice
          recoveryCode={issuedCode}
          onAcknowledged={() => goHome(issuedIntent, guardianNext)}
        />
      </AuthCardLayout>
    )
  }

  return (
    <AuthCardLayout title={tAuth('registerTitle')}>
      <SocialLoginButtons nextPath={nextPath} />
      {error && (
        <div style={{ marginBottom: 16, padding: '8px 12px', borderRadius: 8, border: '1px solid #fecaca', background: '#fef2f2', fontSize: 14, color: '#b91c1c' }}>
          {error}
        </div>
      )}

      <form onSubmit={handleSubmit(onSubmit)}>
        <RoleSelectCard value={role} onChange={setRole} />
        {role === 'AGENCY' ? (
          <>
            <Field id="agency-country" label={tAuth('agencyCountry')}>
              <SignupCountrySelect id="agency-country" label={tAuth('agencyCountry')} value={countryCode} onChange={setCountryCode} />
            </Field>
            <Field id="companyName" label={`${tReg('companyName')} *`} error={errors.companyName?.message}>
              <input id="companyName" type="text" {...register('companyName')} placeholder={tReg('companyName')} style={inputStyle} />
            </Field>
            <Field id="legalName" label={`${tReg('legalName')} *`} error={errors.legalName?.message}>
              <input id="legalName" type="text" {...register('legalName')} placeholder={tReg('legalNameOfficial')} style={inputStyle} />
            </Field>
            <Field id="representativeName" label={`${tReg('representativeName')} *`} error={errors.representativeName?.message}>
              <input id="representativeName" type="text" {...register('representativeName')} placeholder={tReg('representativeName')} style={inputStyle} />
            </Field>
            <Field id="businessRegistrationNumber" label={`${tReg('businessRegistrationNumber')} *`} error={errors.businessRegistrationNumber?.message}>
              <input id="businessRegistrationNumber" type="text" {...register('businessRegistrationNumber')} placeholder={tReg('businessRegistrationNumber')} style={inputStyle} />
            </Field>
            <Field id="businessCity" label={`${tReg('enterCity')} *`} error={errors.businessCity?.message}>
              <input id="businessCity" type="text" {...register('businessCity')} placeholder={tReg('enterCity')} style={inputStyle} />
            </Field>
            <Field id="contactPhone" label={tReg('contactPhone')} error={errors.contactPhone?.message}>
              <input id="contactPhone" type="tel" {...register('contactPhone')} placeholder={tReg('phoneOptional')} style={inputStyle} />
            </Field>
          </>
        ) : (
          <>
            <Field id="legalName" label={tAuth('legalNameOptional')} error={errors.legalName?.message}>
              <input id="legalName" type="text" {...register('legalName')} placeholder={tAuth('legalNamePlaceholder')} style={inputStyle} />
            </Field>
            <Field id="applicant-country" label={`${tReg('country')} *`}>
              <SignupCountrySelect id="applicant-country" name="applicantCountry" label={tReg('country')} value={watch('applicantCountry') || ''} onChange={(code) => setValue('applicantCountry', code, { shouldValidate: true, shouldDirty: true })} />
            </Field>
          </>
        )}
        {role === 'APPLICANT' ? (
          <Field id="nickname" label={tAuth('nickname')}>
            <input id="nickname" name="nickname" autoComplete="nickname" maxLength={20} value={nickname} onChange={(e) => setNickname(e.target.value)} placeholder={tReg('nicknamePlaceholder')} style={inputStyle} />
          </Field>
        ) : null}
        <Field id="email" label={tAuth('email')} error={errors.email?.message}>
          <input id="email" type="email" autoComplete="email" {...register('email')} placeholder="your@email.com" style={inputStyle} />
        </Field>
        <Field id="password" label={tAuth('password')} error={errors.password?.message}>
          <input id="password" type="password" autoComplete="new-password" {...register('password')} placeholder={tReg('passwordMin6')} style={inputStyle} />
        </Field>
        <Field id="confirmPassword" label={tAuth('confirmPassword')} error={errors.confirmPassword?.message}>
          <input id="confirmPassword" type="password" autoComplete="new-password" {...register('confirmPassword')} placeholder={tAuth('confirmPasswordPlaceholder')} style={inputStyle} />
        </Field>

        <SignupConsentFields value={extras} onChange={setExtras} applicant={role === 'APPLICANT'} />

        <button
          type="submit"
          disabled={isLoading}
          className="min-h-11 w-full whitespace-normal break-words"
          style={{
            height: 44,
            borderRadius: 8,
            background: 'linear-gradient(90deg, #7c3aed, #ec4899)',
            color: 'white',
            fontSize: 14,
            fontWeight: 500,
            border: 'none',
            cursor: isLoading ? 'not-allowed' : 'pointer',
            opacity: isLoading ? 0.7 : 1,
          }}
        >
          {isLoading ? tAuth('processing') : tReg('submit')}
        </button>
      </form>

    </AuthCardLayout>
  )
}

function Field({
  id,
  label,
  error,
  children,
}: {
  id: string
  label: string
  error?: string
  children: React.ReactNode
}) {
  return (
    <div style={{ marginBottom: 16 }}>
      <label htmlFor={id} style={{ display: 'block', fontSize: 14, fontWeight: 500, marginBottom: 4 }}>
        {label}
      </label>
      {children}
      {error ? <p style={{ marginTop: 4, fontSize: 12, color: '#b91c1c' }}>{error}</p> : null}
    </div>
  )
}
