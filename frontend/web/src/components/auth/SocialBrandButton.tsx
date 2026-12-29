'use client'

import type { SocialProvider } from '@/shared/auth/socialLogin'
import { AppleLogoIcon, FacebookFIcon, GoogleGIcon } from './SocialBrandIcons'

const BUTTON_BASE =
  'flex h-11 w-full items-center justify-center gap-2.5 rounded-md px-3 text-sm font-medium transition-colors disabled:opacity-60'

const PROVIDER_CLASS: Record<SocialProvider, string> = {
  GOOGLE: 'border border-[#DADCE0] bg-white text-[#1F1F1F] hover:bg-[#F8F9FA] disabled:hover:bg-white',
  APPLE: 'bg-black text-white hover:bg-[#1A1A1A] disabled:hover:bg-black',
  FACEBOOK: 'bg-[#1877F2] text-white hover:bg-[#166FE5] disabled:hover:bg-[#1877F2]',
}

type Props = {
  provider: SocialProvider
  label: string
  disabled?: boolean
  onClick: () => void
}

export function SocialBrandButton({ provider, label, disabled, onClick }: Props) {
  return (
    <button
      type="button"
      disabled={disabled}
      onClick={onClick}
      className={`${BUTTON_BASE} ${PROVIDER_CLASS[provider]}`}
      data-testid={`social-brand-${provider.toLowerCase()}`}
    >
      <SocialBrandMark provider={provider} />
      <span>{label}</span>
    </button>
  )
}

function SocialBrandMark({ provider }: { provider: SocialProvider }) {
  if (provider === 'GOOGLE') return <GoogleGIcon />
  if (provider === 'APPLE') return <AppleLogoIcon />
  return <FacebookFIcon />
}
