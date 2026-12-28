/**
 * 캐스팅 1:1 스레드·면접 일정 공용 모델(웹·네이티브). '@/' import 없이 유지한다.
 */

export const INTERVIEW_STATUSES = ['PROPOSED', 'CONFIRMED', 'RESCHEDULE_REQUESTED', 'CANCELLED'] as const
export const INTERVIEW_MODES = ['ONLINE', 'OFFLINE'] as const
export const MAX_INTERVIEW_SLOTS = 5
export const WRITABLE_OFFER_STATUSES = ['SENT', 'READ', 'ACCEPTED'] as const

export type ThreadMessage = {
  id: string
  senderUserId: string
  senderRole: string
  body: string
  materialUrl: string | null
  materialLabel: string | null
  readAt: string | null
  createdAt: string | null
  mine: boolean
}

export type InterviewSlot = {
  id: string
  startsAt: string | null
  endsAt: string | null
}

export type InterviewSchedule = {
  id: string
  mode: string
  displayTimezone: string
  meetingUrl: string | null
  venueAddress: string | null
  notes: string | null
  status: string
  confirmedSlotId: string | null
  confirmedAt: string | null
  cancelledAt: string | null
  createdAt: string | null
  updatedAt: string | null
  version: number
  slots: InterviewSlot[]
}

export type CastingConversation = {
  offerId: string
  offerStatus: string
  writable: boolean
  minorApplicant: boolean
  guardianNoticeRequired: boolean
  contactRestricted: boolean
  unreadCount: number
  messages: ThreadMessage[]
  interviews: InterviewSchedule[]
}

const str = (v: unknown): string | null => (typeof v === 'string' && v.length > 0 ? v : null)

export function isHttpsUrl(raw: string | null | undefined): boolean {
  if (!raw) return false
  const value = raw.trim()
  if (!/^https:\/\/\S+$/i.test(value)) return false
  try {
    const url = new URL(value)
    return url.protocol === 'https:' && Boolean(url.hostname) && !url.username && !url.password
  } catch {
    return false
  }
}

export function canWriteThread(status: string | null | undefined, expired: boolean): boolean {
  return !expired && WRITABLE_OFFER_STATUSES.includes(status as (typeof WRITABLE_OFFER_STATUSES)[number])
}

export function parseConversation(raw: unknown): CastingConversation {
  const o = raw && typeof raw === 'object' ? (raw as Record<string, unknown>) : {}
  const messages = Array.isArray(o.messages) ? o.messages.map(parseMessage) : []
  const interviews = Array.isArray(o.interviews) ? o.interviews.map(parseSchedule) : []
  return {
    offerId: typeof o.offerId === 'string' ? o.offerId : '',
    offerStatus: typeof o.offerStatus === 'string' ? o.offerStatus : '',
    writable: o.writable === true,
    minorApplicant: o.minorApplicant === true,
    guardianNoticeRequired: o.guardianNoticeRequired === true,
    contactRestricted: o.contactRestricted === true,
    unreadCount: Number(o.unreadCount ?? 0) || 0,
    messages,
    interviews,
  }
}

function parseMessage(raw: unknown): ThreadMessage {
  const o = raw && typeof raw === 'object' ? (raw as Record<string, unknown>) : {}
  const url = str(o.materialUrl)
  return {
    id: typeof o.id === 'string' ? o.id : '',
    senderUserId: typeof o.senderUserId === 'string' ? o.senderUserId : '',
    senderRole: typeof o.senderRole === 'string' ? o.senderRole : '',
    body: typeof o.body === 'string' ? o.body : '',
    materialUrl: isHttpsUrl(url) ? url : null,
    materialLabel: str(o.materialLabel),
    readAt: str(o.readAt),
    createdAt: str(o.createdAt),
    mine: o.mine === true,
  }
}

