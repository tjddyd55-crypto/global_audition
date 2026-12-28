'use client'

import { EmbeddedVideoFrame } from '@/components/video/EmbeddedVideoFrame'
import { BilibiliOriginalLink } from '@/components/video/BilibiliOriginalLink'
import Image from 'next/image'
import { useTranslations } from 'next-intl'

type ApplicantDetailVideoSectionProps = {
  videoUrl?: string | null
  embedUrl?: string | null
  thumbnailUrl?: string | null
  validationStatus?: string | null
  applicationId?: string
}

export default function ApplicantDetailVideoSection({
  videoUrl,
  embedUrl,
  thumbnailUrl,
  validationStatus,
  applicationId,
}: ApplicantDetailVideoSectionProps) {
  const tAgency = useTranslations('agency')
  const tVideo = useTranslations('video')
  const unavailable = validationStatus === 'UNAVAILABLE' || validationStatus === 'UNSUPPORTED'

  return (
    <section>
      <h3 className="mb-2 text-sm font-semibold text-gray-900">{tAgency('applyVideo')}</h3>
      {unavailable ? (
        <p className="mb-2 rounded bg-red-50 px-2 py-1 text-xs font-medium text-red-700">{tVideo('unavailableBadge')}</p>
      ) : null}
      {applicationId ? (
        <RecheckButton applicationId={applicationId} />
      ) : null}
      <div className="overflow-hidden rounded-xl bg-black">
        {embedUrl ? (
          <div className="relative aspect-video w-full">
            <EmbeddedVideoFrame
            referrerPolicy="strict-origin-when-cross-origin"
              title="application-video"
              src={embedUrl}
              className="absolute inset-0 h-full w-full border-0"
              allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture"
              allowFullScreen
            />
          </div>
        ) : thumbnailUrl && videoUrl ? (
          <div className="relative block aspect-video w-full">
            <Image src={thumbnailUrl} alt="" fill className="object-cover" unoptimized />
            <span className="absolute inset-0 flex items-center justify-center bg-black/35 text-4xl text-white">
              ▶
            </span>
          </div>
        ) : (
          <div className="py-12 text-center">
            {videoUrl ? (
              <span className="break-all text-sm font-medium text-violet-200">{videoUrl}</span>
            ) : (
              <span className="text-sm font-medium text-violet-200">{tAgency('noVideoLink')}</span>
            )}
          </div>
        )}
      </div>
      <BilibiliOriginalLink url={videoUrl} />
    </section>
  )
}

function RecheckButton({ applicationId }: { applicationId: string }) {
  const tVideo = useTranslations('video')
  return (
    <button
      type="button"
      className="mb-2 text-xs text-violet-700 underline"
      onClick={() => {
        void import('@/shared/api/videoLinks').then(({ recheckApplicationVideos }) => recheckApplicationVideos(applicationId))
      }}
    >
      {tVideo('recheckLink')}
    </button>
  )
}
