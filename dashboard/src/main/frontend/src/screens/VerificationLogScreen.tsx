import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import {
  useVerificationLog,
  CREDENTIAL_TYPE_OPTIONS,
  type VerificationRecord,
  type VerificationFilters,
} from '../hooks/useVerificationLog'
import Table from '../components/ui/Table'
import Badge from '../components/ui/Badge'
import Button from '../components/ui/Button'

function formatDate(iso: string): string {
  return new Intl.DateTimeFormat('en-GB', {
    day: 'numeric',
    month: 'short',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  }).format(new Date(iso))
}

function truncateSession(id: string) {
  return id.length > 8 ? `${id.slice(0, 8)}…` : id
}

// ── Detail Side Panel ──────────────────────────────────────────────────────
interface DetailPanelProps {
  record: VerificationRecord | null
  onClose: () => void
  onViewAuditLog: () => void
}

function DetailPanel({ record, onClose, onViewAuditLog }: DetailPanelProps) {
  if (!record) return null

  const claims = record.disclosed_claims

  return (
    <>
      {/* Backdrop */}
      <div
        className="fixed inset-0 bg-black/50 z-30 animate-fade-in"
        onClick={onClose}
        aria-hidden="true"
      />

      {/* Panel */}
      <aside
        className="fixed right-0 top-0 h-full w-full sm:w-96 bg-bg-surface border-l border-border-subtle z-40 flex flex-col animate-slide-in-right"
        aria-label="Verification detail"
      >
        {/* Header */}
        <div className="flex items-center justify-between px-5 py-4 border-b border-border-subtle flex-shrink-0">
          <div>
            <p className="text-xs text-text-muted uppercase tracking-widest mb-0.5">Session</p>
            <code className="text-sm font-mono text-text-primary">{record.session_id}</code>
          </div>
          <button
            onClick={onClose}
            className="text-text-muted hover:text-text-primary transition-colors p-1.5 rounded hover:bg-bg-hover"
            aria-label="Close detail panel"
          >
            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
              <line x1="18" y1="6" x2="6" y2="18" />
              <line x1="6" y1="6" x2="18" y2="18" />
            </svg>
          </button>
        </div>

        {/* Scrollable body */}
        <div className="flex-1 overflow-y-auto px-5 py-4 space-y-5">
          {/* Status */}
          <div className="flex items-center justify-between p-3.5 rounded-lg bg-bg-primary border border-border-subtle">
            <div>
              <p className="text-xs text-text-muted mb-1">Verification Result</p>
              <Badge variant={record.verified ? 'success' : 'danger'} dot>
                {record.verified ? 'Verified' : 'Failed'}
              </Badge>
            </div>
            <div className="text-right">
              <p className="text-xs text-text-muted mb-1">Date</p>
              <p className="text-xs text-text-primary">{formatDate(record.created_at)}</p>
            </div>
          </div>

          {/* Credential type */}
          <div>
            <p className="text-xs text-text-muted uppercase tracking-widest mb-2">Credential Type</p>
            <code className="text-xs font-mono text-accent bg-accent-dim/50 px-2.5 py-1.5 rounded block break-all">
              {record.credential_type}
            </code>
          </div>

          {/* Failure reason */}
          {record.failure_reason && (
            <div className="p-3.5 rounded-lg bg-red-900/10 border border-red-900/30">
              <p className="text-xs text-text-muted uppercase tracking-widest mb-1.5">Failure Reason</p>
              <code className="text-xs font-mono text-danger">{record.failure_reason}</code>
            </div>
          )}

          {/* Disclosed claims */}
          <div>
            <p className="text-xs text-text-muted uppercase tracking-widest mb-2">Disclosed Claims</p>
            {Object.keys(claims).length === 0 ? (
              <div className="p-4 rounded-lg bg-bg-primary border border-border-subtle text-center">
                <p className="text-xs text-text-muted">No claims disclosed — verification failed before presentation.</p>
              </div>
            ) : (
              <div className="rounded-lg border border-border-subtle overflow-hidden divide-y divide-border-subtle/50">
                {Object.entries(claims).map(([key, value]) => (
                  <div key={key} className="flex items-start gap-3 px-3.5 py-2.5 hover:bg-bg-hover/40 transition-colors">
                    <span className="text-xs font-mono text-text-muted min-w-0 flex-shrink-0 pt-0.5" style={{ width: '44%' }}>
                      {key}
                    </span>
                    <span className="text-xs text-text-primary font-medium break-all min-w-0">
                      {typeof value === 'boolean'
                        ? value
                          ? 'true'
                          : 'false'
                        : String(value)}
                    </span>
                  </div>
                ))}
              </div>
            )}
          </div>

          {/* View in Audit Log link */}
          <div className="border-t border-border-subtle pt-4 flex items-center justify-between">
            <p className="text-xs text-text-muted/60 italic">
              VP token not displayed — only disclosed claims are shown.
            </p>
            <a
              href="/audit-export"
              className="inline-flex items-center gap-1.5 text-xs text-accent hover:text-emerald-300 transition-colors"
              onClick={(e) => { e.preventDefault(); onViewAuditLog() }}
            >
              <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
                <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z" />
                <polyline points="14 2 14 8 20 8" />
              </svg>
              View in Audit Log
            </a>
          </div>
        </div>
      </aside>
    </>
  )
}

