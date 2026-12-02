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

export default async function AccountDeletionGuidePage({ params }: Props) {
  const locale = isUiLocale(params.locale) ? params.locale : 'en'
  const t = await getTranslations({ locale, namespace: 'accountDeletion' })
  const operator = await fetchLegalOperator()
  return (
    <article className="mx-auto flex max-w-2xl flex-col gap-5 px-4 py-10" data-testid="account-deletion-guide">
      <h1 className="text-2xl font-bold text-neutral-900">{t('publicTitle')}</h1>
      <p className="text-sm leading-relaxed text-neutral-700">{t('publicIntro')}</p>
      <section className={CARD_BASE + ' flex flex-col gap-2 p-4'}>
        <h2 className="font-semibold text-neutral-900">{t('stepsTitle')}</h2>
        <ol className="list-decimal space-y-2 pl-5 text-sm text-neutral-700">
          <li>{t('stepLogin')}</li>
          <li>
            <Link href="/my/studio/account-deletion" className="text-violet-700 underline">
              {t('stepSettings')}
            </Link>
          </li>
          <li>{t('stepSupport')}</li>
        </ol>
      </section>
      {operator.contactEmail ? (
        <p className="text-sm text-neutral-600">
          {t('supportEmail')}: {operator.contactEmail}
        </p>
      ) : null}
    </article>
  )
}