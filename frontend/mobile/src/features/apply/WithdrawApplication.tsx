import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { StyleSheet, Text, View } from 'react-native'
import { useTranslation } from 'react-i18next'
import { apiRequest } from '../../api/http'
import { queryKeys } from '../../api/queryKeys'
import { Button } from '../../ui/Button'
import { ConfirmDialog } from '../../ui/ConfirmDialog'
import { colors } from '../../theme/tokens'
import { withdrawConfirmMessage, withdrawResultMessage, type WithdrawalPreview, type WithdrawalResult } from './withdrawCopy'

/** 지원자 본인 철회. 확인 창에서 환불 여부(서버 판정)를 먼저 보여 주고, 실행 후 결과를 알린다. */
export function WithdrawApplication({ applicationId, status }: { applicationId: string; status: string }) {
  const { t } = useTranslation()
  const client = useQueryClient()
  const [open, setOpen] = useState(false)
  const [result, setResult] = useState<string | null>(null)
  const withdrawn = status === 'WITHDRAWN'
  const preview = useQuery({
    queryKey: ['me', 'applications', applicationId, 'withdrawal'],
    queryFn: () => apiRequest<WithdrawalPreview>(`/me/applications/${applicationId}/withdrawal`),
    enabled: open && !withdrawn,
  })
  const run = useMutation({
    mutationFn: () => apiRequest<WithdrawalResult>(`/me/applications/${applicationId}/withdrawal`, { method: 'POST' }),
    onSuccess: (r) => {
      setOpen(false)
      setResult(withdrawResultMessage(r, t))
      void client.invalidateQueries({ queryKey: queryKeys.myApplications })
      void client.invalidateQueries({ queryKey: queryKeys.myApplication(applicationId) })
      void client.invalidateQueries({ queryKey: queryKeys.creditBalance })
      void client.invalidateQueries({ queryKey: ['points'] })
    },
    onError: () => {
      setOpen(false)
      setResult(t('withdraw.failed'))
    },
  })
  if (withdrawn) {
    return (
      <View style={styles.box} testID="withdrawn-note">
        <Text style={styles.note}>{result ?? t('withdraw.withdrawnNote')}</Text>
      </View>
    )
  }
  return (
    <View style={styles.box}>
      {result ? <Text style={styles.note}>{result}</Text> : null}
      <Button label={t('withdraw.action')} variant="secondary" onPress={() => { setResult(null); setOpen(true) }} />
      <ConfirmDialog
        visible={open && preview.isSuccess}
        message={preview.data ? withdrawConfirmMessage(preview.data, t) : ''}
        confirmLabel={t('withdraw.confirm')}
        cancelLabel={t('withdraw.cancel')}
        danger
        loading={run.isPending}
        onCancel={() => setOpen(false)}
        onConfirm={() => run.mutate()}
      />
      {open && preview.isError ? <Text style={styles.note}>{t('withdraw.failed')}</Text> : null}
    </View>
  )
}

const styles = StyleSheet.create({
  box: { gap: 8, marginTop: 16 },
  note: { color: colors.muted, fontSize: 14 },
})
