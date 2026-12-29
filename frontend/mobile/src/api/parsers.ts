import { parseEntryNumber, parseNumberHistory } from '../../../web/src/shared/audition/entryNumbers'
import { parseAuditionVotingFields, parseVoteStatus } from '../../../web/src/shared/audition/votingRounds'
import type {
  ApplicantDashboard,
  MyVoteShare,
  CreditLedgerItem,
  CreditLedgerPage,
  CreditPackageItem,
  CreditRuntimePublic,
  InsufficientCredits,
  PreparePaymentResult,
  ApplicationAgencyDetail,
  ApplicationDetail,
  ApplicationStatus,
  AuditionDto,
  AuditionImages,
  AuthMe,
  ManageApplicationsPayload,
  MyAgencyApplication,
  MyApplicationListItem,
  PublicVoteItem,
  PublicVotesPage,
  RankingItem,
  RankingPage,
  UserRole,
} from './types'

function asRecord(value: unknown): Record<string, unknown> {
  return typeof value === 'object' && value !== null ? (value as Record<string, unknown>) : {}
}

function asString(value: unknown, fallback = ''): string {
  return value == null ? fallback : String(value)
}

function asNumber(value: unknown, fallback = 0): number {
  const n = Number(value)
  return Number.isFinite(n) ? n : fallback
}

function asStringArr(value: unknown): string[] {
  if (!Array.isArray(value)) return []
  return value.map((item) => String(item)).filter((item) => item.trim().length > 0)
}

function parseImages(raw: Record<string, unknown>): AuditionImages {
  const nest = asRecord(raw.images)
  const original = asString(nest.original).trim()
  const medium = asString(nest.medium).trim()
  const thumb = asString(nest.thumb).trim()
  if (original || medium || thumb) {
    const base = original || medium || thumb
    return { original: original || base, medium: medium || base, thumb: thumb || base }
  }
  const legacy = asString(raw.coverImage || raw.imageUrl).trim()
  if (legacy) return { original: legacy, medium: legacy, thumb: legacy }
  return { original: null, medium: null, thumb: null }
}

export function parseAuditionDto(raw: unknown): AuditionDto {
  const row = asRecord(raw)
  return {
    id: asString(row.id),
    ownerId: asString(row.ownerId),
    title: asString(row.title),
    description: asString(row.description),
    status: asString(row.status, 'DRAFT'),
    updatedAt: row.updatedAt != null ? asString(row.updatedAt) : undefined,
    countryCode: row.countryCode != null ? asString(row.countryCode) : null,
    deadlineAt: row.deadlineAt != null ? asString(row.deadlineAt) : null,
    tags: asStringArr(row.tags),
    createdAt: asString(row.createdAt),
    images: parseImages(row),
    videoUrl: row.videoUrl != null ? asString(row.videoUrl) : null,
    galleryImages: asStringArr(row.galleryImages),
    agencyName: asString(row.agencyName),
    agencyLogo: row.agencyLogo != null ? asString(row.agencyLogo) : null,
    applicantsCount: asNumber(row.applicantsCount),
    remainingDays: asNumber(row.remainingDays),
    recruitFields: asStringArr(row.recruitFields),
    qualifications: asStringArr(row.qualifications),
    schedules: asStringArr(row.schedules),
    location: asString(row.location),
    startDate: asString(row.startDate),
    endDate: asString(row.endDate),
    benefits: asStringArr(row.benefits),
    hasApplied: typeof row.hasApplied === 'boolean' ? row.hasApplied : undefined,
    processMode: row.processMode != null ? asString(row.processMode) : 'SINGLE',
    currentRoundNumber: row.currentRoundNumber != null ? asNumber(row.currentRoundNumber, 1) : null,
    maxRoundNumber: row.maxRoundNumber != null ? asNumber(row.maxRoundNumber, 1) : null,
    selectionStatus: row.selectionStatus != null ? asString(row.selectionStatus) : null,
    myApplicationId: asString(row.myApplicationId) || null,
    myCurrentRoundNumber: row.myCurrentRoundNumber != null ? asNumber(row.myCurrentRoundNumber) : null,
    roundSummaries: Array.isArray(row.roundSummaries)
      ? row.roundSummaries.map((item) => {
          const r = asRecord(item)
          return { roundId: asString(r.roundId), roundNumber: asNumber(r.roundNumber) }
        })
      : [],
    groupId: asString(row.groupId) || undefined,
    round: row.round != null ? asNumber(row.round, 1) : 1,
    ...parseAuditionVotingFields(row),
    displayTitle: asString(row.displayTitle).trim() || undefined,
    recruitmentRoundLabel: asString(row.recruitmentRoundLabel).trim() || undefined,
    canApply: typeof row.canApply === 'boolean' ? row.canApply : undefined,
    applyBlockedMessage: row.applyBlockedMessage != null ? asString(row.applyBlockedMessage) : undefined,
    applyBlockedCode: row.applyBlockedCode != null ? asString(row.applyBlockedCode) : undefined,
    defaultLocale: row.defaultLocale != null ? asString(row.defaultLocale) : undefined,
    contentLocale: row.contentLocale != null ? asString(row.contentLocale) : undefined,
    contentLocaleFallback: row.contentLocaleFallback === true,
    preview: row.preview === true,
    showingOriginal: row.showingOriginal === true,
    translationStatus: row.translationStatus != null ? asString(row.translationStatus) : null,
    translationStale: row.translationStale === true,
    translationErrorCode: row.translationErrorCode != null ? asString(row.translationErrorCode) : null,
    translationOrigin: row.translationOrigin != null ? asString(row.translationOrigin) : null,
  }
}

