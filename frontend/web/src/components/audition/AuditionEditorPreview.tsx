'use client'

import { useCallback, useEffect, useMemo, useState } from 'react'
import type { AuditionStatus } from '@/shared/types/audition'
import { AUDITION_DETAIL, HERO } from '@/shared/design-tokens'
import { editorStatusMessageKey } from '@/shared/audition/auditionEditorCopy'
import { useTranslations } from 'next-intl'
import { getVideoEmbedSrc } from '@/shared/utils/videoEmbed'

/** public 정적 자산 — 깨진 URL 시 onError fallback (무한 루프 방지: 한 번만 교체) */
export const AUDITION_COVER_PLACEHOLDER_SRC = '/audition-cover-placeholder.svg'

export type AuditionEditorPreviewProps = {
  title: string
  description: string
  tags: string[]
  /** 리스트 카드와 동일 규칙: thumb (폴백은 폼에서 이미 채움) */
  coverThumbUrl: string
  videoUrl: string
  status: AuditionStatus
}

export function AuditionEditorPreview({
  title,
  description,
  tags,
  coverThumbUrl,
  videoUrl,
  status,
}: AuditionEditorPreviewProps) {
  const tEditor = useTranslations('editor')
  const embedSrc = useMemo(() => getVideoEmbedSrc(videoUrl) ?? '', [videoUrl])
  const statusKey = editorStatusMessageKey(status)

  const displayTitle = useMemo(() => title.trim() || tEditor('titlePlaceholder'), [title, tEditor])
  const displayTags = useMemo(() => tags.map((t) => t.trim()).filter(Boolean), [tags])
  const displayDesc = useMemo(
    () => description.trim() || tEditor('descriptionPlaceholder'),
    [description, tEditor],
  )

  const coverTrimmed = coverThumbUrl.trim()
  const [coverFailed, setCoverFailed] = useState(false)

  useEffect(() => {
    setCoverFailed(false)
  }, [coverTrimmed])

  const coverPreviewSrc = !coverTrimmed || coverFailed ? AUDITION_COVER_PLACEHOLDER_SRC : coverTrimmed

  const onCoverPreviewError = useCallback(() => {
    setCoverFailed(true)
  }, [])

  return (
    /* 모바일·앱: 카드 없이 제목 + 헤어라인 구분선만 두는 평면 섹션(좌우 여백 낭비 방지). 데스크톱(lg)에서만 카드. */
    <aside
      data-testid="audition-editor-preview"
      className="overflow-hidden bg-white lg:rounded-xl lg:border lg:border-gray-200 lg:shadow-sm"
      style={{ borderColor: AUDITION_DETAIL.cardBorderColor }}
    >
      <h2
        className="border-b border-gray-200 py-3 text-lg font-bold text-gray-900 lg:px-4 lg:text-sm lg:font-semibold lg:text-gray-800"
        style={{ borderColor: AUDITION_DETAIL.cardBorderColor }}
      >
        {tEditor('previewTitle')}
      </h2>
      <p className="pt-2 text-xs leading-snug text-gray-500 lg:px-4">{tEditor('previewHint')}</p>

      <div className="py-4 lg:p-4">
        <div
          className="overflow-hidden lg:rounded-lg lg:border lg:border-gray-100 lg:bg-gray-50"
          style={{ borderColor: AUDITION_DETAIL.cardBorderColor }}
        >
          <div className="relative aspect-[3/4] w-full max-w-xs mx-auto bg-gray-200 rounded-lg overflow-hidden">
            {coverTrimmed ? (
              // eslint-disable-next-line @next/next/no-img-element
              <img
                src={coverPreviewSrc}
                alt=""
                className="h-full w-full object-cover"
                loading="lazy"
                decoding="async"
                onError={onCoverPreviewError}
              />
            ) : (
              <div className="flex h-full w-full items-center justify-center text-sm text-gray-400">
                {tEditor('coverEmptyPreview')}
              </div>
            )}
          </div>

          <div className="space-y-2 pt-4 lg:p-4">
            <div className="flex flex-wrap items-center gap-2">
              <span
                className="rounded-full px-2.5 py-0.5 text-xs font-medium"
                style={{
                  background:
                    status === 'OPEN'
                      ? `linear-gradient(90deg, ${HERO.primaryGradientStart}22, ${HERO.primaryGradientEnd}22)`
                      : '#f3f4f6',
                  color: status === 'OPEN' ? HERO.primaryGradientStart : '#4b5563',
                }}
              >
                {statusKey ? tEditor(statusKey) : status}
              </span>
              {displayTags.length > 0
                ? displayTags.map((tag) => (
                    <span
                      key={tag}
                      className="rounded-full border border-gray-200 bg-gray-50 px-2 py-0.5 text-xs font-medium text-gray-600"
                    >
                      #{tag}
                    </span>
                  ))
                : null}
            </div>

            <h2 className="text-lg font-bold text-gray-900 leading-tight">{displayTitle}</h2>
            <p className="text-sm text-gray-600 whitespace-pre-wrap line-clamp-6">{displayDesc}</p>

            {embedSrc ? (
              <div className="pt-2">
                <p className="mb-1 text-xs font-medium text-gray-500">{tEditor('videoPreview')}</p>
                <div className="relative aspect-video w-full overflow-hidden rounded-lg bg-black">
                  <iframe
            referrerPolicy="strict-origin-when-cross-origin"
                    key={embedSrc}
                    title={tEditor('youtubePreviewTitle')}
                    className="absolute inset-0 h-full w-full"
                    src={embedSrc}
                    allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture"
                    allowFullScreen
                  />
                </div>
              </div>
            ) : null}
          </div>
        </div>
      </div>
    </aside>
  )
}
