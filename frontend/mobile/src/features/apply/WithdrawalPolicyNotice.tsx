import { useQuery } from '@tanstack/react-query'
import { StyleSheet, Text, View } from 'react-native'
import { useTranslation } from 'react-i18next'
import { apiRequest } from '../../api/http'
import { colors } from '../../theme/tokens'
import { withdrawalPolicyNotice, type WithdrawalPolicy } from './withdrawCopy'

export function useWithdrawalPolicy(auditionId: string | undefined) {
  return useQuery({
    queryKey: ['auditions', auditionId, 'withdrawal-policy'],
    queryFn: () => apiRequest<WithdrawalPolicy>(`/public/auditions/${auditionId}/withdrawal-policy`),
    enabled: !!auditionId,
    staleTime: 5 * 60_000,
  })
}

/** 철회·환불 사전 안내(오디션 상세 하단·지원 화면 결제 확인 전). */
export function WithdrawalPolicyNotice({ auditionId }: { auditionId: string | undefined }) {
  const { t } = useTranslation()
  const policy = useWithdrawalPolicy(auditionId)
  const text = withdrawalPolicyNotice(policy.data, t as never)
  if (!text) return null
  return (
    <View style={styles.box} testID="withdrawal-policy-notice">
      <Text style={styles.title}>{t('withdraw.policyTitle')}</Text>
      <Text style={styles.body}>{text}</Text>
    </View>
  )
}

const styles = StyleSheet.create({
  box: { borderRadius: 10, borderWidth: 1, borderColor: colors.border, padding: 10, gap: 4 },
  title: { fontSize: 13, fontWeight: '700', color: colors.text },
  body: { fontSize: 12, lineHeight: 18, color: colors.muted },
})