// ── Pagination ─────────────────────────────────────────────────────────────
interface PaginationProps {
  page: number
  total: number
  size: number
  onChange: (page: number) => void
  loading?: boolean
}

function Pagination({ page, total, size, onChange, loading }: PaginationProps) {
  const totalPages = Math.ceil(total / size)
  const start = page * size + 1
  const end = Math.min((page + 1) * size, total)

  if (totalPages <= 1) return null

  return (
    <div className="flex items-center justify-between px-4 py-3 border-t border-border-subtle">
      <p className="text-xs text-text-muted">
        {loading ? '—' : `${start}–${end} of ${total}`}
      </p>
      <div className="flex items-center gap-2">
        <Button
          variant="ghost"
          size="sm"
          disabled={page === 0 || loading}
          onClick={() => onChange(page - 1)}
          aria-label="Previous page"
        >
          <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
            <polyline points="15 18 9 12 15 6" />
          </svg>
          Prev
        </Button>
        <span className="text-xs text-text-muted px-1">
          {page + 1} / {totalPages}
        </span>
        <Button
          variant="ghost"
          size="sm"
          disabled={page >= totalPages - 1 || loading}
          onClick={() => onChange(page + 1)}
          aria-label="Next page"
        >
          Next
          <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
            <polyline points="9 18 15 12 9 6" />
          </svg>
        </Button>
      </div>
    </div>
  )
}

