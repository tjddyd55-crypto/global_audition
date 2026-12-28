'use client'

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useEffect, useState } from 'react'
import { agencyCastingApi, myCastingApi, type InterviewSlotDraft } from '@/shared/api/casting'
import {
  MAX_INTERVIEW_SLOTS,
  editingTimeZone,
  formatInZone,
  isHttpsUrl,
  openInterview,
  slotConfirmLabel,
  viewerTimeZone,
  zonedLocalToIso,
  type CastingConversation,
  type InterviewSchedule,
} from '@/shared/casting/thread'
import { apiErrorCode } from '@/shared/channel/apiErrorCode'

type Side = 'agency' | 'applicant'

type Props = {
  offerId: string
  side: Side
  locale: string
  t: (key: string) => string
  errorText: (code: string) => string
}

export function CastingConversationPanel({ offerId, side, locale, t, errorText }: Props) {
  const qc = useQueryClient()
  const [error, setError] = useState('')
  const queryKey = [side, 'casting-thread', offerId]
  const thread = useQuery({
    queryKey,
    queryFn: () => (side === 'agency' ? agencyCastingApi.thread(offerId) : myCastingApi.thread(offerId)),
    enabled: Boolean(offerId),
  })

  useEffect(() => {
    if (!thread.data || thread.data.unreadCount === 0) return
    const mark = side === 'agency' ? agencyCastingApi.markRead : myCastingApi.markRead
    mark(offerId)
      .then((next) => qc.setQueryData(queryKey, next))
      .catch(() => undefined)
  }, [thread.data, offerId, side, qc])

  const refresh = (next: CastingConversation) => {
    setError('')
    qc.setQueryData(queryKey, next)
  }
  const fail = (e: unknown) => {
    const local = e instanceof Error && /^[A-Z][A-Z0-9_]+$/.test(e.message) ? e.message : ''
    setError(errorText(local || apiErrorCode(e)))
  }

  if (thread.isLoading) return <p className="text-sm text-neutral-500">{t('thread.loading')}</p>
  if (thread.isError || !thread.data) return <p className="text-sm text-red-600">{t('thread.loadFailed')}</p>

  const data = thread.data
  return (
    <div className="flex flex-col gap-4" data-testid="casting-thread">
      {data.guardianNoticeRequired ? (
        <p className="rounded-lg bg-amber-50 p-3 text-sm text-amber-950" role="note">
          {t('thread.guardianNotice')}
        </p>
      ) : null}
      {data.contactRestricted ? <p className="text-sm text-neutral-600">{t('thread.contactRestricted')}</p> : null}
      {!data.writable ? <p className="text-sm text-neutral-600">{t('thread.closed')}</p> : null}
      <MessageList data={data} locale={locale} t={t} />
      {data.writable ? <Composer offerId={offerId} side={side} t={t} onDone={refresh} onError={fail} /> : null}
      <InterviewSection
        offerId={offerId}
        side={side}
        locale={locale}
        t={t}
        data={data}
        onDone={refresh}
        onError={fail}
      />
      {error ? (
        <p className="text-sm text-red-600" role="alert">
          {error}
        </p>
      ) : null}
    </div>
  )
}

function MessageList({ data, locale, t }: { data: CastingConversation; locale: string; t: (key: string) => string }) {
  return (
    <section className="rounded-xl border border-neutral-200 bg-white p-4">
      <h3 className="text-sm font-semibold">{t('thread.title')}</h3>
      {data.messages.length === 0 ? <p className="mt-2 text-sm text-neutral-500">{t('thread.empty')}</p> : null}
      <ol className="mt-3 flex flex-col gap-2">
        {data.messages.map((message) => (
          <li key={message.id} className={`rounded-lg p-3 text-sm ${message.mine ? 'bg-violet-50' : 'bg-neutral-50'}`}>
            <p className="text-xs text-neutral-500">
              {message.mine ? t('thread.you') : t('thread.them')}
              {message.createdAt ? ` · ${new Date(message.createdAt).toLocaleString(locale)}` : ''}
              {' · '}
              {message.readAt ? t('thread.read') : t('thread.unread')}
            </p>
            <p className="mt-1 whitespace-pre-wrap break-words">{message.body}</p>
            {message.materialUrl ? (
              <a className="mt-1 inline-block text-violet-700 underline" href={message.materialUrl} target="_blank" rel="noopener noreferrer">
                {message.materialLabel || t('thread.materialLink')}
              </a>
            ) : null}
          </li>
        ))}
      </ol>
    </section>
  )
}

