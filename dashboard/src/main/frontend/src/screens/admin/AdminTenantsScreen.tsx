import { useState, useEffect, useRef } from 'react'
import { useNavigate } from 'react-router-dom'
import {
  useAdminTenants,
  useSuspendTenant,
  useUnsuspendTenant,
  type Plan,
  type AdminTenant,
} from '../../hooks/useAdminTenants'

// ── Icons ──────────────────────────────────────────────────────────────────

function SearchIcon() {
  return (
    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
      <circle cx="11" cy="11" r="8" /><line x1="21" y1="21" x2="16.65" y2="16.65" />
    </svg>
  )
}

function ChevronRightIcon() {
  return (
    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
      <polyline points="9 18 15 12 9 6" />
    </svg>
  )
}

// ── Helpers ────────────────────────────────────────────────────────────────

const PLAN_LABELS: Record<Plan, string> = { starter: 'Starter', growth: 'Growth', scale: 'Scale' }

const PLAN_BADGE: Record<Plan, string> = {
  starter: 'bg-white/[0.07] text-text-muted border border-white/[0.1]',
  growth: 'bg-blue-900/40 text-blue-400 border border-blue-800/50',
  scale: 'bg-emerald-900/40 text-emerald-400 border border-emerald-800/50',
}

function PlanBadge({ plan }: { plan: Plan }) {
  return (
    <span className={`inline-flex items-center px-2 py-0.5 rounded-full text-xs font-medium ${PLAN_BADGE[plan]}`}>
      {PLAN_LABELS[plan]}
    </span>
  )
}

function StatusBadge({ suspended }: { suspended: boolean }) {
  return suspended ? (
    <span className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-xs font-medium bg-red-900/30 text-red-400 border border-red-800/40">
      <span className="w-1.5 h-1.5 rounded-full bg-red-400 flex-shrink-0" />
      Suspended
    </span>
  ) : (
    <span className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-xs font-medium bg-emerald-900/30 text-emerald-400 border border-emerald-800/40">
      <span className="w-1.5 h-1.5 rounded-full bg-emerald-400 flex-shrink-0" />
      Active
    </span>
  )
}

// ── Confirm dialog ─────────────────────────────────────────────────────────

interface ConfirmDialogProps {
  tenant: AdminTenant
  action: 'suspend' | 'unsuspend'
  onConfirm: () => void
  onCancel: () => void
  loading: boolean
}

function ConfirmDialog({ tenant, action, onConfirm, onCancel, loading }: ConfirmDialogProps) {
  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4">
      <div className="absolute inset-0 bg-black/80 backdrop-blur-sm" onClick={onCancel} />
      <div className="relative w-full max-w-xs bg-bg-surface border border-white/5 rounded-xl shadow-2xl p-6">
        <h3 className="text-sm font-semibold text-text-primary mb-2">
          {action === 'suspend' ? 'Suspend tenant?' : 'Unsuspend tenant?'}
        </h3>
        <p className="text-xs text-text-muted mb-5">
          {action === 'suspend'
            ? `This will disable all API keys for ${tenant.name}. Existing verifications are unaffected.`
            : `This will re-enable API access for ${tenant.name}.`}
        </p>
        <div className="flex gap-2 justify-end">
          <button
            onClick={onCancel}
            className="h-8 px-3 text-xs rounded border border-white/10 text-text-muted hover:text-text-primary hover:bg-white/[0.04] transition-colors"
          >
            Cancel
          </button>
          <button
            onClick={onConfirm}
            disabled={loading}
            className={`h-8 px-3 text-xs rounded font-medium transition-colors disabled:opacity-50 ${
              action === 'suspend'
                ? 'bg-red-600/80 hover:bg-red-600 text-white border border-red-700/50'
                : 'bg-emerald-600/80 hover:bg-emerald-600 text-white border border-emerald-700/50'
            }`}
          >
            {loading ? 'Working…' : action === 'suspend' ? 'Suspend' : 'Unsuspend'}
          </button>
        </div>
      </div>
    </div>
  )
}

// ── Tenant row ─────────────────────────────────────────────────────────────