// ── Main Screen ────────────────────────────────────────────────────────────
export default function VerificationLogScreen() {
  const navigate = useNavigate()
  const [page, setPage] = useState(0)
  const [verifiedFilter, setVerifiedFilter] = useState<boolean | null>(null)
  const [credentialType, setCredentialType] = useState('')
  const [fromDate, setFromDate] = useState('')
  const [toDate, setToDate] = useState('')
  const [selectedRecord, setSelectedRecord] = useState<VerificationRecord | null>(null)

  const filters: VerificationFilters = {
    page,
    size: 20,
    verified: verifiedFilter,
    credentialType: credentialType || undefined,
    from: fromDate || undefined,
    to: toDate || undefined,
  }

  const { data, isFetching } = useVerificationLog(filters)

  const handleFilterChange = () => setPage(0)

  const columns = [
    {
      key: 'created_at',
      header: 'Date',
      render: (row: VerificationRecord) => (
        <span className="text-xs text-text-muted whitespace-nowrap">{formatDate(row.created_at)}</span>
      ),
    },
    {
      key: 'session_id',
      header: 'Session ID',
      render: (row: VerificationRecord) => (
        <code className="font-mono text-xs text-text-muted" title={row.session_id}>
          {truncateSession(row.session_id)}
        </code>
      ),
    },
    {
      key: 'credential_type',
      header: 'Credential Type',
      render: (row: VerificationRecord) => (
        <code className="font-mono text-xs text-text-primary/80 max-w-xs truncate block" title={row.credential_type}>
          {row.credential_type}
        </code>
      ),
    },
    {
      key: 'verified',
      header: 'Verified',
      render: (row: VerificationRecord) =>
        row.verified ? (
          <span className="flex items-center gap-1.5 text-emerald-400 text-sm" aria-label="Verified">
            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
              <polyline points="20 6 9 17 4 12" />
            </svg>
          </span>
        ) : (
          <span className="flex items-center gap-1.5 text-danger text-sm" aria-label="Failed">
            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
              <line x1="18" y1="6" x2="6" y2="18" />
              <line x1="6" y1="6" x2="18" y2="18" />
            </svg>
          </span>
        ),
    },
    {
      key: 'failure_reason',
      header: 'Failure Reason',
      render: (row: VerificationRecord) =>
        row.failure_reason ? (
          <code className="text-xs font-mono text-danger/80">{row.failure_reason}</code>
        ) : (
          <span className="text-text-muted/40 text-xs">—</span>
        ),
    },
  ]

  return (
    <section aria-labelledby="verification-log-heading">
      <div className="mb-6 flex items-start justify-between gap-4">
        <div>
          <h2 id="verification-log-heading" className="text-xl font-semibold text-text-primary tracking-tight">
            Verification Log
          </h2>
          <p className="text-sm text-text-muted mt-1">
            {data ? `${data.total} records total` : 'Loading…'}
          </p>
        </div>
        <button
          onClick={() => navigate('/audit-export')}
          className="flex-shrink-0 inline-flex items-center gap-1.5 px-3.5 py-2 rounded-md border border-white/10 text-xs font-medium text-text-muted hover:text-text-primary hover:border-white/20 hover:bg-white/[0.04] transition-all"
        >
          <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
            <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4" />
            <polyline points="7 10 12 15 17 10" />
            <line x1="12" y1="15" x2="12" y2="3" />
          </svg>
          Export to CSV
        </button>
      </div>

      {/* Filters */}
      <div className="bg-bg-surface border border-border-subtle rounded-xl p-4 mb-4">
        <div className="flex flex-wrap items-end gap-3">
          {/* Verified toggle */}
          <div>
            <label className="block text-xs text-text-muted uppercase tracking-widest mb-1.5">Status</label>
            <div className="flex rounded-md overflow-hidden border border-border-subtle">
              {[
                { label: 'All', value: null },
                { label: 'Verified', value: true },
                { label: 'Failed', value: false },
              ].map(({ label, value }) => (
                <button
                  key={label}
                  onClick={() => { setVerifiedFilter(value); handleFilterChange() }}
                  className={`px-3 py-1.5 text-xs font-medium transition-colors ${
                    verifiedFilter === value
                      ? 'bg-accent text-white'
                      : 'bg-bg-primary text-text-muted hover:text-text-primary hover:bg-bg-hover'
                  }`}
                >
                  {label}
                </button>
              ))}
            </div>
          </div>

          {/* Credential type */}
          <div>
            <label htmlFor="cred-type-filter" className="block text-xs text-text-muted uppercase tracking-widest mb-1.5">
              Credential Type
            </label>
            <select
              id="cred-type-filter"
              value={credentialType}
              onChange={(e) => { setCredentialType(e.target.value); handleFilterChange() }}
              className="h-8 px-2.5 pr-7 rounded-md bg-bg-primary border border-border-subtle text-text-primary text-xs focus:outline-none focus:border-accent/60 appearance-none cursor-pointer"
              style={{ backgroundImage: 'url("data:image/svg+xml,%3Csvg xmlns=\'http://www.w3.org/2000/svg\' width=\'12\' height=\'12\' viewBox=\'0 0 24 24\' fill=\'none\' stroke=\'%236b7280\' stroke-width=\'2\' stroke-linecap=\'round\' stroke-linejoin=\'round\'%3E%3Cpolyline points=\'6 9 12 15 18 9\'/%3E%3C/svg%3E")', backgroundRepeat: 'no-repeat', backgroundPosition: 'right 6px center' }}
            >
              <option value="">All types</option>
              {CREDENTIAL_TYPE_OPTIONS.map((t) => (
                <option key={t} value={t}>{t}</option>
              ))}
            </select>
          </div>

          {/* Date range */}
          <div>
            <label htmlFor="from-date" className="block text-xs text-text-muted uppercase tracking-widest mb-1.5">From</label>
            <input
              id="from-date"
              type="date"
              value={fromDate}
              onChange={(e) => { setFromDate(e.target.value); handleFilterChange() }}
              className="h-8 px-2.5 rounded-md bg-bg-primary border border-border-subtle text-text-primary text-xs focus:outline-none focus:border-accent/60 [color-scheme:dark]"
            />
          </div>
          <div>
            <label htmlFor="to-date" className="block text-xs text-text-muted uppercase tracking-widest mb-1.5">To</label>
            <input
              id="to-date"
              type="date"
              value={toDate}
              onChange={(e) => { setToDate(e.target.value); handleFilterChange() }}
              className="h-8 px-2.5 rounded-md bg-bg-primary border border-border-subtle text-text-primary text-xs focus:outline-none focus:border-accent/60 [color-scheme:dark]"
            />
          </div>

          {/* Clear */}
          {(verifiedFilter !== null || credentialType || fromDate || toDate) && (
            <Button
              variant="ghost"
              size="sm"
              onClick={() => {
                setVerifiedFilter(null)
                setCredentialType('')
                setFromDate('')
                setToDate('')
                setPage(0)
              }}
            >
              Clear filters
            </Button>
          )}
        </div>
      </div>

      {/* Table */}
      <div className={`bg-bg-surface rounded-xl border border-border-subtle overflow-hidden transition-opacity ${isFetching ? 'opacity-70' : 'opacity-100'}`}>
        <Table
          columns={columns}
          rows={data?.items ?? []}
          keyExtractor={(row) => row.id}
          onRowClick={(row) => setSelectedRecord(row)}
          loading={!data && isFetching}
          emptyState={
            <div className="flex flex-col items-center gap-2">
              <svg width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="#6b7280" strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round">
                <path d="M9 12h6M9 8h6M9 16h4" />
                <path d="M5 3H19a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z" />
              </svg>
              <p className="text-sm text-text-muted">No verification records match your filters.</p>
            </div>
          }
        />
        <Pagination
          page={page}
          total={data?.total ?? 0}
          size={20}
          onChange={setPage}
          loading={isFetching}
        />
      </div>

      <p className="mt-3 text-xs text-text-muted">
        Click any row to view disclosed claims. Raw VP tokens are never displayed.
      </p>

      {/* Detail panel */}
      <DetailPanel
        record={selectedRecord}
        onClose={() => setSelectedRecord(null)}
        onViewAuditLog={() => { setSelectedRecord(null); navigate('/audit-export') }}
      />
    </section>
  )
}
