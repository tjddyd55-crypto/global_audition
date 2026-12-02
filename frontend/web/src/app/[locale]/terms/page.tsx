import type { Metadata } from 'next'
import { LegalDocumentView } from '@/components/legal/LegalDocumentView'
import { fetchLegalOperator } from '@/shared/legal/operatorClient'
import { getTermsDocument } from '@/shared/legal/termsContent'
import { isUiLocale } from '@/shared/i18n/uiLocales'

type Props = { params: { locale: string } }

export const metadata: Metadata = {
  robots: { index: true, follow: true },
}

export default async function TermsPage({ params }: Props) {
  const locale = isUiLocale(params.locale) ? params.locale : 'en'
  const operator = await fetchLegalOperator()
  const document = getTermsDocument(locale, operator)
  return <LegalDocumentView document={document} />
}