import type { Metadata } from 'next'
import { LegalDocumentView } from '@/components/legal/LegalDocumentView'
import { fetchLegalOperator } from '@/shared/legal/operatorClient'
import { getPrivacyDocument } from '@/shared/legal/privacyContent'
import { isUiLocale } from '@/shared/i18n/uiLocales'

type Props = { params: { locale: string } }

export const metadata: Metadata = {
  robots: { index: true, follow: true },
}

export default async function PrivacyPolicyPage({ params }: Props) {
  const locale = isUiLocale(params.locale) ? params.locale : 'en'
  const operator = await fetchLegalOperator()
  const document = getPrivacyDocument(locale, operator)
  return <LegalDocumentView document={document} />
}