interface TenantRowProps {
  tenant: AdminTenant
  onAction: (tenant: AdminTenant, action: 'suspend' | 'unsuspend') => void
}

function TenantRow({ tenant, onAction }: TenantRowProps) {
  const navigate = useNavigate()

  return (
    <tr
      className={`border-t border-white/[0.05] hover:bg-white/[0.025] transition-colors cursor-pointer ${
        tenant.suspended ? 'bg-red-500/[0.03]' : ''
      }`}
      onClick={() => navigate(`/admin/tenants/${tenant.id}`)}
    >
      <td className="px-5 py-3.5">
        <span className="text-sm text-text-primary font-medium">{tenant.name}</span>
      </td>
      <td className="px-5 py-3.5">
        <PlanBadge plan={tenant.plan} />
      </td>
      <td className="px-5 py-3.5 tabular-nums text-sm text-text-primary">
        {tenant.verificationCount.toLocaleString()}
      </td>
      <td className="px-5 py-3.5">
        <StatusBadge suspended={tenant.suspended} />
      </td>
      <td className="px-5 py-3.5" onClick={(e) => e.stopPropagation()}>
        <div className="flex items-center gap-2">
          <button
            onClick={() => navigate(`/admin/tenants/${tenant.id}`)}
            className="text-xs text-text-muted hover:text-accent transition-colors flex items-center gap-1 py-1"
          >
            View <ChevronRightIcon />
          </button>
          <button
            onClick={() => onAction(tenant, tenant.suspended ? 'unsuspend' : 'suspend')}
            className={`text-xs transition-colors py-1 ${
              tenant.suspended
                ? 'text-emerald-500 hover:text-emerald-400'
                : 'text-red-500 hover:text-red-400'
            }`}
          >
            {tenant.suspended ? 'Unsuspend' : 'Suspend'}
          </button>
        </div>
      </td>
    </tr>
  )
}

// ── Skeleton ───────────────────────────────────────────────────────────────

function SkeletonRows() {
  return (
    <>
      {Array.from({ length: 5 }, (_, i) => (
        <tr key={i} className="border-t border-white/[0.05] animate-pulse">
          <td className="px-5 py-4"><div className="h-3 w-36 bg-white/[0.07] rounded" /></td>
          <td className="px-5 py-4"><div className="h-5 w-16 bg-white/[0.07] rounded-full" /></td>
          <td className="px-5 py-4"><div className="h-3 w-16 bg-white/[0.07] rounded" /></td>
          <td className="px-5 py-4"><div className="h-5 w-16 bg-white/[0.07] rounded-full" /></td>
          <td className="px-5 py-4"><div className="h-3 w-24 bg-white/[0.07] rounded" /></td>
        </tr>
      ))}
    </>
  )
}

// ── Main ───────────────────────────────────────────────────────────────────

type PlanFilter = Plan | 'all'

