import { useState } from 'react'
import { useParams, useNavigate } from 'react-router-dom'
import {
  useAdminTenantDetail,
  useSuspendTenant,
  useUnsuspendTenant,
  type Plan,
} from '../../hooks/useAdminTenants'

// ── Helpers ────────────────────────────────────────────────────────────────

const PLAN_LABELS: Record<Plan, string> = { starter: 'Starter', growth: 'Growth', scale: 'Scale' }
const PLAN_BADGE: Record<Plan, string> = {
  starter: 'bg-white/[0.07] text-text-muted border border-white/[0.1]',
  growth: 'bg-blue-900/40 text-blue-400 border border-blue-800/50',
  scale: 'bg-emerald-900/40 text-emerald-400 border border-emerald-800/50',
}

function formatDate(iso: string): string {
  return new Intl.DateTimeFormat('en-GB', { day: 'numeric', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit' }).format(new Date(iso))
}

function formatCurrency(amount: number): string {
  return new Intl.NumberFormat('fr-FR', { style: 'currency', currency: 'EUR', minimumFractionDigits: 2 }).format(amount)
}

// ── Sub-components ─────────────────────────────────────────────────────────

function BackButton() {
  const navigate = useNavigate()
  return (
    <button
      onClick={() => navigate('/admin/tenants')}
      className="inline-flex items-center gap-1.5 text-xs text-text-muted hover:text-text-primary transition-colors mb-6"
    >
      <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
        <polyline points="15 18 9 12 15 6" />
      </svg>
      Back to Tenants
    </button>
  )
}

type TabId = 'overview' | 'usage' | 'invoices' | 'audit'

interface TabProps {
  id: TabId
  active: TabId
  label: string
  onClick: (id: TabId) => void
}

function Tab({ id, active, label, onClick }: TabProps) {
  return (
    <button
      role="tab"
      aria-selected={id === active}
      onClick={() => onClick(id)}
      className={`px-4 py-2.5 text-sm font-medium border-b-2 transition-colors whitespace-nowrap ${
        id === active
          ? 'border-accent text-accent'
          : 'border-transparent text-text-muted hover:text-text-primary hover:border-white/20'
      }`}
    >
      {label}
    </button>
  )
}

// ── Tabs ───────────────────────────────────────────────────────────────────

function OverviewTab({ detail, suspendMutation, unsuspendMutation }: {
  detail: ReturnType<typeof useAdminTenantDetail>['data']
  suspendMutation: ReturnType<typeof useSuspendTenant>
  unsuspendMutation: ReturnType<typeof useUnsuspendTenant>
}) {
  if (!detail) return null

  return (
    <div className="space-y-6">
      {/* Metadata grid */}
      <div className="grid grid-cols-2 sm:grid-cols-4 gap-4">
        {[
          { label: 'Tenant ID', value: <span className="font-mono text-xs">{detail.id}</span> },
          { label: 'Plan', value: <span className={`inline-flex items-center px-2 py-0.5 rounded-full text-xs font-medium ${PLAN_BADGE[detail.plan]}`}>{PLAN_LABELS[detail.plan]}</span> },
          { label: 'Created', value: formatDate(detail.createdAt) },
          { label: 'Status', value: detail.suspended ? <span className="text-red-400 text-sm">Suspended</span> : <span className="text-emerald-400 text-sm">Active</span> },
        ].map(({ label, value }) => (
          <div key={label} className="bg-[#0d1424] border border-white/[0.07] rounded-xl p-4">
            <p className="text-xs text-text-muted uppercase tracking-widest mb-1.5">{label}</p>
            <div className="text-sm text-text-primary">{value}</div>
          </div>
        ))}
      </div>

      {/* API Keys */}
      <div className="bg-[#0d1424] border border-white/[0.07] rounded-xl overflow-hidden">
        <div className="px-5 py-3.5 border-b border-white/[0.06]">
          <h4 className="text-sm font-semibold text-text-primary">API Keys</h4>
        </div>
        <div className="divide-y divide-white/[0.05]">
          {detail.apiKeys.map((key) => (
            <div key={key.id} className="flex items-center justify-between px-5 py-3.5">
              <code className="text-xs font-mono text-text-muted">{key.prefix}</code>
              <span className="text-xs text-text-muted/60">{formatDate(key.createdAt)}</span>
            </div>
          ))}
        </div>
      </div>

      {/* Suspend / Unsuspend */}
      <div className="flex">
        {detail.suspended ? (
          <button
            onClick={() => unsuspendMutation.mutate({ id: detail.id })}
            disabled={unsuspendMutation.isPending}
            className="h-8 px-4 text-xs rounded font-medium bg-emerald-600/20 text-emerald-400 border border-emerald-700/40 hover:bg-emerald-600/30 transition-colors disabled:opacity-50"
          >
            {unsuspendMutation.isPending ? 'Working…' : 'Unsuspend Tenant'}
          </button>
        ) : (
          <button
            onClick={() => suspendMutation.mutate({ id: detail.id })}
            disabled={suspendMutation.isPending}
            className="h-8 px-4 text-xs rounded font-medium bg-red-600/20 text-red-400 border border-red-700/40 hover:bg-red-600/30 transition-colors disabled:opacity-50"
          >
            {suspendMutation.isPending ? 'Working…' : 'Suspend Tenant'}
          </button>
        )}
      </div>
    </div>
  )
}

function UsageTab({ detail }: { detail: ReturnType<typeof useAdminTenantDetail>['data'] }) {
  if (!detail) return null

  const usagePercent = Math.min(100, (detail.quotaUsed / detail.quotaLimit) * 100)
  const isNearLimit = usagePercent >= 80
  const maxCount = Math.max(...detail.dailyVerifications.map((d) => d.count), 1)

  return (
    <div className="space-y-6">
      {/* Quota summary */}
      <div className="bg-[#0d1424] border border-white/[0.07] rounded-xl p-5">
        <div className="flex items-baseline justify-between mb-3">
          <p className="text-xs text-text-muted uppercase tracking-widest">Quota Used</p>
          <span className="text-xs text-text-muted">{usagePercent.toFixed(0)}%</span>
        </div>
        <div className="flex items-baseline gap-1 mb-3">
          <span className={`text-2xl font-bold tabular-nums ${isNearLimit ? 'text-amber-400' : 'text-text-primary'}`}>
            {detail.quotaUsed.toLocaleString()}
          </span>
          <span className="text-text-muted text-sm">/ {detail.quotaLimit.toLocaleString()}</span>
        </div>
        <div className="h-2 rounded-full bg-white/[0.07] overflow-hidden">
          <div
            className="h-full rounded-full transition-all duration-500"
            style={{
              width: `${usagePercent}%`,
              background: isNearLimit ? 'linear-gradient(90deg,#10b981,#f59e0b)' : '#10b981',
              boxShadow: `0 0 8px rgba(${isNearLimit ? '245,158,11' : '16,185,129'},0.4)`,
            }}
          />
        </div>
      </div>

      {/* Daily bar chart (no library — pure divs) */}
      <div className="bg-[#0d1424] border border-white/[0.07] rounded-xl p-5">
        <p className="text-xs text-text-muted uppercase tracking-widest mb-5">Daily Activity (last 30 days)</p>
        <div className="flex items-end gap-[2px]" style={{ height: 120 }} role="img" aria-label="Daily verification activity chart">
          {detail.dailyVerifications.map((d) => {
            const heightPct = (d.count / maxCount) * 100
            return (
              <div
                key={d.date}
                title={`${d.date}: ${d.count.toLocaleString()} verifications`}
                className="flex-1 rounded-sm bg-emerald-500/30 hover:bg-emerald-500/50 transition-colors"
                style={{
                  height: `${Math.max(4, heightPct)}%`,
                  minWidth: 4,
                }}
              />
            )
          })}
        </div>
        <div className="flex justify-between mt-2 text-[10px] text-text-muted/50">
          <span>{detail.dailyVerifications[0]?.date.slice(5)}</span>
          <span>{detail.dailyVerifications[detail.dailyVerifications.length - 1]?.date.slice(5)}</span>
        </div>
      </div>
    </div>
  )
}

function InvoicesTab({ detail }: { detail: ReturnType<typeof useAdminTenantDetail>['data'] }) {
  if (!detail) return null

  return (
    <div className="bg-[#0d1424] border border-white/[0.07] rounded-xl overflow-hidden">
      <table className="w-full" aria-label="Tenant invoices">
        <thead>
          <tr className="bg-white/[0.02]">
            {['Period', 'Amount', 'Status', 'PDF'].map((h) => (
              <th key={h} className="px-5 py-3 text-left text-xs text-text-muted uppercase tracking-widest font-medium">{h}</th>
            ))}
          </tr>
        </thead>
        <tbody>
          {detail.invoices.map((inv) => (
            <tr key={inv.id} className="border-t border-white/[0.05] hover:bg-white/[0.02] transition-colors">
              <td className="px-5 py-3.5 text-sm text-text-primary">{inv.period}</td>
              <td className="px-5 py-3.5 text-sm tabular-nums font-medium text-text-primary">{formatCurrency(inv.amount)}</td>
              <td className="px-5 py-3.5">
                {inv.status === 'paid' ? (
                  <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-xs bg-emerald-900/30 text-emerald-400 border border-emerald-800/40">Paid</span>
                ) : inv.status === 'overdue' ? (
                  <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-xs bg-red-900/30 text-red-400 border border-red-800/40">Overdue</span>
                ) : (
                  <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-xs bg-amber-900/30 text-amber-400 border border-amber-800/40">Pending</span>
                )}
              </td>
              <td className="px-5 py-3.5">
                {inv.pdfUrl ? (
                  <a href={inv.pdfUrl} className="text-xs text-accent hover:text-emerald-300 transition-colors">PDF</a>
                ) : (
                  <span className="text-text-muted/40 text-xs">—</span>
                )}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

function AuditTab({ detail }: { detail: ReturnType<typeof useAdminTenantDetail>['data'] }) {
  if (!detail) return null

  return (
    <div className="bg-[#0d1424] border border-white/[0.07] rounded-xl overflow-hidden">
      <div className="divide-y divide-white/[0.05]">
        {detail.auditLog.map((entry) => (
          <div key={entry.id} className="flex items-center justify-between px-5 py-3.5 hover:bg-white/[0.02] transition-colors">
            <div>
              <p className="text-sm text-text-primary">{entry.action}</p>
              <p className="text-xs text-text-muted mt-0.5">from {entry.ip}</p>
            </div>
            <span className="text-xs text-text-muted/70 tabular-nums whitespace-nowrap ml-6 flex-shrink-0">
              {formatDate(entry.timestamp)}
            </span>
          </div>
        ))}
      </div>
    </div>
  )
}

// ── Skeleton ───────────────────────────────────────────────────────────────

function Skeleton() {
  return (
    <div className="animate-pulse space-y-5">
      <div className="h-7 w-48 bg-white/[0.07] rounded" />
      <div className="grid grid-cols-4 gap-4">
        {Array.from({ length: 4 }, (_, i) => <div key={i} className="h-20 bg-white/[0.05] rounded-xl" />)}
      </div>
      <div className="h-40 bg-white/[0.05] rounded-xl" />
    </div>
  )
}

// ── Main ───────────────────────────────────────────────────────────────────

export default function AdminTenantDetailScreen() {
  const { id = '' } = useParams<{ id: string }>()
  const [activeTab, setActiveTab] = useState<TabId>('overview')
  const { data, isLoading, isError } = useAdminTenantDetail(id)
  const suspendMutation = useSuspendTenant()
  const unsuspendMutation = useUnsuspendTenant()

  return (
    <section aria-labelledby="tenant-detail-heading">
      <BackButton />

      {isLoading ? (
        <Skeleton />
      ) : isError || !data ? (
        <div className="py-16 text-center text-text-muted">
          <p className="text-sm">Tenant not found.</p>
        </div>
      ) : (
        <>
          {/* Header */}
          <div className="mb-6 flex items-start justify-between gap-4">
            <div>
              <h2 id="tenant-detail-heading" className="text-xl font-semibold text-text-primary tracking-tight flex items-center gap-3">
                {data.name}
                {data.suspended && (
                  <span className="text-xs font-medium text-red-400 bg-red-900/30 border border-red-800/40 px-2 py-0.5 rounded-full">
                    Suspended
                  </span>
                )}
              </h2>
              <p className="text-sm text-text-muted mt-1">
                <span className={`inline-flex items-center px-2 py-0.5 rounded-full text-xs font-medium mr-2 ${PLAN_BADGE[data.plan]}`}>
                  {PLAN_LABELS[data.plan]}
                </span>
                {data.verificationCount.toLocaleString()} verifications
              </p>
            </div>
          </div>

          {/* Tabs */}
          <div className="flex border-b border-white/[0.07] mb-6 -mx-1 overflow-x-auto" role="tablist">
            {([
              { id: 'overview' as const, label: 'Overview' },
              { id: 'usage' as const, label: 'Usage' },
              { id: 'invoices' as const, label: 'Invoices' },
              { id: 'audit' as const, label: 'Audit Log' },
            ] as const).map(({ id: tabId, label }) => (
              <Tab key={tabId} id={tabId} active={activeTab} label={label} onClick={setActiveTab} />
            ))}
          </div>

          {/* Tab content */}
          {activeTab === 'overview' && (
            <OverviewTab detail={data} suspendMutation={suspendMutation} unsuspendMutation={unsuspendMutation} />
          )}
          {activeTab === 'usage' && <UsageTab detail={data} />}
          {activeTab === 'invoices' && <InvoicesTab detail={data} />}
          {activeTab === 'audit' && <AuditTab detail={data} />}
        </>
      )}
    </section>
  )
}
