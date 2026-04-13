import { useState } from 'react'
import {
  useAuditPreview,
  useGenerateExport,
  AUDIT_CREDENTIAL_TYPES,
  type AuditEntry,
  type ExportResult,
} from '../hooks/useAuditExport'

// ── Helpers ────────────────────────────────────────────────────────────────

function currentMonthFrom(): string {
  const now = new Date()
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-01`
}

function currentMonthTo(): string {
  const now = new Date()
  const last = new Date(now.getFullYear(), now.getMonth() + 1, 0)
  return `${last.getFullYear()}-${String(last.getMonth() + 1).padStart(2, '0')}-${String(last.getDate()).padStart(2, '0')}`
}

function formatDate(iso: string): string {
  return new Intl.DateTimeFormat('fr-FR', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  }).format(new Date(iso))
}

function downloadFilename(format: 'json' | 'csv', from: string): string {
  const month = from.slice(0, 7)
  return `audit-${month}.${format}`
}

// ── Skeleton ───────────────────────────────────────────────────────────────

function SkeletonTable() {
  return (
    <div className="animate-pulse divide-y divide-white/[0.06]">
      {Array.from({ length: 5 }, (_, i) => (
        <div key={i} className="flex items-center gap-4 px-5 py-3.5">
          <div className="h-3 w-28 bg-white/[0.07] rounded" />
          <div className="h-3 w-20 bg-white/[0.07] rounded" />
          <div className="h-3 w-36 bg-white/[0.07] rounded" />
          <div className="h-5 w-14 bg-white/[0.07] rounded-full ml-auto" />
          <div className="h-3 w-32 bg-white/[0.07] rounded" />
        </div>
      ))}
    </div>
  )
}

// ── Audit table row ────────────────────────────────────────────────────────

function AuditRow({ entry }: { entry: AuditEntry }) {
  return (
    <tr className="border-t border-white/[0.05] hover:bg-white/[0.02] transition-colors">
      <td className="px-5 py-3 text-xs font-mono text-text-muted" title={entry.session_id}>
        {entry.session_id.slice(0, 14)}…
      </td>
      <td className="px-5 py-3 text-xs font-mono text-text-muted/70">
        {entry.tenant_id}
      </td>
      <td className="px-5 py-3 text-xs font-mono text-text-primary/80 max-w-[180px] truncate" title={entry.credential_type}>
        {entry.credential_type}
      </td>
      <td className="px-5 py-3">
        {entry.verified ? (
          <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-xs font-medium bg-emerald-900/40 text-emerald-400 border border-emerald-800/50">
            <span className="w-1 h-1 rounded-full bg-emerald-400 flex-shrink-0" />
            verified
          </span>
        ) : (
          <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-xs font-medium bg-red-900/30 text-red-400 border border-red-800/40">
            <span className="w-1 h-1 rounded-full bg-red-400 flex-shrink-0" />
            failed
          </span>
        )}
      </td>
      <td className="px-5 py-3 text-xs text-text-muted whitespace-nowrap">
        {formatDate(entry.timestamp)}
      </td>
      <td className="px-5 py-3 text-xs font-mono text-text-muted/60 max-w-[140px] truncate" title={entry.ip_hash}>
        {entry.ip_hash}
      </td>
    </tr>
  )
}

// ── Export summary card ────────────────────────────────────────────────────

interface SummaryCardProps {
  result: ExportResult
  from: string
  to: string
  format: 'json' | 'csv'
}

function ExportSummaryCard({ result, from, to, format }: SummaryCardProps) {
  return (
    <div className="bg-[#0d1424] border border-white/10 rounded-xl p-5 mb-6">
      <h3 className="text-sm font-semibold text-text-primary mb-4 tracking-tight">Export Summary</h3>
      <div className="grid grid-cols-2 sm:grid-cols-4 gap-4">
        <div>
          <p className="text-xs text-text-muted uppercase tracking-widest mb-1">Records</p>
          <p className="text-xl font-bold text-text-primary tabular-nums">{result.recordCount.toLocaleString('fr-FR')}</p>
        </div>
        <div>
          <p className="text-xs text-text-muted uppercase tracking-widest mb-1">From</p>
          <p className="text-sm text-text-primary">{from || '—'}</p>
        </div>
        <div>
          <p className="text-xs text-text-muted uppercase tracking-widest mb-1">To</p>
          <p className="text-sm text-text-primary">{to || '—'}</p>
        </div>
        <div>
          <p className="text-xs text-text-muted uppercase tracking-widest mb-1">Est. size</p>
          <div className="flex items-center gap-2">
            <p className="text-sm text-text-primary">{result.fileSizeKb} KB</p>
            <span
              className={`inline-block px-2 py-0.5 rounded text-xs font-semibold uppercase ${
                format === 'json'
                  ? 'bg-blue-900/40 text-blue-400 border border-blue-800/40'
                  : 'bg-amber-900/30 text-amber-400 border border-amber-800/40'
              }`}
            >
              {format}
            </span>
          </div>
        </div>
      </div>
    </div>
  )
}

// ── Main screen ────────────────────────────────────────────────────────────

export default function AuditExportScreen() {
  const [fromDate, setFromDate] = useState(currentMonthFrom)
  const [toDate, setToDate] = useState(currentMonthTo)
  const [credentialType, setCredentialType] = useState('')
  const [format, setFormat] = useState<'json' | 'csv'>('json')
  const [exportResult, setExportResult] = useState<ExportResult | null>(null)

  const previewQuery = useAuditPreview(fromDate, toDate, credentialType)
  const generateMutation = useGenerateExport()

  const handleGenerate = () => {
    setExportResult(null)
    generateMutation.mutate(
      { from: fromDate, to: toDate, credentialType, format },
      {
        onSuccess: (data) => setExportResult(data),
      },
    )
  }

  const filename = downloadFilename(format, fromDate)

  return (
    <section aria-labelledby="audit-export-heading">
      {/* Header */}
      <div className="mb-7">
        <h2
          id="audit-export-heading"
          className="text-xl font-semibold text-text-primary tracking-tight"
        >
          ACPR Audit Export
        </h2>
        <p className="text-sm text-text-muted mt-1">
          Export verification audit trail for regulatory reporting
        </p>
      </div>

      {/* Controls card */}
      <div className="bg-[#0d1424] border border-white/10 rounded-2xl p-6 mb-6">
        <div className="flex flex-wrap items-end gap-4">
          {/* From date */}
          <div>
            <label
              htmlFor="audit-from"
              className="block text-xs text-text-muted uppercase tracking-widest mb-1.5"
            >
              From
            </label>
            <input
              id="audit-from"
              type="date"
              value={fromDate}
              onChange={(e) => { setFromDate(e.target.value); setExportResult(null) }}
              className="h-9 px-3 rounded-md bg-bg-primary border border-border-subtle text-text-primary text-sm focus:outline-none focus:border-accent/60 [color-scheme:dark]"
            />
          </div>

          {/* To date */}
          <div>
            <label
              htmlFor="audit-to"
              className="block text-xs text-text-muted uppercase tracking-widest mb-1.5"
            >
              To
            </label>
            <input
              id="audit-to"
              type="date"
              value={toDate}
              onChange={(e) => { setToDate(e.target.value); setExportResult(null) }}
              className="h-9 px-3 rounded-md bg-bg-primary border border-border-subtle text-text-primary text-sm focus:outline-none focus:border-accent/60 [color-scheme:dark]"
            />
          </div>

          {/* Credential type */}
          <div>
            <label
              htmlFor="audit-cred-type"
              className="block text-xs text-text-muted uppercase tracking-widest mb-1.5"
            >
              Credential Type
            </label>
            <select
              id="audit-cred-type"
              value={credentialType}
              onChange={(e) => { setCredentialType(e.target.value); setExportResult(null) }}
              className="h-9 px-2.5 pr-8 rounded-md bg-bg-primary border border-border-subtle text-text-primary text-sm focus:outline-none focus:border-accent/60 appearance-none cursor-pointer"
              style={{
                backgroundImage:
                  "url(\"data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='12' height='12' viewBox='0 0 24 24' fill='none' stroke='%236b7280' stroke-width='2' stroke-linecap='round' stroke-linejoin='round'%3E%3Cpolyline points='6 9 12 15 18 9'/%3E%3C/svg%3E\")",
                backgroundRepeat: 'no-repeat',
                backgroundPosition: 'right 8px center',
              }}
            >
              <option value="">All Types</option>
              {AUDIT_CREDENTIAL_TYPES.map((t) => (
                <option key={t} value={t}>
                  {t}
                </option>
              ))}
            </select>
          </div>

          {/* Format toggle */}
          <div>
            <p className="text-xs text-text-muted uppercase tracking-widest mb-1.5">Format</p>
            <div className="flex rounded-md overflow-hidden border border-border-subtle">
              {(['json', 'csv'] as const).map((f) => (
                <button
                  key={f}
                  onClick={() => { setFormat(f); setExportResult(null) }}
                  className={`px-4 py-2 text-xs font-semibold uppercase transition-colors ${
                    format === f
                      ? 'bg-emerald-500 text-white'
                      : 'bg-bg-primary text-text-muted hover:text-text-primary hover:bg-bg-hover'
                  }`}
                >
                  {f}
                </button>
              ))}
            </div>
          </div>

          {/* Generate button */}
          <div className="sm:ml-auto w-full sm:w-auto">
            <button
              onClick={handleGenerate}
              disabled={generateMutation.isPending}
              className="w-full sm:w-auto flex items-center justify-center gap-2 px-5 py-2 rounded-md bg-emerald-500 hover:bg-emerald-400 text-white text-sm font-semibold transition-colors disabled:opacity-50 disabled:cursor-not-allowed"
            >
              {generateMutation.isPending ? (
                <>
                  <svg className="animate-spin" width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
                    <path d="M21 12a9 9 0 1 1-6.219-8.56" />
                  </svg>
                  Generating…
                </>
              ) : (
                <>
                  <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
                    <circle cx="11" cy="11" r="8" />
                    <line x1="21" y1="21" x2="16.65" y2="16.65" />
                  </svg>
                  Generate Export
                </>
              )}
            </button>
          </div>
        </div>
      </div>

      {/* Export summary (shown after generation) */}
      {exportResult && (
        <ExportSummaryCard result={exportResult} from={fromDate} to={toDate} format={format} />
      )}

      {/* Preview table */}
      <div className="bg-[#0d1424] border border-white/10 rounded-2xl overflow-hidden mb-6">
        <div className="px-5 py-4 border-b border-white/[0.06] flex items-center justify-between">
          <h3 className="text-sm font-semibold text-text-primary tracking-tight">
            Preview — Last 5 Entries
          </h3>
          {previewQuery.data && (
            <span className="text-xs text-text-muted">
              {previewQuery.data.length} of filtered records
            </span>
          )}
        </div>

        {previewQuery.isLoading ? (
          <SkeletonTable />
        ) : !previewQuery.data || previewQuery.data.length === 0 ? (
          <div className="flex flex-col items-center justify-center py-12 text-text-muted">
            <svg
              width="28"
              height="28"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              strokeWidth="1.5"
              strokeLinecap="round"
              strokeLinejoin="round"
              className="mb-2 opacity-30"
            >
              <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z" />
              <polyline points="14 2 14 8 20 8" />
            </svg>
            <p className="text-sm">No records match the selected filters.</p>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full" aria-label="Audit preview">
              <thead>
                <tr>
                  {['Session ID', 'Tenant (masked)', 'Credential Type', 'Status', 'Timestamp', 'IP Hash'].map(
                    (h) => (
                      <th
                        key={h}
                        className="px-5 py-3 text-left text-xs text-text-muted uppercase tracking-widest font-medium"
                      >
                        {h}
                      </th>
                    ),
                  )}
                </tr>
              </thead>
              <tbody>
                {previewQuery.data.map((entry) => (
                  <AuditRow key={entry.session_id} entry={entry} />
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {/* Download button */}
      <div className="flex justify-end mb-6">
        <a
          href={exportResult?.downloadUrl ?? '#'}
          download={filename}
          aria-disabled={!exportResult}
          onClick={(e) => { if (!exportResult) e.preventDefault() }}
          className={`inline-flex items-center gap-2 px-5 py-2.5 rounded-md text-sm font-semibold transition-colors ${
            exportResult
              ? 'bg-emerald-500 hover:bg-emerald-400 text-white cursor-pointer'
              : 'bg-white/[0.04] text-text-muted cursor-not-allowed opacity-40'
          }`}
        >
          <svg
            width="15"
            height="15"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            strokeWidth="2.5"
            strokeLinecap="round"
            strokeLinejoin="round"
          >
            <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4" />
            <polyline points="7 10 12 15 17 10" />
            <line x1="12" y1="15" x2="12" y2="3" />
          </svg>
          {exportResult ? `Download ${filename}` : 'Download (generate first)'}
        </a>
      </div>

      {/* ACPR compliance note */}
      <div className="flex gap-3 p-4 rounded-xl bg-amber-900/20 border border-amber-700/40">
        <svg
          width="18"
          height="18"
          viewBox="0 0 24 24"
          fill="none"
          stroke="#f59e0b"
          strokeWidth="2"
          strokeLinecap="round"
          strokeLinejoin="round"
          className="flex-shrink-0 mt-0.5"
        >
          <path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z" />
          <line x1="12" y1="9" x2="12" y2="13" />
          <line x1="12" y1="17" x2="12.01" y2="17" />
        </svg>
        <div>
          <p className="text-sm font-semibold text-amber-400 mb-1">Obligation de conservation ACPR</p>
          <p className="text-xs text-amber-300/80 leading-relaxed">
            Conformément à l'article L.561-12 du Code monétaire et financier (CMF), ces exports doivent
            être conservés pendant une durée minimum de <strong className="text-amber-300">5 ans</strong>{' '}
            à compter de la date de vérification. Assurez-vous de stocker ces fichiers dans un système
            d'archivage sécurisé et auditable avant toute suppression.
          </p>
        </div>
      </div>
    </section>
  )
}