function Composer({
  offerId,
  side,
  t,
  onDone,
  onError,
}: {
  offerId: string
  side: Side
  t: (key: string) => string
  onDone: (next: CastingConversation) => void
  onError: (e: unknown) => void
}) {
  const [body, setBody] = useState('')
  const [url, setUrl] = useState('')
  const [label, setLabel] = useState('')
  const send = useMutation({
    mutationFn: () => {
      const material = url.trim() ? url.trim() : null
      if (material && !isHttpsUrl(material)) return Promise.reject(new Error('MATERIAL_URL_INVALID'))
      const post = side === 'agency' ? agencyCastingApi.postMessage : myCastingApi.postMessage
      return post(offerId, body, material, label.trim() || null)
    },
    onSuccess: (next) => {
      setBody('')
      setUrl('')
      setLabel('')
      onDone(next)
    },
    onError,
  })
  return (
    <form
      className="flex flex-col gap-2 rounded-xl border border-neutral-200 p-4"
      onSubmit={(event) => {
        event.preventDefault()
        send.mutate()
      }}
    >
      <label className="text-sm">
        {t('thread.placeholder')}
        <textarea className="mt-1 block w-full rounded-md border border-neutral-300 p-2" rows={3} maxLength={2000} value={body} onChange={(e) => setBody(e.target.value)} />
      </label>
      <label className="text-sm">
        {t('thread.materialUrl')}
        <input className="mt-1 block w-full rounded-md border border-neutral-300 p-2" value={url} onChange={(e) => setUrl(e.target.value)} />
      </label>
      <label className="text-sm">
        {t('thread.materialLabel')}
        <input className="mt-1 block w-full rounded-md border border-neutral-300 p-2" maxLength={80} value={label} onChange={(e) => setLabel(e.target.value)} />
      </label>
      <button type="submit" className="self-start rounded-lg bg-neutral-900 px-3 py-2 text-sm font-semibold text-white" disabled={send.isPending || !body.trim()}>
        {t('thread.send')}
      </button>
    </form>
  )
}

function InterviewSection(props: {
  offerId: string
  side: Side
  locale: string
  t: (key: string) => string
  data: CastingConversation
  onDone: (next: CastingConversation) => void
  onError: (e: unknown) => void
}) {
  const current = openInterview(props.data)
  const zone = viewerTimeZone()
  return (
    <section className="rounded-xl border border-neutral-200 bg-white p-4" data-testid="casting-interview">
      <h3 className="text-sm font-semibold">{props.t('thread.interviewTitle')}</h3>
      <p className="mt-1 text-xs text-neutral-500">
        {props.t('thread.localTime')}: {zone}
      </p>
      {current ? <ScheduleCard schedule={current} locale={props.locale} zone={zone} t={props.t} /> : <p className="mt-2 text-sm text-neutral-500">{props.t('thread.noSchedule')}</p>}
      {props.side === 'applicant' && current?.status === 'PROPOSED' && props.data.writable ? (
        <ApplicantActions
          offerId={props.offerId}
          schedule={current}
          locale={props.locale}
          zone={zone}
          t={props.t}
          onDone={props.onDone}
          onError={props.onError}
        />
      ) : null}
      {props.side === 'agency' && props.data.writable ? (
        <AgencyScheduleForm offerId={props.offerId} current={current} t={props.t} onDone={props.onDone} onError={props.onError} />
      ) : null}
    </section>
  )
}

function ScheduleCard({
  schedule,
  locale,
  zone,
  t,
}: {
  schedule: InterviewSchedule
  locale: string
  zone: string
  t: (key: string) => string
}) {
  return (
    <div className="mt-2 flex flex-col gap-1 text-sm">
      <p>
        {t(`thread.status.${schedule.status}`)} · {schedule.mode === 'ONLINE' ? t('thread.online') : t('thread.offline')}
      </p>
      {schedule.meetingUrl ? (
        <a className="text-violet-700 underline" href={schedule.meetingUrl} target="_blank" rel="noopener noreferrer">
          {t('thread.meetingUrl')}
        </a>
      ) : null}
      {schedule.venueAddress ? <p>{schedule.venueAddress}</p> : null}
      {schedule.notes ? <p className="text-neutral-600">{schedule.notes}</p> : null}
      <ul className="mt-1 flex flex-col gap-1">
        {schedule.slots.map((slot) => (
          <li key={slot.id}>
            {formatInZone(slot.startsAt, zone, locale)} – {formatInZone(slot.endsAt, zone, locale)}
            {schedule.confirmedSlotId === slot.id ? ` · ${t('thread.confirmed')}` : ''}
          </li>
        ))}
      </ul>
      <p className="text-xs text-neutral-500">
        {t('thread.timezone')}: {schedule.displayTimezone}
      </p>
    </div>
  )
}