export function parseAuthMe(raw: unknown): AuthMe {
  const row = asRecord(raw)
  const role = asString(row.role)
  return {
    userId: asString(row.id || row.userId),
    email: asString(row.email),
    nickname: row.nickname != null ? asString(row.nickname) : null,
    name: row.name != null ? asString(row.name) : null,
    displayName: row.displayName != null ? asString(row.displayName) : null,
    profileImageUrl: row.profileImageUrl != null ? asString(row.profileImageUrl) : null,
    role: (role === 'USER' ? 'APPLICANT' : role) as UserRole,
    signupIntent: row.signupIntent != null ? asString(row.signupIntent) : null,
    agencyApplicationState: row.agencyApplicationState != null ? asString(row.agencyApplicationState) : null,
    agencyCountryCode: row.agencyCountryCode != null ? asString(row.agencyCountryCode) : null,
  }
}

/** GET /me/agency-application. 신청이 없으면 null. */
export function parseMyAgencyApplication(raw: unknown): MyAgencyApplication | null {
  if (raw == null) return null
  const row = asRecord(raw)
  const id = asString(row.id)
  if (!id) return null
  return {
    id,
    countryCode: asString(row.countryCode),
    displayName: asString(row.displayName),
    approvalState: asString(row.approvalState, 'PENDING'),
    supplementReason: row.supplementReason != null && asString(row.supplementReason).trim() ? asString(row.supplementReason) : null,
    licenseDocumentSubmitted: row.licenseDocumentSubmitted === true,
    documentUploadAllowed: row.documentUploadAllowed === true,
  }
}

export function parseMyApplicationList(raw: unknown): MyApplicationListItem[] {
  const page = asRecord(raw)
  const items = Array.isArray(page.items) ? page.items : []
  return items.map((item) => {
    const row = asRecord(item)
    return {
      id: asString(row.applicationId || row.id),
      auditionId: asString(row.auditionId),
      auditionTitle: asString(row.auditionTitle),
      status: asString(row.status, 'SUBMITTED') as ApplicationStatus,
      createdAt: asString(row.appliedAt || row.createdAt),
      auditionStatus: row.auditionStatus != null ? asString(row.auditionStatus) : null,
      refundStatus: row.refundStatus != null ? asString(row.refundStatus) : null,
      refundCompletedAt: row.refundCompletedAt != null ? asString(row.refundCompletedAt) : null,
      refundPaidCredits: row.refundPaidCredits != null ? asNumber(row.refundPaidCredits) : undefined,
      refundFreeCredits: row.refundFreeCredits != null ? asNumber(row.refundFreeCredits) : undefined,
      refundPoints: row.refundPoints != null ? asNumber(row.refundPoints) : undefined,
    }
  })
}

