import { useMutation, useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { Clipboard, Share, StyleSheet, Text, View } from 'react-native'
import { copyInviteLink } from '../src/features/invite/copyInviteLink'
import { useTranslation } from 'react-i18next'
import { apiRequest } from '../src/api/http'
import { RequireAuth } from '../src/auth/RequireAuth'
import { WEB_URL } from '../src/config/env'
import { normalizeLocale } from '../src/i18n/runtime'
import { Button } from '../src/ui/Button'
import { Screen } from '../src/ui/Screen'
import { colors } from '../src/theme/tokens'

type Dashboard = {
  code: string
  ledger: string
  rewardsEnabled: boolean
  invitedCount: number
  rewardedCount: number
  history: { milestone?: string; amount?: number; ledger?: string }[]
}

export default function InviteScreen() {
  const { t, i18n } = useTranslation()
  const [copied, setCopied] = useState(false)
  const query = useQuery({
    queryKey: ['referrals'],
    queryFn: () => apiRequest<Dashboard>('/me/referrals'),
  })
  const issue = useMutation({
    mutationFn: () => apiRequest<Dashboard>('/me/referrals/code', { method: 'POST' }),
    onSuccess: () => query.refetch(),
  })
  const locale = normalizeLocale(i18n.language)
  const link = query.data ? `${WEB_URL.replace(/\/+$/, '')}/${locale}/register?invite=${query.data.code}` : ''

  return (
    <RequireAuth>
      <Screen loading={query.isLoading}>
        <Text style={styles.title}>{t('invite.title')}</Text>
        <Text>{t('invite.subtitle')}</Text>
        {query.data ? (
          <View style={styles.stack}>
            <Text>{t('invite.yourCode')}: {query.data.code}</Text>
            <Text selectable>{link}</Text>
            <Button
              label={copied ? t('invite.copied') : t('invite.copy')}
              onPress={() => {
                void copyInviteLink(link, (value) => Clipboard.setString(value))
                  .then((ok) => {
                    if (ok) setCopied(true)
                  })
                  .catch(() => setCopied(false))
              }}
            />
            <Button variant="secondary" label={t('invite.share')} onPress={() => void Share.share({ message: link, title: t('invite.title') })} />
            <Button variant="secondary" label={t('invite.refreshCode')} loading={issue.isPending} onPress={() => issue.mutate()} />
            <Text>{t('invite.invitedCount', { n: query.data.invitedCount })}</Text>
            <Text>{t('invite.rewardedCount', { n: query.data.rewardedCount })}</Text>
            <Text>{query.data.rewardsEnabled ? t('invite.rewardsOn', { ledger: query.data.ledger }) : t('invite.rewardsOff')}</Text>
          </View>
        ) : (
          <Text>{t('invite.loadFailed')}</Text>
        )}
      </Screen>
    </RequireAuth>
  )
}

const styles = StyleSheet.create({
  title: { fontSize: 24, fontWeight: '700', color: colors.text },
  stack: { gap: 10, marginTop: 12 },
})
