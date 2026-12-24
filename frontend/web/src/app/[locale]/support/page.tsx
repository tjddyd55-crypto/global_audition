import type { Metadata } from 'next'
import { Link } from '@/i18n.config'
import { fetchLegalOperator } from '@/shared/legal/operatorClient'
import { isUiLocale } from '@/shared/i18n/uiLocales'
import { CARD_BASE } from '@/shared/ui/specClasses'
import { getTranslations } from 'next-intl/server'

type Props = { params: { locale: string } }

export const metadata: Metadata = {
  robots: { index: true, follow: true },
}

const INQUIRY_KEYS = [
  'serviceTitle',
  'accountTitle',
  'auditionTitle',
  'creditsTitle',
  'refundTitle',
] as const

const INQUIRY_BODY_KEYS = [
  'serviceBody',
  'accountBody',
  'auditionBody',
  'creditsBody',
  'refundBody',
] as const

export default async function SupportPage({ params }: Props) {
  const locale = isUiLocale(params.locale) ? params.locale : 'en'
  const t = await getTranslations({ locale, namespace: 'support' })
  const operator = await fetchLegalOperator()
  return (
    <article className="mx-auto flex max-w-2xl flex-col gap-5 px-4 py-10" data-testid="support-page">
      <h1 className="text-2xl font-bold text-neutral-900">{t('title')}</h1>
      <p className="text-sm leading-relaxed text-neutral-700">{t('intro')}</p>
      {INQUIRY_KEYS.map((titleKey, index) => (
        <section key={titleKey} className={CARD_BASE + ' flex flex-col gap-2 p-4'}>
          <h2 className="font-semibold text-neutral-900">{t(titleKey)}</h2>
          <p className="text-sm leading-relaxed text-neutral-700">{t(INQUIRY_BODY_KEYS[index])}</p>
        </section>
      ))}
      <section className={CARD_BASE + ' flex flex-col gap-2 p-4'}>
        <h2 className="font-semibold text-neutral-900">{t('deletionTitle')}</h2>
        <p className="text-sm leading-relaxed text-neutral-700">{t('deletionBody')}</p>
        <Link href="/account-deletion" className="text-sm text-violet-700 underline">
          {t('deletionLink')}
        </Link>
      </section>
      <section className={CARD_BASE + ' flex flex-col gap-2 p-4'}>
        <h2 className="font-semibold text-neutral-900">{t('legalTitle')}</h2>
        <div className="flex flex-col gap-2 text-sm">
          <Link href="/privacy" className="text-violet-700 underline">
            {t('privacyLink')}
          </Link>
          <Link href="/terms" className="text-violet-700 underline">
            {t('termsLink')}
          </Link>
        </div>
      </section>
      {operator.contactEmail ? (
        <p className="text-sm text-neutral-600">
          {t('emailLabel')}:{' '}
          <a className="text-violet-700 underline" href={`mailto:${operator.contactEmail}`}>
            {operator.contactEmail}
          </a>
        </p>
      ) : null}
    </article>
  )
}