export function parseApplicationDetail(raw: unknown): ApplicationDetail {
  const row = asRecord(raw)
  const videos = Array.isArray(row.videos) ? row.videos : []
  const sns = Array.isArray(row.snsLinks) ? row.snsLinks : []
  return {
    id: asString(row.applicationId || row.id),
    auditionId: asString(row.auditionId),
    auditionTitle: asString(row.auditionTitle),
    status: asString(row.status, 'SUBMITTED') as ApplicationStatus,
    createdAt: asString(row.appliedAt || row.createdAt),
    name: row.name != null ? asString(row.name) : null,
    birthDate: row.birthDate != null ? asString(row.birthDate) : null,
    age: row.age != null ? asNumber(row.age) : null,
    nationality: row.nationality != null ? asString(row.nationality) : null,
    introText: row.introText != null ? asString(row.introText) : null,
    videoUrl: row.videoUrl != null ? asString(row.videoUrl) : null,
    snsLinks: sns.map((item) => {
      const s = asRecord(item)
      return { platform: asString(s.platform), url: asString(s.url) }
    }),
    processMode: asString(row.processMode, 'SINGLE'),
    currentRoundNumber: asNumber(row.currentRoundNumber, 1),
    maxRoundNumber: row.maxRoundNumber != null ? asNumber(row.maxRoundNumber) : null,
    roundSummaries: Array.isArray(row.roundSummaries)
      ? row.roundSummaries.map((item) => {
          const r = asRecord(item)
          return { roundId: asString(r.roundId), roundNumber: asNumber(r.roundNumber) }
        })
      : [],
    videos: videos.map((item) => {
      const v = asRecord(item)
      return {
        id: asString(v.videoId || v.id),
        title: asString(v.title),
        videoUrl: asString(v.videoUrl),
        thumbnailUrl: v.thumbnailUrl != null ? asString(v.thumbnailUrl) : null,
      }
    }),
  }
}

export function parseVotePage(raw: unknown): PublicVotesPage {
  const body = asRecord(raw)
  const audition = asRecord(body.audition)
  const summary = asRecord(body.summary)
  const items = Array.isArray(body.items) ? body.items : []
  const categories = Array.isArray(audition.categories) ? audition.categories : []
  return {
    votingEnabled: body.votingEnabled !== false,
    votingPlanEnabled: body.votingPlanEnabled !== false,
    roundNumber: Number(body.roundNumber ?? 1) || 1,
    voteStatus: parseVoteStatus(body.voteStatus),
    voteStartAt: body.voteStartAt != null ? String(body.voteStartAt) : null,
    voteEndAt: body.voteEndAt != null ? String(body.voteEndAt) : null,
    voteRoundNumber: body.voteRoundNumber != null ? Number(body.voteRoundNumber) : null,
    audition: {
      id: asString(audition.id),
      title: asString(audition.title),
      description: asString(audition.description),
      applicantCount: asNumber(audition.applicantCount),
      totalVotes: asNumber(audition.totalVotes),
      categories: categories.map((item) => {
        const c = asRecord(item)
        return { name: asString(c.name), count: asNumber(c.count) }
      }),
    },
    summary: {
      applicantCount: asNumber(summary.applicantCount),
      totalVotes: asNumber(summary.totalVotes),
      totalViewCount: asNumber(summary.totalViewCount),
      myVoteCount: asNumber(summary.myVoteCount),
    },
    myVoteApplicationId: asString(body.myVoteApplicationId) || null,
    sharedCandidate:
      body.sharedCandidate && typeof body.sharedCandidate === 'object' ? parseVoteItem(body.sharedCandidate) : null,
    items: items.map((item) => parseVoteItem(item)),
  }
}

export function parseVoteItem(raw: unknown): PublicVoteItem {
  const row = asRecord(raw)
  return {
    candidateNumber: parseEntryNumber(row.candidateNumber),
    applicationId: asString(row.applicationId),
    userName: asString(row.userName),
    userEmail: asString(row.userEmail),
    description: asString(row.description),
    videoUrl: asString(row.videoUrl),
    thumbnailUrl: row.thumbnailUrl != null ? asString(row.thumbnailUrl) : null,
    category: asString(row.category),
    voteCount: asNumber(row.voteCount),
    viewCount: asNumber(row.viewCount),
    isVoted: Boolean(row.isVoted),
    rank: asNumber(row.rank),
    status: row.status != null ? asString(row.status) : undefined,
  }
}

