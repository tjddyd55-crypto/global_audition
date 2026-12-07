'use client'

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useEffect, useState } from 'react'
import { isAxiosError } from 'axios'
import { superAdminApi, type TranslationQuotaPolicyPatch } from '@/shared/api/superAdmin'
import { formatCount } from '@/shared/money/currency'

function errorMessage(err: unknown): string {
  if (isAxiosError(err)) {
    const data = err.response?.data as { message?: string } | undefined
    return data?.message ?? err.message
  }
  return '요청 실패'
}

export default function TranslationSettingsPage() {
  const qc = useQueryClient()
  const settings = useQuery({
    queryKey: ['superAdmin', 'translation-settings'],
    queryFn: () => superAdminApi.getTranslationSettings(),
  })
  const usage = useQuery({
    queryKey: ['superAdmin', 'translation-usage'],
    queryFn: () => superAdminApi.translationUsage(),
  })
  const policy = useQuery({
    queryKey: ['superAdmin', 'translation-policy'],
    queryFn: () => superAdminApi.translationPolicy(),
  })
  const errors = useQuery({
    queryKey: ['superAdmin', 'translation-errors'],
    queryFn: () => superAdminApi.translationErrors(),
  })
  const queue = useQuery({
    queryKey: ['superAdmin', 'translation-queue'],
    queryFn: () => superAdminApi.translationQueue(),
    refetchInterval: 15000,
  })
  const retryFailed = useMutation({
    mutationFn: () => superAdminApi.retryFailedTranslations(),
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: ['superAdmin', 'translation-queue'] })
    },
  })
  const [activeProvider, setActiveProvider] = useState('GOOGLE_CLOUD_TRANSLATION')
  const [endpointUrl, setEndpointUrl] = useState('')
  const [model, setModel] = useState('')
  const [apiKey, setApiKey] = useState('')
  const [googleProjectId, setGoogleProjectId] = useState('')
  const [googleLocation, setGoogleLocation] = useState('global')
  const [googleModel, setGoogleModel] = useState('general/nmt')
  const [googleCredentials, setGoogleCredentials] = useState('')
  const [googleCost, setGoogleCost] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [probe, setProbe] = useState<string | null>(null)
  const [quotaError, setQuotaError] = useState<string | null>(null)
  const [autoTranslationEnabled, setAutoTranslationEnabled] = useState(true)
  const [globalDailyChars, setGlobalDailyChars] = useState('0')
  const [globalMonthlyChars, setGlobalMonthlyChars] = useState('0')
  const [userDailyChars, setUserDailyChars] = useState('0')
  const [userMonthlyChars, setUserMonthlyChars] = useState('0')
  const [agencyDailyChars, setAgencyDailyChars] = useState('0')
  const [agencyMonthlyChars, setAgencyMonthlyChars] = useState('0')
  const [forceCooldownSec, setForceCooldownSec] = useState('0')
  const [forceMaxPerDay, setForceMaxPerDay] = useState('0')
  const [agencyForceMaxPerDay, setAgencyForceMaxPerDay] = useState('0')

  useEffect(() => {
    if (!settings.data) return
    setActiveProvider(settings.data.activeProvider ?? 'GOOGLE_CLOUD_TRANSLATION')
    setEndpointUrl(settings.data.endpointUrl ?? '')
    setModel(settings.data.model ?? '')
    setGoogleProjectId(settings.data.googleProjectId ?? '')
    setGoogleLocation(settings.data.googleLocation ?? 'global')
    setGoogleModel(settings.data.googleModel ?? 'general/nmt')
  }, [settings.data])

  useEffect(() => {
    if (!policy.data) return
    setAutoTranslationEnabled(policy.data.autoTranslationEnabled)
    setGlobalDailyChars(String(policy.data.adminGlobalDailyBilledCharacters))
    setGlobalMonthlyChars(String(policy.data.adminGlobalMonthlyBilledCharacters))
    setUserDailyChars(String(policy.data.adminUserDailyBilledCharacters))
    setUserMonthlyChars(String(policy.data.adminUserMonthlyBilledCharacters))
    setAgencyDailyChars(String(policy.data.adminAgencyDailyBilledCharacters))
    setAgencyMonthlyChars(String(policy.data.adminAgencyMonthlyBilledCharacters))
    setForceCooldownSec(String(policy.data.adminAuditionForceCooldownSeconds))
    setForceMaxPerDay(String(policy.data.adminAuditionForceMaxPerDay))
    setAgencyForceMaxPerDay(String(policy.data.adminAgencyForceMaxPerDay))
  }, [policy.data])

  const saveQuota = useMutation({
    mutationFn: () => {
      const body: TranslationQuotaPolicyPatch = {
        autoTranslationEnabled,
        globalDailyBilledCharacters: Number(globalDailyChars),
        globalMonthlyBilledCharacters: Number(globalMonthlyChars),
        userDailyBilledCharacters: Number(userDailyChars),
        userMonthlyBilledCharacters: Number(userMonthlyChars),
        agencyDailyBilledCharacters: Number(agencyDailyChars),
        agencyMonthlyBilledCharacters: Number(agencyMonthlyChars),
        auditionForceCooldownSeconds: Number(forceCooldownSec),
        auditionForceMaxPerDay: Number(forceMaxPerDay),
        agencyForceMaxPerDay: Number(agencyForceMaxPerDay),
      }
      return superAdminApi.patchTranslationQuotaPolicy(body)
    },
    onSuccess: async () => {
      setQuotaError(null)
      await qc.invalidateQueries({ queryKey: ['superAdmin', 'translation-policy'] })
    },
    onError: (err) => setQuotaError(errorMessage(err)),
  })

  const save = useMutation({
    mutationFn: () =>
      superAdminApi.patchTranslationSettings({
        activeProvider,
        endpointUrl,
        model,
        apiKey: apiKey.trim() ? apiKey.trim() : undefined,
        googleProjectId,
        googleLocation,
        googleModel,
        googleCredentialsJson: googleCredentials.trim() ? googleCredentials.trim() : undefined,
        googleCostMicroUsdPerMillion: googleCost.trim() ? Number(googleCost) : undefined,
      }),
    onSuccess: async () => {
      setApiKey('')
      setGoogleCredentials('')
      setGoogleCost('')
      setError(null)
      await qc.invalidateQueries({ queryKey: ['superAdmin', 'translation-settings'] })
    },
    onError: (err) => setError(errorMessage(err)),
  })

  const connection = useMutation({
    mutationFn: () => superAdminApi.testGoogleTranslation(),
    onSuccess: (data) => {
      setProbe(
        data.calledProvider
          ? `연결 시험 ${data.state}${data.errorCode ? ` (${data.errorCode})` : ''}`
          : '자격 증명이 없어 공급자를 호출하지 않았습니다.',
      )
    },
    onError: (err) => setProbe(errorMessage(err)),
  })

  const languages = useMutation({
    mutationFn: () => superAdminApi.googleTranslationLanguages(),
    onSuccess: (data) => {
      if (!data.calledProvider) {
        setProbe('자격 증명이 없어 언어 목록을 조회하지 않았습니다.')
        return
      }
      setProbe(
        `언어 조회 ${data.state}. ko ${data.koreanSupported ? '지원' : '없음'}, en ${
          data.englishSupported ? '지원' : '없음'
        }, mn ${data.mongolianSupported ? '지원' : '없음'}, km ${data.khmerSupported ? '지원' : '없음'}, uz ${
          data.uzbekSupported ? '지원' : '없음'
        }.`,
      )
    },
    onError: (err) => setProbe(errorMessage(err)),
  })

  return (
    <div className="max-w-xl">
      <h1 className="mb-2 text-xl font-semibold">번역 공급자</h1>
      <p className="mb-4 text-sm text-gray-600">
        기본 공급자는 Google Cloud Translation Advanced v3 입니다. 서비스 계정 JSON 은 서버에만 암호화해 저장하고
        응답에 다시 보내지 않습니다. 인증은 OAuth2 액세스 토큰이며 API 키가 아닙니다. 필요한 IAM 역할은
        roles/cloudtranslate.user 입니다. 프로젝트와 리전은 여기에 저장한 값을 쓰고, 모델이 비어 있으면 general/nmt 를
        호출합니다. OpenAI 호환 설정은 보조 공급자로 유지됩니다. 키가 없으면 실제 호출은 하지 않습니다.
      </p>
      <p className="mb-4 text-sm text-gray-600">
        문자 비용은 추정치입니다. 적용 단가 {settings.data?.effectiveGoogleMicroUsdPerMillion ?? '-'} micro-USD /
        1,000,000자. 공식 NMT 리스트 가격은 cloud.google.com/translate/pricing 이며, 월 500,000자 크레딧은 이 화면의
        합계에서 빼지 않습니다.
      </p>
      <p className="mb-4 text-sm">
        활성 상태: {settings.data?.state ?? '-'} / Google {settings.data?.googleState ?? '-'} / OpenAI{' '}
        {settings.data?.openAiState ?? '-'}
      </p>
      <label className="mb-3 block text-sm">
        활성 공급자
        <select
          className="mt-1 w-full rounded border px-3 py-2"
          value={activeProvider}
          onChange={(e) => setActiveProvider(e.target.value)}
        >
          <option value="GOOGLE_CLOUD_TRANSLATION">Google Cloud Translation</option>
          <option value="OPENAI_COMPATIBLE">OpenAI 호환</option>
        </select>
      </label>
      <h2 className="mb-2 mt-6 text-base font-semibold">Google</h2>
      <label className="mb-3 block text-sm">
        프로젝트 ID
        <input className="mt-1 w-full rounded border px-3 py-2" value={googleProjectId} onChange={(e) => setGoogleProjectId(e.target.value)} />
      </label>
      <label className="mb-3 block text-sm">
        리전
        <input className="mt-1 w-full rounded border px-3 py-2" value={googleLocation} onChange={(e) => setGoogleLocation(e.target.value)} />
      </label>
      <label className="mb-3 block text-sm">
        모델
        <input className="mt-1 w-full rounded border px-3 py-2" value={googleModel} onChange={(e) => setGoogleModel(e.target.value)} />
      </label>
      <label className="mb-3 block text-sm">
        서비스 계정 JSON {settings.data?.googleCredentialsConfigured ? '(저장됨, 다시 붙여 넣으면 교체)' : '(없음)'}
        <textarea
          className="mt-1 w-full rounded border px-3 py-2 font-mono text-xs"
          rows={4}
          autoComplete="off"
          value={googleCredentials}
          onChange={(e) => setGoogleCredentials(e.target.value)}
        />
      </label>
      <label className="mb-3 block text-sm">
        문자 단가 재정의 (micro-USD / 백만 자, 비우면 유지)
        <input className="mt-1 w-full rounded border px-3 py-2" value={googleCost} onChange={(e) => setGoogleCost(e.target.value)} />
      </label>
      <div className="mb-6 flex gap-2">
        <button
          type="button"
          className="rounded border px-3 py-2 text-sm"
          disabled={connection.isPending}
          onClick={() => connection.mutate()}
        >
          연결 시험
        </button>
        <button
          type="button"
          className="rounded border px-3 py-2 text-sm"
          disabled={languages.isPending}
          onClick={() => languages.mutate()}
        >
          지원 언어
        </button>
      </div>
      {probe ? <p className="mb-4 text-sm text-gray-700">{probe}</p> : null}
      <h2 className="mb-2 text-base font-semibold">OpenAI 호환</h2>
      <label className="mb-3 block text-sm">
        엔드포인트 (https)
        <input className="mt-1 w-full rounded border px-3 py-2" value={endpointUrl} onChange={(e) => setEndpointUrl(e.target.value)} />
      </label>
      <label className="mb-3 block text-sm">
        모델
        <input className="mt-1 w-full rounded border px-3 py-2" value={model} onChange={(e) => setModel(e.target.value)} />
      </label>
      <label className="mb-3 block text-sm">
        API 키 {settings.data?.apiKeyConfigured ? '(저장됨, 다시 입력하면 교체)' : '(없음)'}
        <input
          type="password"
          autoComplete="off"
          className="mt-1 w-full rounded border px-3 py-2"
          value={apiKey}
          onChange={(e) => setApiKey(e.target.value)}
        />
      </label>
      <h2 className="mb-2 mt-6 text-base font-semibold">운영 언어</h2>
      <p className="mb-4 text-sm text-gray-600" data-testid="translation-policy-locales">
        {policy.data
          ? `공개 UI ${policy.data.viewingDefault} (${policy.data.publicSelector.join(', ')}), 기획사 ${policy.data.agencyUiLocale}, 슈퍼관리자 ${policy.data.superAdminUiLocale}. 자동 번역 대상 ${policy.data.activeTranslationTargets.join(', ')} (${policy.data.autoTranslationTargetCount}개). env 월 비용 상한 ${policy.data.globalMonthlyCostMicroUsd} micro-USD.`
          : '정책을 불러오는 중'}
      </p>
      <h2 className="mb-2 text-base font-semibold">번역 할당량 정책</h2>
      <p className="mb-2 text-sm text-gray-600">
        저장 값은 DB 단일 출처이며, 실제 집행은 min(관리자 값, Railway env 상한)입니다. 0은 무제한(개발). 운영에서는 전역 일·월 문자 0 저장 불가.
      </p>
      <p className="mb-4 text-sm text-gray-600" data-testid="translation-prod-targets">
        운영 목표(월 번역 예산 $50): 전역 월 2,500,000자 · 전역 일 80,000자 · 강제 재번역 쿨다운 600초(10분) · 오디션당 일 3회. Railway env
        상한·슈퍼관리자 저장값·문서(PRODUCTION_READINESS)를 동일하게 맞춘다.
      </p>
      {policy.data ? (
        <div className="mb-4 rounded border border-gray-200 p-3 text-sm" data-testid="translation-policy">
          <p className="mb-2">
            사용량({policy.data.usageMonth}): 일 {formatCount(policy.data.usageDailyBilledCharacters)}자 / 월{' '}
            {formatCount(policy.data.usageMonthlyBilledCharacters)}자 · 추정 {policy.data.estimatedCostMicroUsd}{' '}
            micro-USD
            {policy.data.remainingDailyCharacters != null
              ? ` · 일 잔여 ${formatCount(policy.data.remainingDailyCharacters)}자`
              : ''}
            {policy.data.remainingMonthlyCharacters != null
              ? ` · 월 잔여 ${formatCount(policy.data.remainingMonthlyCharacters)}자`
              : ''}
            {policy.data.overDailyLimit ? ' · 일 한도 초과' : ''}
            {policy.data.overMonthlyLimit ? ' · 월 한도 초과' : ''}
          </p>
          <label className="mb-3 flex items-center gap-2">
            <input
              type="checkbox"
              checked={autoTranslationEnabled}
              onChange={(e) => setAutoTranslationEnabled(e.target.checked)}
            />
            자동 번역 활성화 (env에서 큐가 꺼져 있으면 실제로는 비활성)
          </label>
          <div className="grid gap-2 sm:grid-cols-2">
            <QuotaField
              label="전역 일 문자"
              value={globalDailyChars}
              onChange={setGlobalDailyChars}
              ceiling={policy.data.ceilingGlobalDailyBilledCharacters}
              effective={policy.data.effectiveGlobalDailyBilledCharacters}
            />
            <QuotaField
              label="전역 월 문자"
              value={globalMonthlyChars}
              onChange={setGlobalMonthlyChars}
              ceiling={policy.data.ceilingGlobalMonthlyBilledCharacters}
              effective={policy.data.effectiveGlobalMonthlyBilledCharacters}
            />
            <QuotaField
              label="사용자 일 문자"
              value={userDailyChars}
              onChange={setUserDailyChars}
              ceiling={policy.data.ceilingUserDailyBilledCharacters}
              effective={policy.data.effectiveUserDailyBilledCharacters}
            />
            <QuotaField
              label="사용자 월 문자"
              value={userMonthlyChars}
              onChange={setUserMonthlyChars}
              ceiling={policy.data.ceilingUserMonthlyBilledCharacters}
              effective={policy.data.effectiveUserMonthlyBilledCharacters}
            />
            <QuotaField
              label="기획사 일 문자"
              value={agencyDailyChars}
              onChange={setAgencyDailyChars}
              ceiling={policy.data.ceilingAgencyDailyBilledCharacters}
              effective={policy.data.effectiveAgencyDailyBilledCharacters}
            />
            <QuotaField
              label="기획사 월 문자"
              value={agencyMonthlyChars}
              onChange={setAgencyMonthlyChars}
              ceiling={policy.data.ceilingAgencyMonthlyBilledCharacters}
              effective={policy.data.effectiveAgencyMonthlyBilledCharacters}
            />
            <QuotaField
              label="오디션 force 쿨다운(초)"
              value={forceCooldownSec}
              onChange={setForceCooldownSec}
              ceiling={policy.data.ceilingAuditionForceCooldownSeconds}
              effective={policy.data.effectiveAuditionForceCooldownSeconds}
            />
            <QuotaField
              label="오디션 일 force 최대"
              value={forceMaxPerDay}
              onChange={setForceMaxPerDay}
              ceiling={policy.data.ceilingAuditionForceMaxPerDay}
              effective={policy.data.effectiveAuditionForceMaxPerDay}
            />
            <QuotaField
              label="기획사 일 force 최대"
              value={agencyForceMaxPerDay}
              onChange={setAgencyForceMaxPerDay}
              ceiling={policy.data.ceilingAgencyForceMaxPerDay}
              effective={policy.data.effectiveAgencyForceMaxPerDay}
            />
          </div>
          {quotaError ? <p className="mt-2 text-red-700">{quotaError}</p> : null}
          <button
            type="button"
            className="mt-3 rounded border border-gray-800 px-3 py-1 disabled:opacity-50"
            disabled={saveQuota.isPending}
            onClick={() => saveQuota.mutate()}
            data-testid="translation-quota-save"
          >
            할당량 저장
          </button>
        </div>
      ) : (
        <p className="mb-4 text-sm text-gray-600">할당량 정책을 불러오는 중</p>
      )}
      <h2 className="mb-2 text-base font-semibold">번역 큐</h2>
      <div className="mb-4 text-sm text-gray-700" data-testid="translation-queue">
        {queue.data ? (
          <>
            <p>
              상태별:{' '}
              {Object.entries(queue.data.byStatus)
                .map(([status, n]) => `${status} ${n}건`)
                .join(', ') || '작업 없음'}
            </p>
            <p>
              대기(미뤄짐) {queue.data.deferredPending}건
              {Object.keys(queue.data.deferredBy).length > 0
                ? ` (${Object.entries(queue.data.deferredBy)
                    .map(([code, n]) => `${code} ${n}`)
                    .join(', ')})`
                : ''}
              {queue.data.oldestActiveCreatedAt ? `, 가장 오래된 활성 작업 ${queue.data.oldestActiveCreatedAt}` : ''}
            </p>
            <ul className="mt-1">
              {queue.data.recentFailed.map((row) => (
                <li key={row.id}>
                  실패: {row.contentType} / {row.locale} / {row.errorCode ?? '-'} ({row.attemptCount}/{row.maxAttempts}회)
                </li>
              ))}
            </ul>
            <button
              type="button"
              className="mt-2 rounded border border-gray-400 px-3 py-1 text-sm disabled:opacity-50"
              disabled={retryFailed.isPending || queue.data.recentFailed.length === 0}
              onClick={() => retryFailed.mutate()}
              data-testid="translation-retry-failed"
            >
              실패 작업 다시 시도
            </button>
            {retryFailed.data ? <span className="ml-2">{retryFailed.data.requeued}건 다시 대기열에 넣음</span> : null}
          </>
        ) : (
          '큐 상태를 불러오는 중'
        )}
      </div>
      <h2 className="mb-2 text-base font-semibold">오류</h2>
      <ul className="mb-4 text-sm text-gray-700" data-testid="translation-errors">
        {(errors.data ?? []).length === 0 ? <li>실패한 시도가 없습니다.</li> : null}
        {(errors.data ?? []).map((row) => (
          <li key={`${row.contentType}-${row.locale}-${row.startedAt ?? row.status}`}>
            {row.contentType} / {row.locale} / {row.status} / {row.errorCode ?? '-'}
          </li>
        ))}
      </ul>
      <h2 className="mb-2 mt-6 text-base font-semibold">이번 달 시도</h2>
      <p className="mb-4 text-sm text-gray-600">
        {usage.data
          ? `${usage.data.month} 시도 ${usage.data.attempts}건, 청구 문자 ${usage.data.billedCharacters}, 추정 ${usage.data.estimatedCostMicroUsd} micro-USD`
          : '사용량 불러오는 중'}
      </p>
      {error ? <p className="mb-3 text-sm text-red-700">{error}</p> : null}
      <button
        type="button"
        className="rounded bg-black px-4 py-2 text-white disabled:opacity-50"
        disabled={save.isPending}
        onClick={() => save.mutate()}
      >
        저장
      </button>
    </div>
  )
}

function QuotaField({
  label,
  value,
  onChange,
  ceiling,
  effective,
}: {
  label: string
  value: string
  onChange: (v: string) => void
  ceiling: number
  effective: number
}) {
  return (
    <label className="block text-sm">
      {label}
      <input
        type="number"
        min={0}
        className="mt-1 w-full rounded border px-2 py-1"
        value={value}
        onChange={(e) => onChange(e.target.value)}
      />
      <span className="text-xs text-gray-500">
        env 상한 {ceiling > 0 ? formatCount(ceiling) : '무제한(0)'} · 적용 {effective > 0 ? formatCount(effective) : '무제한(0)'}
      </span>
    </label>
  )
}
