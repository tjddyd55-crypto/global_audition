'use client'

import { useEffect, useMemo, useRef, useState, type FormEvent, type CSSProperties } from 'react'
import { useQuery } from '@tanstack/react-query'
import { toast } from 'sonner'
import { SIGNUP, HERO, AUDITION_DETAIL } from '@/shared/design-tokens'
import {
  buildAuditionImagesPayload,
  EMPTY_AUDITION_FORM_IMAGES,
  type AuditionDto,
  type AuditionFormImages,
  type AuditionStatus,
  type CreateAuditionPayload,
} from '@/shared/types/audition'
import { auditionApi } from '@/shared/api/auditions'
import { fetchTagCatalog } from '@/shared/api/tags'
import { bindCatalogTranslator, mapDisplayError } from '@/shared/i18n/mapDisplayError'
import { isoToDatetimeLocalValue } from '@/shared/audition/datetimeLocal'
import { isBlankOrValidYoutubeUrl } from '@/shared/audition/youtubeEmbed'
import { AuditionEditorPreview } from '@/components/audition/AuditionEditorPreview'
import { SingleImageUploadField } from '@/components/audition/AuditionEditorImageUpload'
import { ImageUploader } from '@/components/common/ImageUploader'
import { editorStatusMessageKey } from '@/shared/audition/auditionEditorCopy'
import { normalizeCustomTagNamesForPayload } from '@/shared/audition/auditionTags'
import { auditionEditSource } from '@/shared/audition/auditionEditSource'
import { AuditionTranslationPanel } from '@/components/audition/AuditionTranslationPanel'
import { AuditionVotingRoundsField, type VotingRoundsValue } from '@/components/audition/AuditionVotingRoundsField'
import { AuditionProcessModeField, normalizeProcessMode, type ProcessMode } from '@/components/audition/AuditionProcessModeField'
import { initialVotingForm, normalizeRounds } from '@/shared/audition/votingRounds'
import {
  AUDITION_TARGET_COUNTRIES,
  CONTENT_AUTHORING_LOCALES,
  authoringLocaleOrFallback,
  normalizeTargetCountry,
} from '@/shared/audition/audience'
import { useTranslations } from 'next-intl'
import { RECRUIT_FIELD_CODES, toRecruitFieldCode } from '@/shared/audition/recruitFields'
import { Link } from '@/i18n.config'
import { PostingBranchField, usePostingBranchChoice } from '@/components/audition/PostingBranchField'
import { defaultAgencyNameFromBranch, postingBranchIdForPayload, postingBranchPublishBlock } from '@/shared/audition/postingBranchChoice'
import type { PostingBranchFieldState } from '@/shared/audition/postingBranchChoice'

function staleBranchSaveError(
  t: (key: string, values?: Record<string, string>) => string,
  state: Extract<PostingBranchFieldState, { kind: 'stale' }>,
): string {
  if (state.choices.length > 0) return t('postingBranchRequired')
  const country = state.saved.countryCode.trim()
  const name = state.saved.displayName.trim()
  if (!country || !name) return t('postingBranchUnusableUnknown')
  return t('postingBranchUnusable', { name, country })
}

function trimNonEmpty(lines: string[] | undefined): string[] {
  return (lines ?? []).map((s) => (s ?? '').trim()).filter((s) => s.length > 0)
}

function defaultDatetimeLocalStart(): string {
  return isoToDatetimeLocalValue(new Date().toISOString())
}

function defaultDatetimeLocalEnd(): string {
  return isoToDatetimeLocalValue(new Date(Date.now() + 30 * 86400000).toISOString())
}

function RecruitFieldPicker({ values, onChange }: { values: string[]; onChange: (next: string[]) => void }) {
  const tEditor = useTranslations('editor')
  const tRecruit = useTranslations('recruitField')
  const codes = new Set<string>()
  const others: string[] = []
  for (const v of values) {
    const c = toRecruitFieldCode(v)
    if (c) codes.add(c)
    else others.push(v)
  }
  const emit = (nextCodes: Set<string>, nextOthers: string[]) =>
    onChange([...RECRUIT_FIELD_CODES.filter((c) => nextCodes.has(c)), ...nextOthers])
  const toggle = (c: string) => {
    const n = new Set(codes)
    if (n.has(c)) n.delete(c)
    else n.add(c)
    emit(n, others)
  }
  return (
    <div style={{ marginBottom: 16 }}>
      <div style={{ fontWeight: 600, marginBottom: 8 }}>{tEditor('recruitFields')}</div>
      <div style={{ display: 'flex', flexWrap: 'wrap', gap: 8, marginBottom: 8 }} data-testid="recruit-field-codes">
        {RECRUIT_FIELD_CODES.map((c) => {
          const on = codes.has(c)
          return (
            <button
              key={c}
              type="button"
              aria-pressed={on}
              data-testid={`recruit-field-${c}`}
              onClick={() => toggle(c)}
              style={{
                padding: '6px 12px',
                borderRadius: 999,
                border: on ? `1px solid ${HERO.primaryGradientStart}` : `1px solid ${SIGNUP.inputBorderColor}`,
                background: on ? HERO.gradientStart : '#fff',
                color: on ? HERO.primaryGradientStart : '#374151',
                fontSize: 13,
              }}
            >
              {tRecruit(c)}
            </button>
          )
        })}
      </div>
      <StringListEditor label={tEditor('recruitFieldsOther')} values={others} onChange={(o) => emit(codes, o)} />
    </div>
  )
}

