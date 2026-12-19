/**
 * 백엔드/웹에 이미 있는 상태 문자열의 표시 라벨만 담당한다.
 * 새로운 상태 enum을 만들지 않는다. UI 라벨은 카탈로그 SSOT.
 */

import type { AgencyBoardStatus, ApplicationStatus } from '../api/types'
import i18n from '../i18n'

type Labeler = (key: string) => string

function t(key: string): string {
  return i18n.t(key)
}

export function auditionStatusLabel(status: string, recruitmentRoundLabel?: string, locale?: string): string {
  if (status === 'OPEN' && locale && locale !== 'ko') {
    const round = recruitmentRoundLabel?.trim().match(/^(\d+)차\s*모집\s*중$/)?.[1]
    if (round) {
      const labels: Record<string, string> = {
        ja: `第${round}次募集中`, en: `Round ${round} open`, uz: `${round}-bosqichga qabul ochiq`,
        mn: `${round}-р шатны бүртгэл нээлттэй`, km: `កំពុងទទួលពាក្យជុំទី ${round}`,
        'zh-CN': `第${round}轮招募中`, 'zh-TW': `第${round}輪招募中`,
      }
      return labels[locale] ?? t('status.open')
    }
  }
  if (status === 'OPEN' && recruitmentRoundLabel?.trim()) return recruitmentRoundLabel.trim()
  if (status === 'OPEN') return t('status.open')
  if (status === 'CLOSED') return t('status.closed')
  if (status === 'DRAFT') return t('status.draft')
  return status
}

/** 프로필에 보이는 계정 역할. 지원자·기획사는 가입 화면과 같은 라벨, 그 밖의 운영 역할은 원문. */
export function accountRoleLabel(role: string | null | undefined): string {
  if (!role) return ''
  if (role === 'AGENCY') return t('auth.business')
  if (role === 'APPLICANT' || role === 'USER') return t('auth.applicant')
  return role
}

/** 국가 코드를 카탈로그 국가명으로. 카탈로그에 없으면 코드 그대로. */
export function countryNameLabel(code: string | null | undefined): string {
  if (!code) return ''
  const key = `countries.${code}`
  const label = t(key)
  return label && label !== key ? label : code
}

export function applicationStatusLabel(status: string): string {
  if (status === 'ACCEPTED') return t('status.accepted')
  if (status === 'REJECTED') return t('status.rejected')
  if (status === 'SUBMITTED') return t('status.submitted')
  if (status === 'REVIEWING' || status === 'REVIEWED') return t('status.reviewing')
  if (status === 'WITHDRAWN') return t('status.withdrawn')
  return status
}

export function agencyBoardStatusLabel(status: AgencyBoardStatus | string, label: Labeler = t): string {
  if (status === 'REVIEWING') return label('status.reviewing')
  if (status === 'APPROVED') return label('status.approved')
  if (status === 'REJECTED') return label('status.rejected')
  if (status === 'PENDING') return label('status.pending')
  if (status === 'WITHDRAWN') return label('status.withdrawn')
  return status
}

export function agencyConfirmMessage(status: AgencyBoardStatus, label: Labeler = t): string {
  if (status === 'APPROVED') return label('agency.confirmPass')
  if (status === 'REJECTED') return label('agency.confirmReject')
  if (status === 'REVIEWING') return label('agency.confirmReview')
  return label('agency.confirmChange')
}

export function applicationResultCopy(status: ApplicationStatus | string): string {
  if (status === 'ACCEPTED') return t('agency.resultAccepted')
  if (status === 'REJECTED') return t('agency.resultRejected')
  if (status === 'REVIEWING' || status === 'REVIEWED') return t('agency.resultReviewing')
  if (status === 'SUBMITTED') return t('agency.resultSubmitted')
  if (status === 'WITHDRAWN') return t('withdraw.result')
  return ''
}

export function roundSubmissionLabel(status: string | null | undefined): string {
  if (!status) return ''
  if (status === 'NOT_SUBMITTED') return t('status.notSubmitted')
  if (status === 'SUBMITTED') return t('status.submitted')
  if (status === 'UNDER_REVIEW') return t('status.underReview')
  if (status === 'PASSED') return t('status.roundPass')
  if (status === 'FAILED') return t('status.roundFail')
  if (status === 'SKIPPED') return t('status.skipped')
  return status
}

export function nationalityLabel(code: string | null | undefined, label: Labeler = t): string {
  if (code === 'KR') return label('nationality.KR')
  if (code === 'MN') return label('nationality.MN')
  if (code === 'JP') return label('nationality.JP')
  if (code === 'KH') return label('nationality.KH')
  if (code === 'UZ') return label('nationality.UZ')
  if (code === 'OTHER') return label('nationality.OTHER')
  return code ?? ''
}

export function snsPlatformLabel(platform: string, label: Labeler = t): string {
  if (platform === 'instagram') return 'Instagram'
  if (platform === 'tiktok') return 'TikTok'
  if (platform === 'youtube') return 'YouTube'
  if (platform === 'twitter') return 'X'
  if (platform === 'facebook') return 'Facebook'
  if (platform === 'other') return label('nationality.OTHER')
  return platform
}

export const ALLOWED_SNS_PLATFORMS = ['instagram', 'tiktok', 'youtube', 'twitter', 'facebook', 'other'] as const
export const ALLOWED_NATIONALITIES = ['KR', 'MN', 'JP', 'KH', 'UZ', 'OTHER'] as const