function ApplicantActions({
  offerId,
  schedule,
  locale,
  zone,
  t,
  onDone,
  onError,
}: {
  offerId: string
  schedule: InterviewSchedule
  locale: string
  zone: string
  t: (key: string) => string
  onDone: (next: CastingConversation) => void
  onError: (e: unknown) => void
}) {
  const confirm = useMutation({
    mutationFn: (slotId: string) => myCastingApi.confirmInterview(offerId, schedule.id, slotId),
    onSuccess: onDone,
    onError,
  })
  const reschedule = useMutation({
    mutationFn: () => myCastingApi.requestReschedule(offerId, schedule.id),
    onSuccess: onDone,
    onError,
  })
  return (
    <div className="mt-3 flex flex-col gap-2">
      {schedule.slots.map((slot) => (
        <button
          key={slot.id}
          type="button"
          className="self-start rounded-md border border-violet-300 px-3 py-1.5 text-sm"
          disabled={confirm.isPending}
          onClick={() => confirm.mutate(slot.id)}
        >
          {slotConfirmLabel(t('thread.confirmSlot'), slot.startsAt, slot.endsAt, zone, locale)}
        </button>
      ))}
      <button type="button" className="self-start text-sm underline" disabled={reschedule.isPending} onClick={() => reschedule.mutate()}>
        {t('thread.requestReschedule')}
      </button>
    </div>
  )
}

function AgencyScheduleForm({
  offerId,
  current,
  t,
  onDone,
  onError,
}: {
  offerId: string
  current: InterviewSchedule | null
  t: (key: string) => string
  onDone: (next: CastingConversation) => void
  onError: (e: unknown) => void
}) {
  const [mode, setMode] = useState<'ONLINE' | 'OFFLINE'>('ONLINE')
  const [timezone, setTimezone] = useState(editingTimeZone(current?.displayTimezone, viewerTimeZone()))
  useEffect(() => {
    setTimezone(editingTimeZone(current?.displayTimezone, viewerTimeZone()))
  }, [current?.displayTimezone])
  const [meetingUrl, setMeetingUrl] = useState('')
  const [venue, setVenue] = useState('')
  const [notes, setNotes] = useState('')
  const [slots, setSlots] = useState([{ start: '', end: '' }])

  const cancel = useMutation({
    mutationFn: () => agencyCastingApi.cancelInterview(offerId, current!.id),
    onSuccess: onDone,
    onError,
  })
  const save = useMutation({
    mutationFn: () => {
      const drafted = toSlotDrafts(slots, timezone)
      if (!drafted) return Promise.reject(new Error('INTERVIEW_SLOT_BOUNDS'))
      if (current && (current.status === 'PROPOSED' || current.status === 'RESCHEDULE_REQUESTED')) {
        return agencyCastingApi.replaceSlots(offerId, current.id, drafted)
      }
      return agencyCastingApi.proposeInterview(offerId, {
        mode,
        displayTimezone: timezone,
        meetingUrl: mode === 'ONLINE' ? meetingUrl.trim() : null,
        venueAddress: mode === 'OFFLINE' ? venue.trim() : null,
        notes: notes.trim() || null,
        slots: drafted,
      })
    },
    onSuccess: onDone,
    onError,
  })

  const editing = !current || current.status === 'PROPOSED' || current.status === 'RESCHEDULE_REQUESTED'
  return (
    <div className="mt-3 flex flex-col gap-2 border-t border-neutral-100 pt-3">
      {current && current.status !== 'CANCELLED' ? (
        <button type="button" className="self-start text-sm text-red-700 underline" disabled={cancel.isPending} onClick={() => cancel.mutate()}>
          {t('thread.cancelSchedule')}
        </button>
      ) : null}
      {editing && (!current || current.status !== 'CONFIRMED') ? (
        <>
          {!current ? <ModeFields mode={mode} setMode={setMode} meetingUrl={meetingUrl} setMeetingUrl={setMeetingUrl} venue={venue} setVenue={setVenue} notes={notes} setNotes={setNotes} timezone={timezone} setTimezone={setTimezone} t={t} /> : (
            <label className="text-sm">
              {t('thread.timezone')}
              <input className="mt-1 block w-full rounded-md border p-2" value={timezone} onChange={(e) => setTimezone(e.target.value)} aria-label={t('thread.timezone')} />
            </label>
          )}
          <SlotFields slots={slots} setSlots={setSlots} t={t} />
          <button type="button" className="self-start rounded-md bg-violet-700 px-3 py-1.5 text-sm text-white" disabled={save.isPending} onClick={() => save.mutate()}>
            {current ? t('thread.replaceSlots') : t('thread.propose')}
          </button>
        </>
      ) : null}
    </div>
  )
}