export function parseManageApplications(raw: unknown): ManageApplicationsPayload {
  const body = asRecord(raw)
  const audition = asRecord(body.audition)
  const stats = asRecord(body.stats)
  const items = Array.isArray(body.items) ? body.items : []
  return {
    totalPages: asNumber(body.totalPages, 1),
    totalElements: asNumber(body.totalElements, items.length),
    page: asNumber(body.page),
    audition: {
      id: asString(audition.id),
      title: asString(audition.title),
      description: asString(audition.description),
      processMode: asString(audition.processMode, 'SINGLE'),
      maxRoundNumber: audition.maxRoundNumber != null ? asNumber(audition.maxRoundNumber) : null,
    },
    stats: {
      total: asNumber(stats.total),
      submitted: asNumber(stats.submitted),
      reviewing: asNumber(stats.reviewing),
      accepted: asNumber(stats.accepted),
      rejected: asNumber(stats.rejected),
      withdrawn: asNumber(stats.withdrawn),
    },
    maxRound: Math.max(1, asNumber(body.maxRound, 1)),
    items: items.map((item) => {
      const r = asRecord(item)
      return {
        numberScopeRound: parseEntryNumber(r.numberScopeRound) ?? 0,
        applicantNumber: parseEntryNumber(r.applicantNumber),
        applicationId: asString(r.applicationId),
        userName: asString(r.userName),
        name: asString(r.name || r.userName),
        userEmail: asString(r.userEmail),
        videoUrl: asString(r.videoUrl),
        thumbnailUrl: r.thumbnailUrl != null ? asString(r.thumbnailUrl) : null,
        category: asString(r.category),
        viewCount: asNumber(r.viewCount),
        likeCount: asNumber(r.likeCount),
        voteCount: asNumber(r.voteCount),
        age: r.age != null ? asNumber(r.age) : null,
        nationality: r.nationality != null ? asString(r.nationality) : null,
        snsCount: asNumber(r.snsCount),
        round: asNumber(r.round, 1),
        createdAt: r.createdAt != null ? asString(r.createdAt) : null,
        status: asString(r.status, 'PENDING') as ManageApplicationsPayload['items'][number]['status'],
      }
    }),
  }
}

export function parseAgencyDetail(raw: unknown): ApplicationAgencyDetail {
  const d = asRecord(raw)
  const sns = Array.isArray(d.snsLinks) ? d.snsLinks : []
  return {
    numberHistory: parseNumberHistory(d.numberHistory),
    id: asString(d.id),
    auditionId: asString(d.auditionId),
    name: asString(d.name),
    birthDate: d.birthDate != null ? asString(d.birthDate) : null,
    age: d.age != null ? asNumber(d.age) : null,
    nationality: d.nationality != null ? asString(d.nationality) : null,
    videoUrl: asString(d.videoUrl),
    thumbnailUrl: d.thumbnailUrl != null ? asString(d.thumbnailUrl) : null,
    videoValidationStatus: d.videoValidationStatus != null ? asString(d.videoValidationStatus) : null,
    introText: d.introText != null ? asString(d.introText) : null,
    status: asString(d.status, 'PENDING') as ApplicationAgencyDetail['status'],
    round: asNumber(d.round, 1),
    createdAt: d.createdAt != null ? asString(d.createdAt) : null,
    snsLinks: sns.map((item) => {
      const s = asRecord(item)
      return { platform: asString(s.platform), url: asString(s.url) }
    }),
  }
}

export function parseApplicantDashboard(raw: unknown): ApplicantDashboard {
  const d = asRecord(raw)
  const stats = asRecord(d.stats)
  return {
    applied: asNumber(stats.appliedCount),
    reviewed: asNumber(stats.reviewingCount),
    accepted: asNumber(stats.acceptedCount),
    rejected: asNumber(stats.rejectedCount),
    videosCount: asNumber(stats.videoCount),
  }
}

function feeField(primary: unknown, fallback: unknown): number {
  if (primary != null && primary !== '') return Math.max(0, Math.trunc(asNumber(primary)))
  if (fallback != null && fallback !== '') return Math.max(0, Math.trunc(asNumber(fallback)))
  return 0
}

export function parseCreditRuntime(raw: unknown): CreditRuntimePublic {
  const row = asRecord(raw)
  const mode = asString(row.applicationPaymentMode, 'FREE')
  return {
    applicationPaymentMode: mode === 'CREDIT' ? 'CREDIT' : 'FREE',
    applicationFeeCredits: feeField(row.applicationFeeCredits, row.applicationFeeUsd),
    applicationFeeUsd: feeField(row.applicationFeeUsd, row.applicationFeeCredits),
    signupCreditEnabled: Boolean(row.signupCreditEnabled),
    signupCreditAmount: Math.max(0, asNumber(row.signupCreditAmount)),
  }
}

