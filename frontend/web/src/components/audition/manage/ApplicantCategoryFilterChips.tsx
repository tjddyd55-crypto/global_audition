'use client'

import { useTranslations } from 'next-intl'
import { TEXT_SUB } from '@/shared/ui/specClasses'
import { recruitFieldLabel } from '@/shared/audition/recruitFields'
import { isAllCategoryName } from '@/shared/audition/allCategorySentinel'
import { formatCount } from '@/shared/money/currency'

type ApplicantCategoryItem = {
  name: string
  count: number
}

type ApplicantCategoryFilterChipsProps = {
  categories: ApplicantCategoryItem[]
  selectedCategory: string | null
  onChange: (category: string | null) => void
}

export default function ApplicantCategoryFilterChips({
  categories,
  selectedCategory,
  onChange,
}: ApplicantCategoryFilterChipsProps) {
  const t = useTranslations('agency')
  const tField = useTranslations('recruitField')
  if (categories.length === 0) return null

  return (
    <div>
      <p className={`${TEXT_SUB} mb-1 flex items-center gap-2 whitespace-normal break-words font-medium text-gray-900`}>
        {t('categoryField')}
      </p>
      <div className="-mx-1 flex gap-1.5 overflow-x-auto px-1 pb-1 sm:flex-wrap sm:gap-2 sm:overflow-visible" data-testid="category-chips">
        {categories.map((c) => {
          const isAll = isAllCategoryName(c.name)
          const active = (isAll && selectedCategory === null) || (!isAll && selectedCategory === c.name)
          return (
            <button
              key={c.name}
              type="button"
              onClick={() => onChange(isAll ? null : c.name)}
              className={
                active
                  ? 'min-h-9 shrink-0 whitespace-nowrap rounded-full bg-violet-600 px-2.5 py-1 text-xs font-semibold text-white shadow-sm sm:min-h-11 sm:px-3 sm:py-1.5 sm:text-sm'
                  : 'min-h-9 shrink-0 whitespace-nowrap rounded-full border border-gray-200 bg-white px-2.5 py-1 text-xs font-medium text-gray-700 hover:bg-gray-50 sm:min-h-11 sm:px-3 sm:py-1.5 sm:text-sm'
              }
            >
              {isAll ? t('all') : `${recruitFieldLabel(c.name, tField)} (${formatCount(c.count)})`}
            </button>
          )
        })}
      </div>
    </div>
  )
}
