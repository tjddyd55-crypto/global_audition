import { useQuery } from '@tanstack/react-query'
import { apiRequest } from '../../api/http'
import { unwrapData } from '../../api/unwrap'

import type { ApplyEligibility } from './applyEligibilityCopy'

export { AGE_NOT_ELIGIBLE, eligibilityRangeText, isIneligible } from './applyEligibilityCopy'
export type { ApplyEligibility } from './applyEligibilityCopy'

export async function fetchApplyEligibility(auditionId: string): Promise<ApplyEligibility> {
  const raw = unwrapData(await apiRequest<unknown>(`/me/auditions/${encodeURIComponent(auditionId)}/eligibility`)) as ApplyEligibility
  const status = raw?.status === 'ELIGIBLE' || raw?.status === 'INELIGIBLE' ? raw.status : 'UNKNOWN'
  return { ...raw, status }
}

export function useApplyEligibility(auditionId: string | undefined, enabled: boolean) {
  return useQuery({
    queryKey: ['me', 'audition-eligibility', auditionId],
    queryFn: () => fetchApplyEligibility(String(auditionId)),
    enabled: enabled && Boolean(auditionId),
    retry: false,
  })
}