export function parseCreditPackages(raw: unknown): CreditPackageItem[] {
  const rows = Array.isArray(raw) ? raw : []
  return rows.map((item) => {
    const row = asRecord(item)
    return {
      id: asString(row.id),
      name: asString(row.name),
      price: asNumber(row.price),
      credits: asNumber(row.credits),
      bonusCredits: asNumber(row.bonusCredits),
    }
  })
}

export function parseCreditLedger(raw: unknown): CreditLedgerPage {
  const page = asRecord(raw)
  const items = Array.isArray(page.content) ? page.content : []
  return {
    content: items.map((item) => {
      const row = asRecord(item)
      return {
        id: asString(row.id),
        amount: asNumber(row.amount),
        type: asString(row.type),
        reason: asString(row.reason),
        createdAt: asString(row.createdAt),
        note: row.note != null ? asString(row.note) : null,
      } satisfies CreditLedgerItem
    }),
  }
}

export function parsePreparePayment(raw: unknown): PreparePaymentResult {
  const row = asRecord(raw)
  return {
    orderNo: asString(row.orderNo || row.orderId),
    orderId: asString(row.orderId || row.orderNo),
    packageId: asString(row.packageId),
    packageName: asString(row.packageName),
    amount: asNumber(row.amount),
    credits: asNumber(row.credits),
    bonusCredits: asNumber(row.bonusCredits),
    currency: asString(row.currency, 'USD'),
    status: asString(row.status),
    provider: row.provider != null ? asString(row.provider) : undefined,
    clientKey: row.clientKey != null ? asString(row.clientKey) : undefined,
    tossAmount: row.tossAmount != null ? asNumber(row.tossAmount) : undefined,
    orderName: row.orderName != null ? asString(row.orderName) : undefined,
    successUrl: row.successUrl != null ? asString(row.successUrl) : undefined,
    failUrl: row.failUrl != null ? asString(row.failUrl) : undefined,
    variantKey: row.variantKey != null ? asString(row.variantKey) : undefined,
    tossMethod: row.tossMethod != null ? asString(row.tossMethod) : undefined,
    foreignEasyPayProvider:
      row.foreignEasyPayProvider != null ? asString(row.foreignEasyPayProvider) : undefined,
  }
}

export function parseInsufficientCredits(raw: unknown): InsufficientCredits | null {
  const row = asRecord(raw)
  if (asString(row.code) !== 'INSUFFICIENT_CREDITS') return null
  return {
    code: 'INSUFFICIENT_CREDITS',
    requiredCredits: asNumber(row.requiredCredits),
    currentCredits: asNumber(row.currentCredits),
    shortfallCredits: asNumber(row.shortfallCredits),
    message: asString(row.message, '크레딧이 부족합니다.'),
  }
}

/** 랭킹 응답 전체: votingEnabled=false 면 공고 설정상 이 회차는 랭킹 없음(오류 아님). */
export function parseRankingPage(raw: unknown): RankingPage {
  const body = asRecord(raw)
  return {
    votingEnabled: body.votingEnabled !== false,
    roundNumber: asNumber(body.roundNumber, 1) || 1,
    manageView: body.manageView === true,
    items: parseRankingItems(raw),
  }
}

export function parseRankingItems(raw: unknown): RankingItem[] {
  const body = asRecord(raw)
  const items = Array.isArray(body.items) ? body.items : []
  return items.map((item) => {
    const r = asRecord(item)
    return {
      applicationId: asString(r.applicationId),
      userName: asString(r.userName),
      avatarUrl: asString(r.avatarUrl).trim() || null,
      category: asString(r.category),
      voteCount: asNumber(r.voteCount),
      viewCount: asNumber(r.viewCount),
      status: asString(r.status),
      rank: asNumber(r.rank),
      isVoted: r.isVoted === true,
    }
  })
}

export function parseMyVoteShare(raw: unknown): MyVoteShare {
  const b = asRecord(raw)
  const s = (k: string) => (b[k] != null && String(b[k]).length > 0 ? String(b[k]) : null)
  return {
    candidateNumber: parseEntryNumber(b.candidateNumber),
    candidate: b.candidate === true,
    auditionId: s('auditionId'),
    auditionTitle: s('auditionTitle'),
    applicationId: s('applicationId'),
    roundNumber: b.roundNumber != null ? Number(b.roundNumber) : null,
    voteStatus: parseVoteStatus(b.voteStatus),
    voteStartAt: s('voteStartAt'),
    voteEndAt: s('voteEndAt'),
  }
}
