'use client'

import { Link } from '@/i18n.config'
import { useTranslations } from 'next-intl'

export default function Footer() {
  const t = useTranslations('footer')
  return (
    <footer className="mt-auto border-t border-[#E5E7EB] bg-white">
      <div className="footer-bottom flex flex-wrap items-center justify-center gap-x-4 gap-y-2 px-4 py-3 text-sm text-neutral-600">
        <Link href="/privacy" className="hover:text-neutral-900 underline-offset-2 hover:underline">
          {t('privacy')}
        </Link>
        <Link href="/terms" className="hover:text-neutral-900 underline-offset-2 hover:underline">
          {t('terms')}
        </Link>
        <Link href="/account-deletion" className="hover:text-neutral-900 underline-offset-2 hover:underline">
          {t('accountDeletion')}
        </Link>
        <Link href="/support" className="hover:text-neutral-900 underline-offset-2 hover:underline">
          {t('support')}
        </Link>
        <span className="text-neutral-400">·</span>
        <span>© 2026 Global Audition. All rights reserved.</span>
      </div>
    </footer>
  )
}