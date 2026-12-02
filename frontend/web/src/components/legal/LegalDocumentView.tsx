'use client'

import type { LegalDocument } from '@/shared/legal/types'
import { CARD_BASE } from '@/shared/ui/specClasses'

export function LegalDocumentView({ document }: { document: LegalDocument }) {
  return (
    <article className="mx-auto flex max-w-3xl flex-col gap-6 px-4 py-10" data-testid="legal-document">
      <header className="flex flex-col gap-2">
        <h1 className="text-2xl font-bold text-neutral-900">{document.title}</h1>
        <p className="text-sm text-neutral-600">
          {document.effectiveDate}
        </p>
        <p className="rounded-lg border border-amber-200 bg-amber-50 px-3 py-2 text-sm text-amber-900">
          {document.legalNotice}
        </p>
      </header>
      {document.sections.map((section) => (
        <section key={section.title} className={CARD_BASE + ' flex flex-col gap-2 p-4'}>
          <h2 className="text-lg font-semibold text-neutral-900">{section.title}</h2>
          {section.paragraphs.map((p) => (
            <p key={p.slice(0, 24)} className="text-sm leading-relaxed text-neutral-700">
              {p}
            </p>
          ))}
        </section>
      ))}
    </article>
  )
}