import { ActivityIndicator, Pressable, StyleSheet, Text, View } from 'react-native'
import { radius, touch } from '../../theme/tokens'
import type { SocialProvider } from './socialAuth'
import { AppleLogoIcon, FacebookFIcon, GoogleGIcon } from './SocialBrandIcons'

const ICON_LABEL_GAP = 10

const PROVIDER_THEME: Record<
  SocialProvider,
  { background: string; pressed: string; text: string; border: string; spinner: string }
> = {
  GOOGLE: {
    background: '#FFFFFF',
    pressed: '#F8F9FA',
    text: '#1F1F1F',
    border: '#DADCE0',
    spinner: '#1F1F1F',
  },
  APPLE: {
    background: '#000000',
    pressed: '#1A1A1A',
    text: '#FFFFFF',
    border: '#000000',
    spinner: '#FFFFFF',
  },
  FACEBOOK: {
    background: '#1877F2',
    pressed: '#166FE5',
    text: '#FFFFFF',
    border: '#1877F2',
    spinner: '#FFFFFF',
  },
}

type Props = {
  provider: SocialProvider
  label: string
  onPress: () => void
  disabled?: boolean
  loading?: boolean
  testID?: string
}

export function SocialBrandButton({ provider, label, onPress, disabled, loading, testID }: Props) {
  const theme = PROVIDER_THEME[provider]
  const isDisabled = Boolean(disabled || loading)

  return (
    <Pressable
      onPress={onPress}
      disabled={isDisabled}
      accessibilityRole="button"
      accessibilityLabel={label}
      testID={testID ?? `social-brand-${provider.toLowerCase()}`}
      style={({ pressed }) => [
        styles.button,
        {
          backgroundColor: pressed && !isDisabled ? theme.pressed : theme.background,
          borderColor: theme.border,
        },
        isDisabled && styles.disabled,
      ]}
    >
      {loading ? (
        <ActivityIndicator color={theme.spinner} />
      ) : (
        <View style={styles.content}>
          <SocialBrandMark provider={provider} />
          <Text style={[styles.label, { color: theme.text }]}>{label}</Text>
        </View>
      )}
    </Pressable>
  )
}

function SocialBrandMark({ provider }: { provider: SocialProvider }) {
  if (provider === 'GOOGLE') return <GoogleGIcon />
  if (provider === 'APPLE') return <AppleLogoIcon />
  return <FacebookFIcon />
}

const styles = StyleSheet.create({
  button: {
    minHeight: touch.min,
    borderRadius: radius.button,
    borderWidth: 1,
    alignItems: 'center',
    justifyContent: 'center',
    paddingHorizontal: 16,
  },
  content: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: ICON_LABEL_GAP,
  },
  label: {
    fontWeight: '600',
    fontSize: 14,
    textAlign: 'center',
    flexShrink: 1,
  },
  disabled: { opacity: 0.55 },
})
