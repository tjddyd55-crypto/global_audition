import type { AuditionDto, PublicChannelDetail, ChannelCareerRow } from '../api/types'
import type { ContentTranslationView } from '../../../web/src/shared/i18n/contentTranslation'

export type PublicView = ContentTranslationView & { jobId?: string | null }

export function translatedFields(view?: PublicView | null): Record<string, string> {
  if (!view || view.showingOriginal !== false || view.stale || view.fallback || view.errorCode) return {}
  return view.fields ?? {}
}

function field<T extends string | null | undefined>(source: T, value?: string): T | string {
  return source?.trim() && typeof value === 'string' && value.trim() ? value.trim() : source
}

function lines(source: string[], value?: string) {
  if (!source.length || typeof value !== 'string') return source
  const rows = value.split(/\r?\n/).map(row => row.trim())
  return rows.length === source.length && rows.every(Boolean) ? rows : source
}

export function localizePosting(source: AuditionDto, view?: PublicView | null): AuditionDto {
  if (source.translationOrigin === 'MANUAL') return source
  const f = translatedFields(view)
  return {
    ...source,
    qualifications: lines(source.qualifications, f.qualifications),
    schedules: lines(source.schedules, f.schedules),
    benefits: lines(source.benefits, f.benefits),
    location: field(source.location, f.location),
  }
}

export function localizeProfile(source: PublicChannelDetail, intro?: PublicView | null, channel?: PublicView | null): PublicChannelDetail {
  const f = translatedFields(intro)
  return {
    ...source,
    shortBio: field(source.shortBio, f.shortBio),
    bio: field(source.bio, f.bio),
    introText: field(source.introText, f.introText),
    talents: field(source.talents, f.talents),
    careerText: field(source.careerText, f.careerText),
    channelDescription: field(source.channelDescription, translatedFields(channel).description),
  }
}

export function localizeCareer(source: ChannelCareerRow, view?: PublicView | null): ChannelCareerRow {
  const f = translatedFields(view)
  return { ...source, title: field(source.title, f.title), description: field(source.description, f.description) }
}