function parseSchedule(raw: unknown): InterviewSchedule {
  const o = raw && typeof raw === 'object' ? (raw as Record<string, unknown>) : {}
  const meeting = str(o.meetingUrl)
  return {
    id: typeof o.id === 'string' ? o.id : '',
    mode: typeof o.mode === 'string' ? o.mode : '',
    displayTimezone: typeof o.displayTimezone === 'string' ? o.displayTimezone : 'UTC',
    meetingUrl: isHttpsUrl(meeting) ? meeting : null,
    venueAddress: str(o.venueAddress),
    notes: str(o.notes),
    status: typeof o.status === 'string' ? o.status : '',
    confirmedSlotId: str(o.confirmedSlotId),
    confirmedAt: str(o.confirmedAt),
    cancelledAt: str(o.cancelledAt),
    createdAt: str(o.createdAt),
    updatedAt: str(o.updatedAt),
    version: Number(o.version ?? 0) || 0,
    slots: Array.isArray(o.slots) ? o.slots.map(parseSlot) : [],
  }
}

function parseSlot(raw: unknown): InterviewSlot {
  const o = raw && typeof raw === 'object' ? (raw as Record<string, unknown>) : {}
  return {
    id: typeof o.id === 'string' ? o.id : '',
    startsAt: str(o.startsAt),
    endsAt: str(o.endsAt),
  }
}

export function viewerTimeZone(): string {
  try {
    return Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC'
  } catch {
    return 'UTC'
  }
}

export function formatInZone(iso: string | null, timeZone: string, locale: string): string {
  if (!iso) return ''
  const date = new Date(iso)
  if (Number.isNaN(date.getTime())) return ''
  try {
    return new Intl.DateTimeFormat(locale, {
      timeZone,
      year: 'numeric',
      month: 'short',
      day: 'numeric',
      hour: '2-digit',
      minute: '2-digit',
    }).format(date)
  } catch {
    return date.toISOString()
  }
}

/** datetime-local 벽시계 시각을 지정 시간대의 UTC ISO 로 바꾼다. */
export function zonedLocalToIso(local: string, timeZone: string): string | null {
  const match = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2})$/.exec(local)
  if (!match) return null
  const year = Number(match[1])
  const month = Number(match[2])
  const day = Number(match[3])
  const hour = Number(match[4])
  const minute = Number(match[5])
  const wallAsUtc = Date.UTC(year, month - 1, day, hour, minute)
  let instant = wallAsUtc
  for (let i = 0; i < 2; i++) {
    const offset = zoneOffsetMs(timeZone, instant)
    if (offset === null) return null
    instant = wallAsUtc - offset
  }
  return new Date(instant).toISOString()
}

function zoneOffsetMs(timeZone: string, instantMs: number): number | null {
  try {
    const parts = new Intl.DateTimeFormat('en-US', {
      timeZone,
      hourCycle: 'h23',
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
      second: '2-digit',
    }).formatToParts(new Date(instantMs))
    const read = (type: string) => Number(parts.find((part) => part.type === type)?.value)
    const hour = read('hour') % 24
    const asUtc = Date.UTC(read('year'), read('month') - 1, read('day'), hour, read('minute'), read('second'))
    return asUtc - instantMs
  } catch {
    return null
  }
}

export function openInterview(conversation: CastingConversation): InterviewSchedule | null {
  return conversation.interviews.find((item) => item.status !== 'CANCELLED') ?? null
}

/** 확정 버튼에 그 슬롯의 시각을 붙여, 여러 후보가 있어도 어느 시간인지 바로 알 수 있게 한다. */
export function slotConfirmLabel(action: string, startsAt: string | null, endsAt: string | null, timeZone: string, locale: string): string {
  const range = [formatInZone(startsAt, timeZone, locale), formatInZone(endsAt, timeZone, locale)].filter(Boolean).join(' – ')
  return range ? `${action} · ${range}` : action
}

/** 기존 일정을 고칠 때는 저장해 둔 표시 시간대를 쓰고, 새 제안만 기기 시간대로 시작한다. */
export function editingTimeZone(saved: string | null | undefined, fallback: string): string {
  const zone = saved?.trim()
  return zone ? zone : fallback
}
