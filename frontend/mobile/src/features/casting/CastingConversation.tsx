import { useEffect, useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Linking, Pressable, StyleSheet, Text, TextInput, View } from 'react-native'
import { useTranslation } from 'react-i18next'
import { apiErrorCodeOf, castingApi } from '../../api/endpoints'
import { formatInZone, isHttpsUrl, openInterview, slotConfirmLabel, viewerTimeZone, type CastingConversation as ConversationModel, type InterviewSchedule, type InterviewSlot } from '../../../../web/src/shared/casting/thread'
import { Button } from '../../ui/Button'
import { colors, radius } from '../../theme/tokens'

export function CastingConversation({ offerId }: { offerId: string }) {
  const { t, i18n } = useTranslation()
  const qc = useQueryClient()
  const [error, setError] = useState('')
  const thread = useQuery({ queryKey: ['me', 'casting-thread', offerId], queryFn: () => castingApi.thread(offerId), enabled: Boolean(offerId) })

  useEffect(() => {
    if (!thread.data || thread.data.unreadCount === 0) return
    castingApi
      .markRead(offerId)
      .then((next) => qc.setQueryData(['me', 'casting-thread', offerId], next))
      .catch(() => undefined)
  }, [thread.data, offerId, qc])

  const fail = (e: unknown) => {
    const local = e instanceof Error && /^[A-Z][A-Z0-9_]+$/.test(e.message) ? e.message : ''
    const code = apiErrorCodeOf(e) || local
    setError(i18n.exists(`casting.error.${code}`) ? t(`casting.error.${code}`) : t('casting.error.generic'))
  }
  const done = (next: ConversationModel) => {
    setError('')
    qc.setQueryData(['me', 'casting-thread', offerId], next)
  }

  if (thread.isLoading) return <Text style={styles.meta}>{t('casting.thread.loading')}</Text>
  if (!thread.data) return <Text style={styles.err}>{t('casting.thread.loadFailed')}</Text>
  const data = thread.data
  const zone = viewerTimeZone()
  const schedule = openInterview(data)

  return (
    <View style={styles.box}>
      {data.guardianNoticeRequired ? <Text style={styles.warn}>{t('casting.thread.guardianNotice')}</Text> : null}
      {data.contactRestricted ? <Text style={styles.meta}>{t('casting.thread.contactRestricted')}</Text> : null}
      {!data.writable ? <Text style={styles.meta}>{t('casting.thread.closed')}</Text> : null}
      <Text style={styles.title}>{t('casting.thread.title')}</Text>
      {data.messages.length === 0 ? <Text style={styles.meta}>{t('casting.thread.empty')}</Text> : null}
      {data.messages.map((message) => (
        <View key={message.id} style={[styles.bubble, message.mine ? styles.mine : null]}>
          <Text style={styles.meta}>
            {message.mine ? t('casting.thread.you') : t('casting.thread.them')} · {message.readAt ? t('casting.thread.read') : t('casting.thread.unread')}
          </Text>
          <Text style={styles.body}>{message.body}</Text>
          {message.materialUrl && isHttpsUrl(message.materialUrl) ? (
            <Pressable onPress={() => Linking.openURL(message.materialUrl!)} accessibilityRole="link">
              <Text style={styles.link}>{message.materialLabel || t('casting.thread.materialLink')}</Text>
            </Pressable>
          ) : null}
        </View>
      ))}
      {data.writable ? <Composer offerId={offerId} onDone={done} onError={fail} /> : null}
      <Text style={styles.title}>{t('casting.thread.interviewTitle')}</Text>
      <Text style={styles.meta}>
        {t('casting.thread.localTime')}: {zone}
      </Text>
      {schedule ? <ScheduleCard schedule={schedule} zone={zone} locale={i18n.language} /> : <Text style={styles.meta}>{t('casting.thread.noSchedule')}</Text>}
      {data.writable && schedule?.status === 'PROPOSED' ? (
        <ApplicantSlots offerId={offerId} schedule={schedule} zone={zone} locale={i18n.language} onDone={done} onError={fail} />
      ) : null}
      {error ? <Text style={styles.err}>{error}</Text> : null}
    </View>
  )
}

