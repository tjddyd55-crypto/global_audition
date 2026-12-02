import { StyleSheet, Text, View } from 'react-native'
import { useTranslation } from 'react-i18next'
import { Button } from '../../ui/Button'
import { colors } from '../../theme/tokens'
import type { CheckoutNotice, CheckoutRetry } from './iapCheckoutNotice'

type Props = {
  notices: CheckoutNotice[]
  onRetry: (action: CheckoutRetry) => void
}

/** 결제 상태 문구와 조회 재시도만 그린다. 구매 버튼은 호출하지 않는다. */
export function IapCheckoutStatus({ notices, onRetry }: Props) {
  const { t } = useTranslation()
  return (
    <View style={styles.stack}>
      {notices.map((notice) => (
        <View key={notice.id} style={styles.item}>
          <Text style={styles[notice.tone]}>{t(notice.messageKey, notice.values)}</Text>
          {notice.hintKey ? <Text style={styles.muted}>{t(notice.hintKey)}</Text> : null}
          {notice.retry ? (
            <Button label={t('common.retry')} variant="secondary" onPress={() => onRetry(notice.retry as CheckoutRetry)} />
          ) : null}
        </View>
      ))}
    </View>
  )
}

const styles = StyleSheet.create({
  stack: { gap: 8, marginBottom: 8 },
  item: { gap: 6 },
  info: { color: colors.infoText, marginBottom: 4 },
  warn: { color: colors.dangerText, marginBottom: 4 },
  pending: { color: colors.text, marginBottom: 4 },
  muted: { color: colors.muted, marginBottom: 4 },
})