function ModeFields(props: {
  mode: 'ONLINE' | 'OFFLINE'
  setMode: (mode: 'ONLINE' | 'OFFLINE') => void
  meetingUrl: string
  setMeetingUrl: (v: string) => void
  venue: string
  setVenue: (v: string) => void
  notes: string
  setNotes: (v: string) => void
  timezone: string
  setTimezone: (v: string) => void
  t: (key: string) => string
}) {
  return (
    <>
      <label className="text-sm">
        {props.t('thread.mode')}
        <select className="mt-1 block rounded-md border p-2" value={props.mode} onChange={(e) => props.setMode(e.target.value as 'ONLINE' | 'OFFLINE')}>
          <option value="ONLINE">{props.t('thread.online')}</option>
          <option value="OFFLINE">{props.t('thread.offline')}</option>
        </select>
      </label>
      <label className="text-sm">
        {props.t('thread.timezone')}
        <input className="mt-1 block w-full rounded-md border p-2" value={props.timezone} onChange={(e) => props.setTimezone(e.target.value)} />
      </label>
      {props.mode === 'ONLINE' ? (
        <label className="text-sm">
          {props.t('thread.meetingUrl')}
          <input className="mt-1 block w-full rounded-md border p-2" value={props.meetingUrl} onChange={(e) => props.setMeetingUrl(e.target.value)} />
        </label>
      ) : (
        <label className="text-sm">
          {props.t('thread.venue')}
          <input className="mt-1 block w-full rounded-md border p-2" value={props.venue} onChange={(e) => props.setVenue(e.target.value)} />
        </label>
      )}
      <label className="text-sm">
        {props.t('thread.notes')}
        <input className="mt-1 block w-full rounded-md border p-2" value={props.notes} onChange={(e) => props.setNotes(e.target.value)} />
      </label>
    </>
  )
}

function SlotFields({
  slots,
  setSlots,
  t,
}: {
  slots: { start: string; end: string }[]
  setSlots: (slots: { start: string; end: string }[]) => void
  t: (key: string) => string
}) {
  return (
    <div className="flex flex-col gap-2">
      {slots.map((slot, index) => (
        <div key={index} className="flex flex-wrap gap-2">
          <input type="datetime-local" className="rounded-md border p-2 text-sm" value={slot.start} onChange={(e) => setSlots(slots.map((row, i) => (i === index ? { ...row, start: e.target.value } : row)))} />
          <input type="datetime-local" className="rounded-md border p-2 text-sm" value={slot.end} onChange={(e) => setSlots(slots.map((row, i) => (i === index ? { ...row, end: e.target.value } : row)))} />
        </div>
      ))}
      {slots.length < MAX_INTERVIEW_SLOTS ? (
        <button type="button" className="self-start text-sm underline" onClick={() => setSlots([...slots, { start: '', end: '' }])}>
          {t('thread.addSlot')}
        </button>
      ) : null}
    </div>
  )
}

function toSlotDrafts(slots: { start: string; end: string }[], timezone: string): InterviewSlotDraft[] | null {
  const drafts: InterviewSlotDraft[] = []
  for (const slot of slots) {
    const startsAt = zonedLocalToIso(slot.start, timezone)
    const endsAt = zonedLocalToIso(slot.end, timezone)
    if (!startsAt || !endsAt) return null
    drafts.push({ startsAt, endsAt })
  }
  return drafts.length > 0 ? drafts : null
}