function Composer({ offerId, onDone, onError }: { offerId: string; onDone: (next: ConversationModel) => void; onError: (e: unknown) => void }) {
  const { t } = useTranslation()
  const [body, setBody] = useState('')
  const [url, setUrl] = useState('')
  const [label, setLabel] = useState('')
  const send = useMutation({
    mutationFn: () => {
      const material = url.trim() || null
      if (material && !isHttpsUrl(material)) {
        return Promise.reject(new Error('MATERIAL_URL_INVALID'))
      }
      return castingApi.postMessage(offerId, body, material, label.trim() || null)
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
    <View style={styles.gap}>
      <TextInput style={styles.input} value={body} onChangeText={setBody} multiline maxLength={2000} placeholder={t('casting.thread.placeholder')} accessibilityLabel={t('casting.thread.placeholder')} />
      <TextInput style={styles.input} value={url} onChangeText={setUrl} autoCapitalize="none" placeholder={t('casting.thread.materialUrl')} accessibilityLabel={t('casting.thread.materialUrl')} />
      <TextInput style={styles.input} value={label} onChangeText={setLabel} maxLength={80} placeholder={t('casting.thread.materialLabel')} accessibilityLabel={t('casting.thread.materialLabel')} />
      <Button label={t('casting.thread.send')} loading={send.isPending} onPress={() => send.mutate()} />
    </View>
  )
}

function ScheduleCard({ schedule, zone, locale }: { schedule: InterviewSchedule; zone: string; locale: string }) {
  const { t } = useTranslation()
  return (
    <View style={styles.gap}>
      <Text style={styles.body}>
        {t(`casting.thread.status.${schedule.status}`)} · {schedule.mode === 'ONLINE' ? t('casting.thread.online') : t('casting.thread.offline')}
      </Text>
      {schedule.meetingUrl ? (
        <Pressable onPress={() => Linking.openURL(schedule.meetingUrl!)} accessibilityRole="link">
          <Text style={styles.link}>{t('casting.thread.meetingUrl')}</Text>
        </Pressable>
      ) : null}
      {schedule.venueAddress ? <Text style={styles.body}>{schedule.venueAddress}</Text> : null}
      {schedule.notes ? <Text style={styles.meta}>{schedule.notes}</Text> : null}
      {schedule.slots.map((slot: InterviewSlot) => (
        <Text key={slot.id} style={styles.body}>
          {formatInZone(slot.startsAt, zone, locale)} – {formatInZone(slot.endsAt, zone, locale)}
          {schedule.confirmedSlotId === slot.id ? ` · ${t('casting.thread.confirmed')}` : ''}
        </Text>
      ))}
    </View>
  )
}

function ApplicantSlots({
  offerId,
  schedule,
  zone,
  locale,
  onDone,
  onError,
}: {
  offerId: string
  schedule: InterviewSchedule
  zone: string
  locale: string
  onDone: (next: ConversationModel) => void
  onError: (e: unknown) => void
}) {
  const { t } = useTranslation()
  const confirm = useMutation({
    mutationFn: (slotId: string) => castingApi.confirmInterview(offerId, schedule.id, slotId),
    onSuccess: onDone,
    onError,
  })
  const reschedule = useMutation({
    mutationFn: () => castingApi.requestReschedule(offerId, schedule.id),
    onSuccess: onDone,
    onError,
  })
  return (
    <View style={styles.gap}>
      {schedule.slots.map((slot: InterviewSlot) => (
        <Button
          key={slot.id}
          label={slotConfirmLabel(t('casting.thread.confirmSlot'), slot.startsAt, slot.endsAt, zone, locale)}
          loading={confirm.isPending}
          onPress={() => confirm.mutate(slot.id)}
        />
      ))}
      <Button label={t('casting.thread.requestReschedule')} variant="secondary" loading={reschedule.isPending} onPress={() => reschedule.mutate()} />
    </View>
  )
}

const styles = StyleSheet.create({
  box: { gap: 8, borderWidth: 1, borderColor: colors.border, borderRadius: radius.card, padding: 12, backgroundColor: colors.surface },
  gap: { gap: 8 },
  title: { fontWeight: '800', color: colors.text, fontSize: 16 },
  meta: { color: colors.muted, fontSize: 13, lineHeight: 19 },
  body: { color: colors.text, fontSize: 14, lineHeight: 20 },
  bubble: { backgroundColor: colors.bg, borderRadius: radius.card, padding: 10, gap: 4 },
  mine: { backgroundColor: '#f5f3ff' },
  link: { color: colors.purple, textDecorationLine: 'underline' },
  warn: { color: colors.warnText, backgroundColor: colors.warnBg, borderRadius: radius.card, padding: 10 },
  err: { color: colors.dangerText, backgroundColor: colors.dangerBg, borderRadius: radius.card, padding: 10 },
  input: { borderWidth: 1, borderColor: colors.inputBorder, borderRadius: radius.input, padding: 10, minHeight: 44, color: colors.text },
})