function StringListEditor({
  label,
  hideLabel = false,
  values,
  onChange,
}: {
  label: string
  /** 섹션 제목과 같은 글자일 때 라벨 줄을 숨긴다(스크린리더용 이름은 유지). */
  hideLabel?: boolean
  values: string[]
  onChange: (next: string[]) => void
}) {
  const t = useTranslations('editor')
  const list = values.length > 0 ? values : ['']
  const add = () => onChange([...list, ''])
  const setAt = (i: number, v: string) => {
    const next = [...list]
    next[i] = v ?? ''
    onChange(next)
  }
  const remove = (i: number) => {
    const next = list.filter((_, j) => j !== i)
    onChange(next.length > 0 ? next : [])
  }
  return (
    <div style={{ marginBottom: AUDITION_DETAIL.mainGridGapPx }}>
      <div
        style={{
          display: 'flex',
          justifyContent: 'space-between',
          alignItems: 'center',
          marginBottom: hideLabel ? 0 : AUDITION_DETAIL.galleryGapPx,
        }}
      >
        <label className={hideLabel ? 'sr-only' : undefined} style={{ fontSize: AUDITION_DETAIL.bodyFontPx, fontWeight: 600 }}>{label}</label>
      </div>
      {list.map((v, i) => (
        <div
          key={`${label}-row-${i}`}
          style={{ display: 'flex', alignItems: 'center', gap: AUDITION_DETAIL.galleryGapPx, marginBottom: AUDITION_DETAIL.galleryGapPx }}
        >
          <input
            value={v}
            onChange={(e) => setAt(i, e.target.value)}
            aria-label={`${label} ${i + 1}`}
            style={{
              flex: 1,
              minWidth: 0,
              height: SIGNUP.inputHeightPx,
              borderRadius: SIGNUP.inputRadiusPx,
              border: `1px solid ${SIGNUP.inputBorderColor}`,
              padding: `0 ${SIGNUP.inputPaddingPx}px`,
              fontSize: SIGNUP.inputFontSizePx,
            }}
          />
          {/* 행 삭제: 입력칸과 같은 줄·같은 높이의 아이콘 버튼(터치 영역 44px 이상). 글자 버튼은 좁은 화면에서 세로로 접혔다. */}
          <button
            type="button"
            onClick={() => remove(i)}
            aria-label={`${t('deleteItem')}: ${label} ${i + 1}`}
            title={t('deleteItem')}
            style={{
              flexShrink: 0,
              width: Math.max(44, SIGNUP.inputHeightPx),
              height: Math.max(44, SIGNUP.inputHeightPx),
              display: 'inline-flex',
              alignItems: 'center',
              justifyContent: 'center',
              border: `1px solid ${SIGNUP.inputBorderColor}`,
              borderRadius: SIGNUP.inputRadiusPx,
              background: '#fff',
              color: '#6b7280',
              cursor: 'pointer',
            }}
          >
            <svg aria-hidden width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
              <path d="M3 6h18" />
              <path d="M8 6V4h8v2" />
              <path d="M19 6l-1 14H6L5 6" />
            </svg>
          </button>
        </div>
      ))}
      {/* 항목 추가: 목록 아래 전체 폭 보조(outline) 버튼. */}
      <button
        type="button"
        onClick={add}
        style={{
          width: '100%',
          minHeight: 44,
          borderRadius: SIGNUP.inputRadiusPx,
          border: `1px dashed ${HERO.primaryGradientStart}`,
          background: HERO.gradientStart,
          color: HERO.primaryGradientStart,
          fontSize: AUDITION_DETAIL.bodyFontPx,
          fontWeight: 600,
          cursor: 'pointer',
        }}
      >
        {t('addItem')}
      </button>
    </div>
  )
}

const inputStyle: React.CSSProperties = {
  width: '100%',
  height: SIGNUP.inputHeightPx,
  borderRadius: SIGNUP.inputRadiusPx,
  border: `1px solid ${SIGNUP.inputBorderColor}`,
  padding: `0 ${SIGNUP.inputPaddingPx}px`,
  fontSize: SIGNUP.inputFontSizePx,
  boxSizing: 'border-box',
}

const textareaStyle: React.CSSProperties = {
  ...inputStyle,
  height: 120,
  paddingTop: 10,
  paddingBottom: 10,
  resize: 'vertical' as const,
}

function applyInitial(a: AuditionDto) {
  const im = a.images
  const source = auditionEditSource(a)
  const images: AuditionFormImages = {
    original: im?.original ?? '',
    medium: im?.medium ?? '',
    thumb: im?.thumb ?? '',
  }
  return {
    title: source.title ?? '',
    description: source.description ?? '',
    status: (a.status as AuditionStatus) || 'DRAFT',
    images,
    videoUrl: a.videoUrl ?? '',
    galleryImages: [...(a.galleryImages ?? [])],
    agencyName: source.agencyName ?? '',
    agencyLogo: a.agencyLogo ?? '',
    recruitFields: (source.recruitFields ?? []).map((v) => toRecruitFieldCode(v) ?? v),
    qualifications: [...(source.qualifications ?? [])],
    schedules: [...(source.schedules ?? [])],
    benefits: [...(source.benefits ?? [])],
    location: source.location ?? '',
    startDate: isoToDatetimeLocalValue(a.startDate ?? ''),
    endDate: isoToDatetimeLocalValue(a.endDate ?? ''),
    countryCode: normalizeTargetCountry(a.countryCode),
    defaultLocale: authoringLocaleOrFallback(a.defaultLocale),
    postingBranchId: a.postingBranchId ?? '',
    processMode: normalizeProcessMode(a.processMode),
    // 설정 전 공고는 현재 회차 수(roundSummaries·시리즈 차수)를 기본 회차 수로 보여 준다.
    voting: initialVotingForm({
      votingRounds: a.votingRounds,
      votingRoundCount: a.votingRoundCount ?? Math.max(a.roundSummaries?.length ?? 0, a.round ?? 1, 1),
    }),
  }
}

