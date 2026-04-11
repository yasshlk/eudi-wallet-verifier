import { useQuery } from '@tanstack/react-query'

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

// ── Mock data ──────────────────────────────────────────────────────────────
const CREDENTIAL_TYPES = ['EU.EUROPA.EC.MDL', 'urn:eu.europa.ec.eudi:pid:1', 'org.iso.18013.5.1.mDL']

const FAILURE_REASONS = [
  'CREDENTIAL_EXPIRED',
  'SIGNATURE_INVALID',
  'ISSUER_NOT_TRUSTED',
  'PRESENTATION_DEFINITION_MISMATCH',
]

const MOCK_VERIFICATIONS: VerificationRecord[] = Array.from({ length: 87 }, (_, i) => {
  const verified = Math.random() > 0.25
  const credType = CREDENTIAL_TYPES[i % CREDENTIAL_TYPES.length]
  const sessionId = `sess_${Math.random().toString(36).slice(2, 18).toUpperCase()}`
  const daysAgo = Math.floor(Math.random() * 30)
  const date = new Date(Date.now() - daysAgo * 86_400_000 - Math.random() * 86_400_000)

  return {
    id: `ver_${i.toString().padStart(4, '0')}`,
    session_id: sessionId,
    credential_type: credType,
    verified,
    failure_reason: verified ? null : FAILURE_REASONS[Math.floor(Math.random() * FAILURE_REASONS.length)],
    disclosed_claims: verified
      ? {
          given_name: 'Emma',
          family_name: 'Müller',
          birth_date: '1990-04-12',
          age_over_18: true,
          nationality: 'DE',
          issuing_country: 'DE',
          issuing_authority: 'Bundesdruckerei GmbH',
          expiry_date: '2030-04-11',
        }
      : {},
    created_at: date.toISOString(),
  }
}).sort((a, b) => new Date(b.created_at).getTime() - new Date(a.created_at).getTime())

export function useVerificationLog(filters: VerificationFilters) {
  return useQuery<PaginatedVerifications>({
    queryKey: ['verification-log', filters],
    queryFn: async () => {
      await delay(350)

      let items = [...MOCK_VERIFICATIONS]

      if (filters.verified !== null && filters.verified !== undefined) {
        items = items.filter((r) => r.verified === filters.verified)
      }

      if (filters.credentialType) {
        items = items.filter((r) =>
          r.credential_type.toLowerCase().includes(filters.credentialType!.toLowerCase()),
        )
      }

      if (filters.from) {
        const fromMs = new Date(filters.from).getTime()
        items = items.filter((r) => new Date(r.created_at).getTime() >= fromMs)
      }

      if (filters.to) {
        const toMs = new Date(filters.to).getTime() + 86_400_000
        items = items.filter((r) => new Date(r.created_at).getTime() <= toMs)
      }

      const total = items.length
      const start = filters.page * filters.size
      const paged = items.slice(start, start + filters.size)

      return { items: paged, total, page: filters.page, size: filters.size }
    },
    placeholderData: (prev) => prev,
  })
}

export const CREDENTIAL_TYPE_OPTIONS = CREDENTIAL_TYPES

function delay(ms: number) {
  return new Promise((resolve) => setTimeout(resolve, ms))
}