export default function AdminTenantsScreen() {
  const [search, setSearch] = useState('')
  const [debouncedSearch, setDebouncedSearch] = useState('')
  const [planFilter, setPlanFilter] = useState<PlanFilter>('all')
  const [page, setPage] = useState(1)
  const [confirmState, setConfirmState] = useState<{ tenant: AdminTenant; action: 'suspend' | 'unsuspend' } | null>(null)
  const debounceRef = useRef<ReturnType<typeof setTimeout> | null>(null)

  // Debounce search
  useEffect(() => {
    if (debounceRef.current) clearTimeout(debounceRef.current)
    debounceRef.current = setTimeout(() => {
      setDebouncedSearch(search)
      setPage(1)
    }, 300)
    return () => {
      if (debounceRef.current) clearTimeout(debounceRef.current)
    }
  }, [search])

  const { data, isLoading } = useAdminTenants({ page, search: debouncedSearch, plan: planFilter })
  const suspendMutation = useSuspendTenant()
  const unsuspendMutation = useUnsuspendTenant()

  const totalPages = data ? Math.ceil(data.total / 10) : 1
  const isMutating = suspendMutation.isPending || unsuspendMutation.isPending

  const handleAction = (tenant: AdminTenant, action: 'suspend' | 'unsuspend') => {
    setConfirmState({ tenant, action })
  }

  const handleConfirm = async () => {
    if (!confirmState) return
    if (confirmState.action === 'suspend') {
      await suspendMutation.mutateAsync({ id: confirmState.tenant.id })
    } else {
      await unsuspendMutation.mutateAsync({ id: confirmState.tenant.id })
    }
    setConfirmState(null)
  }

  return (
    <section aria-labelledby="admin-tenants-heading">
      {/* Header */}
      <div className="mb-6 flex items-start justify-between gap-4">
        <div>
          <h2 id="admin-tenants-heading" className="text-xl font-semibold text-text-primary tracking-tight">
            Tenants
          </h2>
          <p className="text-sm text-text-muted mt-1">
            {data ? `${data.total} tenant${data.total !== 1 ? 's' : ''}` : 'Loading…'}
          </p>
        </div>
      </div>

      {/* Filters */}
      <div className="flex flex-col sm:flex-row gap-3 mb-5">
        <div className="relative flex-1 max-w-72">
          <span className="absolute left-3 top-1/2 -translate-y-1/2 text-text-muted pointer-events-none">
            <SearchIcon />
          </span>
          <input
            type="search"
            placeholder="Search tenants…"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            className="w-full h-9 pl-8 pr-3 rounded-md bg-bg-surface border border-border-subtle text-sm text-text-primary placeholder:text-text-muted/50 focus:outline-none focus:border-accent/50 focus:ring-1 focus:ring-accent/20 transition-colors"
          />
        </div>

        <select
          value={planFilter}
          onChange={(e) => { setPlanFilter(e.target.value as PlanFilter); setPage(1) }}
          className="h-9 px-3 rounded-md bg-bg-surface border border-border-subtle text-sm text-text-primary focus:outline-none focus:border-accent/50 transition-colors cursor-pointer"
          aria-label="Filter by plan"
        >
          <option value="all">All plans</option>
          <option value="starter">Starter</option>
          <option value="growth">Growth</option>
          <option value="scale">Scale</option>
        </select>
      </div>

      {/* Table */}
      <div className="bg-[#0d1424] border border-white/[0.08] rounded-xl overflow-hidden">
        <table className="w-full" aria-label="Tenant list">
          <thead>
            <tr className="bg-white/[0.02]">
              {['Name', 'Plan', 'Verifications', 'Status', 'Actions'].map((h) => (
                <th key={h} className="px-5 py-3 text-left text-xs text-text-muted uppercase tracking-widest font-medium">
                  {h}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {isLoading ? (
              <SkeletonRows />
            ) : !data || data.tenants.length === 0 ? (
              <tr>
                <td colSpan={5} className="px-5 py-12 text-center text-sm text-text-muted">
                  No tenants match your filters.
                </td>
              </tr>
            ) : (
              data.tenants.map((tenant) => (
                <TenantRow key={tenant.id} tenant={tenant} onAction={handleAction} />
              ))
            )}
          </tbody>
        </table>
      </div>

      {/* Pagination */}
      {totalPages > 1 && (
        <div className="flex items-center justify-center gap-4 mt-5">
          <button
            onClick={() => setPage((p) => Math.max(1, p - 1))}
            disabled={page === 1}
            className="h-8 px-3 text-xs rounded border border-white/10 text-text-muted hover:text-text-primary hover:bg-white/[0.04] disabled:opacity-30 disabled:cursor-not-allowed transition-colors"
          >
            Previous
          </button>
          <span className="text-xs text-text-muted">Page {page} of {totalPages}</span>
          <button
            onClick={() => setPage((p) => Math.min(totalPages, p + 1))}
            disabled={page === totalPages}
            className="h-8 px-3 text-xs rounded border border-white/10 text-text-muted hover:text-text-primary hover:bg-white/[0.04] disabled:opacity-30 disabled:cursor-not-allowed transition-colors"
          >
            Next
          </button>
        </div>
      )}

      {/* Confirm dialog */}
      {confirmState && (
        <ConfirmDialog
          tenant={confirmState.tenant}
          action={confirmState.action}
          onConfirm={handleConfirm}
          onCancel={() => setConfirmState(null)}
          loading={isMutating}
        />
      )}
    </section>
  )
}