export type AuditionEditorFormProps = {
  mode: 'create' | 'edit'
  auditionId?: string
  initialAudition?: AuditionDto | null
  topSlot?: React.ReactNode
  /** 게시(OPEN) 저장 성공 시에만 호출 — 임시저장(DRAFT) 시에는 호출하지 않음 */
  onSuccess?: (a: AuditionDto) => void
}

export function AuditionEditorForm({ mode, auditionId, initialAudition, topSlot, onSuccess }: AuditionEditorFormProps) {
  const tEditor = useTranslations('editor')
  const tCountry = useTranslations('country')
  const tLocale = useTranslations('locale')
  const tCommon = useTranslations('common')
  const tUploader = useTranslations('uploader')
  const tErrors = useTranslations('errors')
  const translateError = bindCatalogTranslator({ uploader: tUploader, errors: tErrors })
  const [error, setError] = useState<string | null>(null)
  const [isLoading, setIsLoading] = useState(false)
  /** 필수·검증 실패 시 빨간 테두리 */
  const [showTitleError, setShowTitleError] = useState(false)
  const [showDescriptionError, setShowDescriptionError] = useState(false)
  const [showVideoUrlError, setShowVideoUrlError] = useState(false)
  const [showCoverError, setShowCoverError] = useState(false)
  const [logoUploading, setLogoUploading] = useState(false)
  /** 임시 저장 직후 상단 안내 (토스트 보강) */
  const [draftSavedBanner, setDraftSavedBanner] = useState(false)
  /** 신규 작성: 첫 임시저장 후 PATCH에 사용 */
  const [draftId, setDraftId] = useState<string | null>(null)

  const [title, setTitle] = useState('')
  const [description, setDescription] = useState('')
  const [status, setStatus] = useState<AuditionStatus>('DRAFT')
  const [selectedCatalogIds, setSelectedCatalogIds] = useState<string[]>([])
  const [customTags, setCustomTags] = useState<string[]>([])
  const [tagCustomInput, setTagCustomInput] = useState('')

  const { data: tagCatalog = [], isLoading: tagCatalogLoading } = useQuery({
    queryKey: ['tag-catalog'],
    queryFn: fetchTagCatalog,
    staleTime: 60_000,
  })
  const [images, setImages] = useState<AuditionFormImages>(() => ({ ...EMPTY_AUDITION_FORM_IMAGES }))
  const [videoUrl, setVideoUrl] = useState('')
  const [galleryImages, setGalleryImages] = useState<string[]>([])
  const [agencyName, setAgencyName] = useState('')
  const [agencyLogo, setAgencyLogo] = useState('')
  const [recruitFields, setRecruitFields] = useState<string[]>([])
  const [qualifications, setQualifications] = useState<string[]>([])
  const [schedules, setSchedules] = useState<string[]>([])
  const [benefits, setBenefits] = useState<string[]>([])
  const [location, setLocation] = useState('')
  const [startDate, setStartDate] = useState('')
  const [endDate, setEndDate] = useState('')
  const [countryCode, setCountryCode] = useState('')
  const [postingBranchId, setPostingBranchId] = useState('')
  const [defaultLocale, setDefaultLocale] = useState('ko')
  const [voting, setVoting] = useState<VotingRoundsValue>(() => initialVotingForm())
  // 설정이 없던(null) 기존 공고는 기획사가 투표 설정을 건드릴 때만 저장한다(그 외 수정으로 동작이 바뀌지 않게).
  const [votingTouched, setVotingTouched] = useState(false)
  const [processMode, setProcessMode] = useState<ProcessMode>('SINGLE')
  const savedPostingBranch = useMemo(() => {
    if (mode !== 'edit' || !initialAudition?.postingBranchId) return null
    return {
      id: initialAudition.postingBranchId,
      countryCode: initialAudition.operatingCountry ?? '',
    }
  }, [mode, initialAudition])
  const { state: postingBranchState } = usePostingBranchChoice(
    postingBranchId,
    savedPostingBranch,
    mode === 'edit' && !initialAudition,
  )
  const [publishReviewed, setPublishReviewed] = useState(false)
  const agencyNamePrefilled = useRef(false)

  // 새 공고: 기획사명이 비어 있으면 승인된 게시 지점(기획사) 이름으로 한 번만 채운다. 기획사가 고쳐 쓴 값은 덮지 않는다.
  useEffect(() => {
    if (mode !== 'create' || agencyNamePrefilled.current) return
    const name = defaultAgencyNameFromBranch(postingBranchState)
    if (!name) return
    agencyNamePrefilled.current = true
    setAgencyName((current) => current || name)
  }, [mode, postingBranchState])

  const effectiveId = mode === 'edit' ? auditionId : draftId

  useEffect(() => {
    if (mode !== 'create') return
    setStartDate((s) => s || defaultDatetimeLocalStart())
    setEndDate((e) => e || defaultDatetimeLocalEnd())
  }, [mode])

  useEffect(() => {
    if (mode !== 'edit' || !initialAudition) return
    const v = applyInitial(initialAudition)
    setTitle(v.title)
    setDescription(v.description)
    setStatus(v.status)
    setTagCustomInput('')
    setImages(v.images)
    setVideoUrl(v.videoUrl)
    setGalleryImages(v.galleryImages)
    setAgencyName(v.agencyName)
    setAgencyLogo(v.agencyLogo)
    setRecruitFields(v.recruitFields)
    setQualifications(v.qualifications)
    setSchedules(v.schedules)
    setBenefits(v.benefits)
    setLocation(v.location)
    setStartDate(v.startDate || defaultDatetimeLocalStart())
    setEndDate(v.endDate || defaultDatetimeLocalEnd())
    setCountryCode(v.countryCode)
    setDefaultLocale(v.defaultLocale)
    setPostingBranchId(v.postingBranchId)
    setVoting(v.voting)
    setProcessMode(v.processMode)
  }, [mode, initialAudition])

  useEffect(() => {
    if (mode === 'create') {
      setSelectedCatalogIds([])
      setCustomTags([])
      setTagCustomInput('')
    }
  }, [mode])

  useEffect(() => {
    if (mode !== 'edit' || !initialAudition) return

    const refs = initialAudition.tagRefs
    if (refs && refs.length > 0) {
      const ids: string[] = []
      const customs: string[] = []
      for (const r of refs) {
        if (r.tagId) ids.push(r.tagId)
        else if (r.name.trim()) customs.push(r.name.trim())
      }
      setSelectedCatalogIds([...new Set(ids)])
      setCustomTags(normalizeCustomTagNamesForPayload(customs))
      return
    }

    const names = initialAudition.tags ?? []
    if (names.length === 0) {
      setSelectedCatalogIds([])
      setCustomTags([])
      return
    }
    const byName = new Map(tagCatalog.map((t) => [t.name.trim().toLowerCase(), t.id]))
    const ids: string[] = []
    const customs: string[] = []
    for (const raw of names) {
      const n = raw.trim()
      if (!n) continue
      const id = byName.get(n.toLowerCase())
      if (id) ids.push(id)
      else customs.push(n)
    }
    setSelectedCatalogIds([...new Set(ids)])
    setCustomTags(normalizeCustomTagNamesForPayload(customs))
  }, [mode, initialAudition, tagCatalog])

  const previewTagLabels = useMemo(() => {
    const catMap = new Map(tagCatalog.map((t) => [t.id, t.name]))
    const out: string[] = []
    for (const id of selectedCatalogIds) {
      const n = catMap.get(id)
      if (n) out.push(n)
    }
    out.push(...customTags)
    return out
  }, [tagCatalog, selectedCatalogIds, customTags])

  const buildPayload = (forcedStatus: AuditionStatus): CreateAuditionPayload => {
    const sd = startDate || defaultDatetimeLocalStart()
    const ed = endDate || defaultDatetimeLocalEnd()
    return {
      title: (title ?? '').trim(),
      description: (description ?? '').trim() || '—',
      status: forcedStatus,
      tagIds: [...selectedCatalogIds],
      customTagNames: normalizeCustomTagNamesForPayload(customTags),
      images: buildAuditionImagesPayload(images),
      videoUrl: (videoUrl ?? '').trim() || undefined,
      galleryImages: trimNonEmpty(galleryImages),
      agencyName: (agencyName ?? '').trim() || '—',
      agencyLogo: (agencyLogo ?? '').trim() || undefined,
      recruitFields: trimNonEmpty(recruitFields),
      qualifications: trimNonEmpty(qualifications),
      schedules: trimNonEmpty(schedules),
      benefits: trimNonEmpty(benefits),
      location: (location ?? '').trim() || '—',
      startDate: new Date(sd).toISOString(),
      endDate: new Date(ed).toISOString(),
      countryCode: countryCode || undefined,
      postingBranchId: postingBranchIdForPayload(postingBranchState),
      defaultLocale,
      // 진행 방식: 등록 시 항상, 수정 시에는 바꿨을 때만(게시 전 공고만 바꿀 수 있다).
      ...(mode === 'create' || processMode !== normalizeProcessMode(initialAudition?.processMode)
        ? { processMode }
        : {}),
      ...(mode === 'create' || votingTouched || initialAudition?.votingRounds != null
        ? { votingRoundCount: voting.count, votingRounds: normalizeRounds(voting.rounds, voting.count) }
        : {}),
    }
  }

  const validate = (intent: 'draft' | 'publish'): string | null => {
    if (!(title ?? '').trim()) {
      setShowTitleError(true)
      return tEditor('titleRequired')
    }
    setShowTitleError(false)

    if (postingBranchState.kind === 'stale') {
      return staleBranchSaveError(tEditor, postingBranchState)
    }

    if (intent === 'publish') {
      if (!(description ?? '').trim() || (description ?? '').trim() === '—') {
        setShowDescriptionError(true)
        return tEditor('publishDescriptionRequired')
      }
      setShowDescriptionError(false)
      if (!(images.original ?? '').trim() && !(images.medium ?? '').trim() && !(images.thumb ?? '').trim()) {
        setShowCoverError(true)
        return tEditor('publishCoverRequired')
      }
      setShowCoverError(false)
      if (!isBlankOrValidYoutubeUrl(videoUrl)) {
        setShowVideoUrlError(true)
        return tEditor('youtubeOnly')
      }
      setShowVideoUrlError(false)
      if (!(agencyName ?? '').trim()) return tEditor('publishAgencyRequired')
      if (!(location ?? '').trim()) return tEditor('publishLocationRequired')
      if (!startDate || !endDate) return tEditor('datesRequired')
      const branchBlock = postingBranchPublishBlock(postingBranchState)
      if (branchBlock === 'none') return tEditor('postingBranchNone')
      if (branchBlock === 'required') return tEditor('postingBranchRequired')
    } else if (mode === 'create' && postingBranchPublishBlock(postingBranchState) === 'required') {
      return tEditor('postingBranchRequired')
    } else {
      setShowDescriptionError(false)
      setShowVideoUrlError(false)
      setShowCoverError(false)
    }
    return null
  }

  const persist = async (intent: 'draft' | 'publish') => {
    const err = validate(intent)
    if (err) {
      setError(err)
      return
    }
    if (intent === 'publish' && !publishReviewed) {
      setError(tEditor('publishConfirmRequired'))
      return
    }
    setError(null)
    const forced: AuditionStatus = intent === 'draft' ? 'DRAFT' : 'OPEN'
    const payload = buildPayload(forced)

    if (mode === 'create' && !effectiveId) {
      setIsLoading(true)
      try {
        const created = await auditionApi.create(payload)
        setDraftId(created.id)
        setStatus(forced)
        if (intent === 'draft') {
          setDraftSavedBanner(true)
          toast.success(tEditor('draftSaved'), { duration: 5000 })
        } else {
          setDraftSavedBanner(false)
          toast.success(tEditor('published'), { duration: 4000 })
        }
        if (intent === 'publish') onSuccess?.(created)
      } catch (e: unknown) {
        const msg = mapDisplayError(e, translateError, tEditor('saveFailed'))
        setError(msg)
      } finally {
        setIsLoading(false)
      }
      return
    }

    const id = mode === 'edit' ? auditionId! : draftId!
    setIsLoading(true)
    try {
      const updated = await auditionApi.update(id, payload)
      setStatus(forced)
      if (intent === 'draft') {
        setDraftSavedBanner(true)
        toast.success(tEditor('draftSaved'), { duration: 5000 })
      } else {
        setDraftSavedBanner(false)
        toast.success(tEditor('published'), { duration: 4000 })
      }
      if (intent === 'publish') onSuccess?.(updated)
    } catch (e: unknown) {
      const msg = mapDisplayError(e, translateError, tEditor('saveFailed'))
      setError(msg)
      if (mode === 'edit') toast.error(msg || tEditor('saveFailedShort'))
    } finally {
      setIsLoading(false)
    }
  }

  const persistClosed = async () => {
    const err = validate('publish')
    if (err) {
      setError(tEditor('closeNeedsPublishFields'))
      return
    }
    if (mode === 'create' && !effectiveId) {
      setError(tEditor('closeNeedsExisting'))
      return
    }
    const id = mode === 'edit' ? auditionId! : draftId!
    setIsLoading(true)
    setError(null)
    try {
      const payload = buildPayload('CLOSED')
      await auditionApi.update(id, payload)
      setStatus('CLOSED')
      toast.success(tEditor('closedSaved'))
    } catch (e: unknown) {
      const msg = mapDisplayError(e, translateError, tEditor('saveFailed'))
      setError(msg)
    } finally {
      setIsLoading(false)
    }
  }

  const sectionTitle: React.CSSProperties = {
    fontSize: 18,
    fontWeight: 700,
    margin: `${AUDITION_DETAIL.mainGridGapPx}px 0 ${AUDITION_DETAIL.benefitGridGapPx}px 0`,
    borderBottom: `1px solid ${AUDITION_DETAIL.cardBorderColor}`,
    paddingBottom: AUDITION_DETAIL.galleryGapPx,
  }

  useEffect(() => {
    if (!draftSavedBanner) return
    const t = window.setTimeout(() => setDraftSavedBanner(false), 8000)
    return () => window.clearTimeout(t)
  }, [draftSavedBanner])

  const titleInputStyle: CSSProperties = {
    ...inputStyle,
    borderColor: showTitleError ? '#ef4444' : SIGNUP.inputBorderColor,
    borderWidth: showTitleError ? 2 : 1,
  }
  const descriptionInputStyle: CSSProperties = {
    ...textareaStyle,
    borderColor: showDescriptionError ? '#ef4444' : SIGNUP.inputBorderColor,
    borderWidth: showDescriptionError ? 2 : 1,
  }
  const videoInputStyle: CSSProperties = {
    ...inputStyle,
    borderColor: showVideoUrlError ? '#ef4444' : SIGNUP.inputBorderColor,
    borderWidth: showVideoUrlError ? 2 : 1,
  }

  const formBusy = isLoading || logoUploading

  const formCol = (
    <div className="min-w-0 w-full lg:w-[60%]">
      <form
        onSubmit={(e: FormEvent) => e.preventDefault()}
        className="w-full max-w-none"
      >
        <h2 style={sectionTitle}>{tEditor('sectionBasic')}</h2>
        {draftSavedBanner && (
          <div
            role="status"
            className="mb-4 flex items-start justify-between gap-3 rounded-lg border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-900"
          >
            <span>
              {tEditor('draftSavedBanner')}
            </span>
            <button
              type="button"
              className="shrink-0 text-emerald-700 underline"
              onClick={() => setDraftSavedBanner(false)}
            >
              {tCommon('close')}
            </button>
          </div>
        )}
        <div style={{ marginBottom: AUDITION_DETAIL.benefitGridGapPx }}>
          <label
            style={{ display: 'block', marginBottom: AUDITION_DETAIL.galleryGapPx, fontSize: AUDITION_DETAIL.bodyFontPx, fontWeight: 600 }}
          >
            {tEditor('title')}{' '}
            <span className="text-red-600" aria-hidden>
              *
            </span>
          </label>
          <input
            value={title}
            onChange={(e) => {
              setTitle(e.target.value)
              setShowTitleError(false)
            }}
            style={titleInputStyle}
            placeholder={tEditor('titleExample')}
            aria-invalid={showTitleError}
            required
          />
        </div>
        <div style={{ marginBottom: AUDITION_DETAIL.benefitGridGapPx }}>
          <label
            style={{ display: 'block', marginBottom: AUDITION_DETAIL.galleryGapPx, fontSize: AUDITION_DETAIL.bodyFontPx, fontWeight: 600 }}
          >
            {tEditor('description')}{' '}
            <span className="text-red-600" aria-hidden>
              *
            </span>
            <span className="ml-1 text-xs font-normal text-gray-500">{tEditor('requiredOnPublish')}</span>
          </label>
          <textarea
            value={description}
            onChange={(e) => {
              setDescription(e.target.value)
              setShowDescriptionError(false)
            }}
            style={descriptionInputStyle}
            placeholder={tEditor('descriptionExample')}
            aria-invalid={showDescriptionError}
          />
        </div>

        <div className="mb-4 grid gap-3 sm:grid-cols-2">
          <label className="block">
            <span className="mb-1 block text-sm font-semibold">{tEditor('contentLanguage')}</span>
            <select
              value={defaultLocale}
              onChange={(e) => setDefaultLocale(e.target.value)}
              style={inputStyle}
            >
              {CONTENT_AUTHORING_LOCALES.map((code) => (
                <option key={code} value={code}>
                  {tLocale(code)}
                </option>
              ))}
              {CONTENT_AUTHORING_LOCALES.includes(defaultLocale as (typeof CONTENT_AUTHORING_LOCALES)[number]) ? null : (
                <option value={defaultLocale}>{defaultLocale}</option>
              )}
            </select>
            <span className="mt-1 block text-xs text-gray-500">{tEditor('contentLanguageHint')}</span>
          </label>
          <label className="block">
            <span className="mb-1 block text-sm font-semibold">{tEditor('targetCountry')}</span>
            <select
              value={countryCode}
              onChange={(e) => setCountryCode(e.target.value)}
              style={inputStyle}
            >
              <option value="">{tCountry('unspecified')}</option>
              {AUDITION_TARGET_COUNTRIES.map((code) => (
                <option key={code} value={code}>
                  {tCountry(code)}
                </option>
              ))}
            </select>
          </label>
        </div>

        <PostingBranchField state={postingBranchState} onSelect={setPostingBranchId} />

        {mode === 'edit' && (
          <div style={{ marginBottom: AUDITION_DETAIL.benefitGridGapPx }}>
            <label
              style={{ display: 'block', marginBottom: AUDITION_DETAIL.galleryGapPx, fontSize: AUDITION_DETAIL.bodyFontPx, fontWeight: 600 }}
            >
              {tEditor('status')}
            </label>
            <select value={status} onChange={(e) => setStatus(e.target.value as AuditionStatus)} style={inputStyle}>
              {(['DRAFT', 'OPEN', 'CLOSED'] as AuditionStatus[]).map((s) => (
                <option key={s} value={s}>
                  {tEditor(editorStatusMessageKey(s) ?? 'unspecified')}
                </option>
              ))}
            </select>
          </div>
        )}

        <div style={{ marginBottom: AUDITION_DETAIL.benefitGridGapPx }}>
          <label
            style={{ display: 'block', marginBottom: AUDITION_DETAIL.galleryGapPx, fontSize: AUDITION_DETAIL.bodyFontPx, fontWeight: 600 }}
          >
            {tEditor('tags')}
          </label>
          <p style={{ margin: '0 0 10px 0', fontSize: 12, color: '#6b7280' }}>{tEditor('tagsHint')}</p>
          {tagCatalogLoading ? (
            <p className="text-sm text-gray-500">{tEditor('tagsLoading')}</p>
          ) : (
            <div className="flex flex-wrap gap-2">
              {tagCatalog.map((tag) => {
                const on = selectedCatalogIds.includes(tag.id)
                return (
                  <button
                    key={tag.id}
                    type="button"
                    onClick={() =>
                      setSelectedCatalogIds((prev) =>
                        prev.includes(tag.id) ? prev.filter((x) => x !== tag.id) : [...prev, tag.id],
                      )
                    }
                    style={{
                      padding: '6px 12px',
                      borderRadius: 9999,
                      border: on ? 'none' : `1px solid ${SIGNUP.inputBorderColor}`,
                      background: on
                        ? `linear-gradient(90deg, ${HERO.primaryGradientStart}, ${HERO.primaryGradientEnd})`
                        : '#f9fafb',
                      color: on ? '#fff' : '#374151',
                      fontSize: SIGNUP.inputFontSizePx,
                      fontWeight: 600,
                      cursor: 'pointer',
                    }}
                  >
                    #{tag.name}
                  </button>
                )
              })}
            </div>
          )}
          <div style={{ marginTop: AUDITION_DETAIL.galleryGapPx }}>
            <div className="flex flex-wrap gap-2" style={{ marginBottom: AUDITION_DETAIL.galleryGapPx }}>
              {customTags.map((ct) => (
                <span
                  key={`custom-${ct}`}
                  className="inline-flex items-center gap-1 rounded-full border border-violet-200 bg-violet-50 px-3 py-1 text-sm text-violet-800"
                >
                  {ct}
                  <button
                    type="button"
                    className="rounded px-1 text-violet-600 hover:bg-violet-100"
                    aria-label={tEditor('removeTag', { name: ct })}
                    onClick={() => setCustomTags((prev) => prev.filter((x) => x !== ct))}
                  >
                    ×
                  </button>
                </span>
              ))}
            </div>
            <div className="flex flex-wrap gap-2">
              <input
                value={tagCustomInput}
                onChange={(e) => setTagCustomInput(e.target.value)}
                placeholder={tEditor('customTagPlaceholder')}
                className="min-w-[12rem] flex-1"
                style={{
                  ...inputStyle,
                  maxWidth: 480,
                }}
                onKeyDown={(e) => {
                  if (e.key === 'Enter') {
                    e.preventDefault()
                    const next = normalizeCustomTagNamesForPayload([tagCustomInput])
                    if (next.length === 0) return
                    const label = next[0]!
                    setCustomTags((prev) => normalizeCustomTagNamesForPayload([...prev, label]))
                    setTagCustomInput('')
                  }
                }}
              />
              <button
                type="button"
                className="rounded-lg border border-gray-300 bg-white px-4 py-2 text-sm font-medium text-gray-800 hover:bg-gray-50"
                onClick={() => {
                  const next = normalizeCustomTagNamesForPayload([tagCustomInput])
                  if (next.length === 0) return
                  const label = next[0]!
                  setCustomTags((prev) => normalizeCustomTagNamesForPayload([...prev, label]))
                  setTagCustomInput('')
                }}
              >
                {tCommon('add')}
              </button>
            </div>
          </div>
        </div>

        <h2 style={sectionTitle}>{tEditor('sectionMedia')}</h2>
        <ImageUploader
          className="mb-8"
          label={
            <>
              {tEditor('coverImage')}{' '}
              <span className="text-red-600" aria-hidden>
                *
              </span>
              <span className="ml-1 text-xs font-normal text-gray-500">{tEditor('requiredOnPublish')}</span>
            </>
          }
          guide={tEditor('coverGuide')}
          multiple={false}
          aspect="portrait"
          maxCount={1}
          uploadDir="audition"
          value={
            images.medium.trim()
              ? [images.medium.trim()]
              : images.original.trim()
                ? [images.original.trim()]
                : []
          }
          onChange={(urls) => {
            if (!(urls[0] ?? '').trim()) {
              setImages({ ...EMPTY_AUDITION_FORM_IMAGES })
            }
            /* 업로드 성공 시 3종은 onAuditionCoverUrls(setImages)에서만 반영 */
            setShowCoverError(false)
          }}
          onAuditionCoverUrls={(urls) => {
            setImages({ original: urls.original, medium: urls.medium, thumb: urls.thumb })
            setShowCoverError(false)
          }}
          disabled={isLoading}
          showFieldError={showCoverError}
        />
        <div style={{ marginBottom: AUDITION_DETAIL.benefitGridGapPx }}>
          <label
            style={{ display: 'block', marginBottom: AUDITION_DETAIL.galleryGapPx, fontSize: AUDITION_DETAIL.bodyFontPx, fontWeight: 600 }}
          >
            {tEditor('videoUrl')}
            <span className="ml-1 text-xs font-normal text-gray-500">{tEditor('youtubeHint')}</span>
          </label>
          <input
            value={videoUrl}
            onChange={(e) => {
              setVideoUrl(e.target.value)
              setShowVideoUrlError(false)
            }}
            style={videoInputStyle}
            placeholder={tEditor('youtubePlaceholder')}
            aria-invalid={showVideoUrlError}
          />
        </div>
        <ImageUploader
          className="mb-8"
          label={tEditor('galleryImages')}
          guide={tEditor('galleryGuide')}
          multiple
          aspect="landscape"
          maxCount={10}
          uploadDir="thumbnail"
          value={galleryImages}
          onChange={setGalleryImages}
          disabled={isLoading}
        />

        <h2 style={sectionTitle}>{tEditor('sectionAgency')}</h2>
        <div style={{ marginBottom: AUDITION_DETAIL.benefitGridGapPx }}>
          <label
            style={{ display: 'block', marginBottom: AUDITION_DETAIL.galleryGapPx, fontSize: AUDITION_DETAIL.bodyFontPx, fontWeight: 600 }}
          >
            {tEditor('agencyName')}
          </label>
          <input
            value={agencyName}
            onChange={(e) => setAgencyName(e.target.value)}
            style={inputStyle}
            placeholder={tEditor('agencyPlaceholder')}
          />
        </div>
        <SingleImageUploadField
          label={tEditor('agencyLogo')}
          uploadDir="profile"
          imageUrl={agencyLogo}
          onImageUrlChange={setAgencyLogo}
          uploading={logoUploading}
          onUploadingChange={setLogoUploading}
          disabled={isLoading}
        />

        <h2 style={sectionTitle}>{tEditor('sectionSchedule')}</h2>
        <div style={{ marginBottom: AUDITION_DETAIL.benefitGridGapPx }}>
          <label
            style={{ display: 'block', marginBottom: AUDITION_DETAIL.galleryGapPx, fontSize: AUDITION_DETAIL.bodyFontPx, fontWeight: 600 }}
          >
            {tEditor('location')}
          </label>
          <input
            value={location}
            onChange={(e) => setLocation(e.target.value)}
            style={inputStyle}
            placeholder={tEditor('locationPlaceholder')}
          />
        </div>
        <div style={{ marginBottom: AUDITION_DETAIL.benefitGridGapPx }}>
          <label
            style={{ display: 'block', marginBottom: AUDITION_DETAIL.galleryGapPx, fontSize: AUDITION_DETAIL.bodyFontPx, fontWeight: 600 }}
          >
            {tEditor('startDate')}
          </label>
          <input type="datetime-local" value={startDate} onChange={(e) => setStartDate(e.target.value)} style={inputStyle} />
        </div>
        <div style={{ marginBottom: AUDITION_DETAIL.benefitGridGapPx }}>
          <label
            style={{ display: 'block', marginBottom: AUDITION_DETAIL.galleryGapPx, fontSize: AUDITION_DETAIL.bodyFontPx, fontWeight: 600 }}
          >
            {tEditor('endDate')}
          </label>
          <input type="datetime-local" value={endDate} onChange={(e) => setEndDate(e.target.value)} style={inputStyle} />
        </div>

        <AuditionProcessModeField
          value={processMode}
          onChange={setProcessMode}
          locked={isLoading || (mode === 'edit' && (initialAudition?.status ?? 'DRAFT') !== 'DRAFT')}
        />

        <AuditionVotingRoundsField
          value={voting}
          onChange={(next) => {
            setVoting(next)
            setVotingTouched(true)
          }} disabled={isLoading} showEditNote={mode === 'edit'} />

        <h2 style={sectionTitle}>{tEditor('sectionLists')}</h2>
        <RecruitFieldPicker values={recruitFields} onChange={setRecruitFields} />
        <StringListEditor label={tEditor('qualifications')} values={qualifications} onChange={setQualifications} />
        <StringListEditor label={tEditor('schedules')} values={schedules} onChange={setSchedules} />

        <h2 style={sectionTitle}>{tEditor('sectionBenefits')}</h2>
        <StringListEditor label={tEditor('benefits')} hideLabel values={benefits} onChange={setBenefits} />

        <label className="mt-4 flex items-start gap-2 text-sm">
          <input
            type="checkbox"
            checked={publishReviewed}
            onChange={(e) => setPublishReviewed(e.target.checked)}
          />
          <span>{tEditor('publishConfirm')}</span>
        </label>
        <div className="mt-3">
          {effectiveId ? (
            <Link
              href={`/auditions/${effectiveId}/preview`}
              data-testid="audition-open-preview"
              className="inline-flex h-10 items-center rounded-lg border border-violet-200 bg-violet-50 px-4 text-sm font-semibold text-violet-700"
            >
              {tEditor('openPreview')}
            </Link>
          ) : (
            <p className="text-sm text-gray-500" data-testid="audition-open-preview-hint">
              <span className="inline-flex h-10 items-center rounded-lg border border-gray-200 bg-gray-50 px-4 font-semibold text-gray-400">
                {tEditor('openPreview')}
              </span>
              <span className="mt-2 block">{tEditor('openPreviewAfterSave')}</span>
            </p>
          )}
        </div>
        <div className="flex flex-col gap-3 sm:flex-row sm:flex-wrap" style={{ marginTop: AUDITION_DETAIL.mainGridGapPx }}>
          <button
            type="button"
            disabled={formBusy}
            onClick={() => persist('draft')}
            style={{
              height: HERO.buttonHeightPx,
              borderRadius: HERO.buttonRadiusPx,
              border: `1px solid ${SIGNUP.inputBorderColor}`,
              background: '#fff',
              color: '#374151',
              fontWeight: 600,
              padding: '0 20px',
              cursor: formBusy ? 'not-allowed' : 'pointer',
              opacity: formBusy ? 0.7 : 1,
            }}
          >
            {isLoading ? tEditor('saving') : tEditor('saveDraft')}
          </button>
          <button
            type="button"
            disabled={formBusy}
            onClick={() => persist('publish')}
            style={{
              height: HERO.buttonHeightPx,
              borderRadius: HERO.buttonRadiusPx,
              border: 'none',
              background: `linear-gradient(90deg, ${HERO.primaryGradientStart}, ${HERO.primaryGradientEnd})`,
              color: '#fff',
              fontWeight: 600,
              padding: '0 20px',
              cursor: formBusy ? 'not-allowed' : 'pointer',
              opacity: formBusy ? 0.7 : 1,
            }}
          >
            {isLoading ? tEditor('processing') : tEditor('publish')}
          </button>
          {(mode === 'edit' || !!draftId) && (
            <button
              type="button"
              disabled={formBusy}
              onClick={persistClosed}
              style={{
                height: HERO.buttonHeightPx,
                borderRadius: HERO.buttonRadiusPx,
                border: '1px solid #fecaca',
                background: '#fef2f2',
                color: '#b91c1c',
                fontWeight: 600,
                padding: '0 20px',
                cursor: formBusy ? 'not-allowed' : 'pointer',
                opacity: formBusy ? 0.7 : 1,
              }}
            >
              {tEditor('saveClosed')}
            </button>
          )}
        </div>
      </form>
    </div>
  )

  const previewCol = (
    <div className="w-full lg:w-[40%] lg:sticky lg:top-4 lg:self-start">
      <AuditionEditorPreview
        title={title}
        description={description}
        tags={previewTagLabels}
        coverThumbUrl={
          images.thumb.trim() || images.medium.trim() || images.original.trim()
        }
        videoUrl={videoUrl}
        status={
          mode === 'create' && !effectiveId
            ? 'DRAFT'
            : status
        }
      />
    </div>
  )

  return (
    <>
      {topSlot}
      {error && (
        <div
          style={{
            marginBottom: AUDITION_DETAIL.benefitGridGapPx,
            padding: AUDITION_DETAIL.benefitCardPaddingPx,
            borderRadius: SIGNUP.cardRadiusPx,
            border: '1px solid #fecaca',
            background: '#fef2f2',
            color: '#b91c1c',
            fontSize: AUDITION_DETAIL.bodyFontPx,
          }}
        >
          {error}
        </div>
      )}

      <div className="flex flex-col gap-8 lg:flex-row lg:items-start">
        {formCol}
        {previewCol}
      </div>
      {effectiveId ? (
        <AuditionTranslationPanel auditionId={effectiveId} defaultLocale={defaultLocale} />
      ) : (
        <p className="mt-6 text-sm text-gray-500">{tEditor('translationAfterSave')}</p>
      )}
    </>
  )
}
