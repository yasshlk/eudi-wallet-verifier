// TODO: wire to POST /api/v1/audit/export when backend endpoint is ready (Growth+ feature)
import { useQuery, useMutation } from '@tanstack/react-query'

export interface AuditEntry {
  session_id: string
  tenant_id: string
  credential_type: string
  verified: boolean
  timestamp: string
  ip_hash: string
}

export interface ExportResult {
  downloadUrl: string
  recordCount: number
  fileSizeKb: number
}

export const AUDIT_CREDENTIAL_TYPES = [
  'EU.EUROPA.EC.MDL',
  'urn:eu.europa.ec.eudi:pid:1',
  'org.iso.18013.5.1.mDL',
] as const

// ── Mock data ──────────────────────────────────────────────────────────────

function maskTenantId(id: string): string {
  return id.slice(0, 4) + '****' + id.slice(-4)
}

function hashIp(seed: number): string {
  const hex = (seed * 0x9e3779b9 >>> 0).toString(16).padStart(8, '0')
  return `sha256:${hex}${hex}`.slice(0, 24) + '…'
}

const MOCK_CREDENTIAL_TYPES = [
  'EU.EUROPA.EC.MDL',
  'urn:eu.europa.ec.eudi:pid:1',
  'org.iso.18013.5.1.mDL',
]

const MOCK_ENTRIES: AuditEntry[] = Array.from({ length: 120 }, (_, i) => {
  const daysAgo = Math.floor(Math.random() * 31)
  const date = new Date(Date.now() - daysAgo * 86_400_000 - Math.random() * 86_400_000)
  const tenantRaw = `ten_${(i % 5).toString().padStart(4, '0')}abcd1234`
  return {
    session_id: `sess_${Math.random().toString(36).slice(2, 18).toUpperCase()}`,
    tenant_id: maskTenantId(tenantRaw),
    credential_type: MOCK_CREDENTIAL_TYPES[i % MOCK_CREDENTIAL_TYPES.length],
    verified: Math.random() > 0.2,
    timestamp: date.toISOString(),
    ip_hash: hashIp(i * 31337),
  }
}).sort((a, b) => new Date(b.timestamp).getTime() - new Date(a.timestamp).getTime())

function filterEntries(
  from: string,
  to: string,
  credentialType: string,
): AuditEntry[] {
  let result = [...MOCK_ENTRIES]

  if (from) {
    const fromMs = new Date(from).getTime()
    result = result.filter((e) => new Date(e.timestamp).getTime() >= fromMs)
  }

  if (to) {
    const toMs = new Date(to).getTime() + 86_400_000
    result = result.filter((e) => new Date(e.timestamp).getTime() <= toMs)
  }

  if (credentialType) {
    result = result.filter((e) => e.credential_type === credentialType)
  }

  return result
}

// ── Hooks ──────────────────────────────────────────────────────────────────

export function useAuditPreview(from: string, to: string, credentialType: string) {
  return useQuery<AuditEntry[]>({
    queryKey: ['audit-preview', from, to, credentialType],
    queryFn: async () => {
      await delay(300)
      return filterEntries(from, to, credentialType).slice(0, 5)
    },
    placeholderData: (prev) => prev,
  })
}

export function useGenerateExport() {
  return useMutation<ExportResult, Error, { from: string; to: string; credentialType: string; format: 'json' | 'csv' }>({
    mutationFn: async ({ from, to, credentialType, format }) => {
      await delay(800)
      const entries = filterEntries(from, to, credentialType)
      const recordCount = entries.length
      // Rough size estimate: ~200 bytes/record for JSON, ~120 for CSV
      const bytesPerRecord = format === 'json' ? 200 : 120
      const fileSizeKb = Math.max(1, Math.round((recordCount * bytesPerRecord) / 1024))

      const now = new Date()
      const month = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`
      const downloadUrl = `#audit-${month}.${format}`

      return { downloadUrl, recordCount, fileSizeKb }
    },
  })
}

function delay(ms: number) {
  return new Promise<void>((resolve) => setTimeout(resolve, ms))
}
