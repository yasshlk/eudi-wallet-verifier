import { useQuery } from '@tanstack/react-query'
import { api } from '../lib/api'

export interface VerificationRecord {
  id: string
  session_id: string
  credential_type: string
  verified: boolean
  failure_reason: string | null
  disclosed_claims: Record<string, unknown>
  created_at: string
}

export interface VerificationFilters {
  page: number
  size: number
  verified?: boolean | null
  credentialType?: string
  from?: string
  to?: string
}

export interface PaginatedVerifications {
  items: VerificationRecord[]
  total: number
  page: number
  size: number
}

// Credential types for the filter dropdown — static list matching known issuers
export const CREDENTIAL_TYPE_OPTIONS = [
  'EU.EUROPA.EC.MDL',
  'urn:eu.europa.ec.eudi:pid:1',
  'org.iso.18013.5.1.mDL',
]

export function useVerificationLog(filters: VerificationFilters) {
  return useQuery<PaginatedVerifications>({
    queryKey: ['verification-log', filters],
    queryFn: () => {
      const qs = new URLSearchParams()
      qs.set('page', String(filters.page))
      qs.set('size', String(filters.size))

      // Map verified boolean to state string expected by backend
      if (filters.verified === true) qs.set('state', 'verified')
      else if (filters.verified === false) qs.set('state', 'failed')

      if (filters.credentialType) qs.set('credentialType', filters.credentialType)
      if (filters.from) qs.set('from', filters.from)
      if (filters.to) qs.set('to', filters.to)

      return api.get<PaginatedVerifications>(`/api/v1/dashboard/sessions?${qs}`)
    },
    placeholderData: (prev) => prev,
  })
}
