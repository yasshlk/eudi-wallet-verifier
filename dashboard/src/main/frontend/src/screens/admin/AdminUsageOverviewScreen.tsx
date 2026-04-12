import { usePlatformUsageSummary, type Plan } from '../../hooks/useAdminTenants'

// ── Helpers ────────────────────────────────────────────────────────────────

function formatCurrency(amount: number): string {
  return new Intl.NumberFormat('fr-FR', { style: 'currency', currency: 'EUR', minimumFractionDigits: 0 }).format(amount)
}

const PLAN_BADGE: Record<Plan, string> = {
  starter: 'bg-white/[0.07] text-text-muted border border-white/[0.1]',
  growth: 'bg-blue-900/40 text-blue-400 border border-blue-800/50',
  scale: 'bg-emerald-900/40 text-emerald-400 border border-emerald-800/50',
}
const PLAN_LABELS: Record<Plan, string> = { starter: 'Starter', growth: 'Growth', scale: 'Scale' }

// ── Stat card ──────────────────────────────────────────────────────────────

interface StatCardProps {
  label: string
  value: string | number
  sub?: string
  accent?: boolean
}

function StatCard({ label, value, sub, accent }: StatCardProps) {
  return (
    <article className="bg-[#0d1424] border border-white/[0.07] rounded-xl p-5">
      <p className="text-xs text-text-muted uppercase tracking-widest mb-3">{label}</p>
      <p className={`text-3xl font-bold tabular-nums tracking-tight ${accent ? 'text-accent' : 'text-text-primary'}`}>
        {value}
      </p>
      {sub && <p className="text-xs text-text-muted mt-1.5">{sub}</p>}
    </article>
  )
}

// ── Skeleton ───────────────────────────────────────────────────────────────

function Skeleton() {
  return (
    <div className="animate-pulse space-y-6">
      <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
        {Array.from({ length: 4 }, (_, i) => (
          <div key={i} className="h-28 bg-white/[0.05] rounded-xl" />
        ))}
      </div>
      <div className="h-64 bg-white/[0.05] rounded-xl" />
    </div>
  )
}

// ── Main ───────────────────────────────────────────────────────────────────

export default function AdminUsageOverviewScreen() {
  const { data, isLoading, isError } = usePlatformUsageSummary()

  return (
    <section aria-labelledby="admin-usage-heading">
      <div className="mb-6">
        <h2 id="admin-usage-heading" className="text-xl font-semibold text-text-primary tracking-tight">
          Platform Usage
        </h2>
        <p className="text-sm text-text-muted mt-1">Real-time overview across all tenants</p>
      </div>

      {isLoading ? (
        <Skeleton />
      ) : isError || !data ? (
        <div className="py-16 text-center text-text-muted text-sm">Failed to load platform data.</div>
      ) : (
        <div className="space-y-6">
          {/* Stat cards */}
          <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
            <StatCard
              label="Total Tenants"
              value={data.totalTenants}
              sub={`${data.activeToday} active today`}
            />
            <StatCard
              label="Active Today"
              value={data.activeToday}
              sub={`${Math.round((data.activeToday / Math.max(1, data.totalTenants)) * 100)}% of total`}
              accent
            />
            <StatCard
              label="Verifications This Month"
              value={data.totalVerificationsThisMonth.toLocaleString()}
              sub="across all plans"
            />
            <StatCard
              label="MRR"
              value={formatCurrency(data.revenueThisMonth)}
              sub="current billing cycle"
              accent
            />
          </div>

          {/* Top tenants table */}
          <div className="bg-[#0d1424] border border-white/[0.07] rounded-xl overflow-hidden">
            <div className="px-5 py-4 border-b border-white/[0.06] flex items-baseline justify-between">
              <h3 className="text-sm font-semibold text-text-primary">Top Tenants by Usage</h3>
              <span className="text-xs text-text-muted">{data.topTenants.length} tenants</span>
            </div>
            <table className="w-full" aria-label="Top tenants by verification count">
              <thead>
                <tr className="bg-white/[0.015]">
                  {['Rank', 'Tenant', 'Plan', 'Verifications'].map((h) => (
                    <th key={h} className="px-5 py-3 text-left text-xs text-text-muted uppercase tracking-widest font-medium">
                      {h}
                    </th>
                  ))}
                </tr>
              </thead>
              <tbody>
                {data.topTenants.map((tenant, index) => (
                  <tr
                    key={tenant.id}
                    className="border-t border-white/[0.04] hover:bg-white/[0.025] transition-colors"
                  >
                    <td className="px-5 py-3.5">
                      <span className={`text-sm font-semibold tabular-nums ${
                        index === 0 ? 'text-amber-400' : index === 1 ? 'text-text-muted' : 'text-text-muted/60'
                      }`}>
                        #{index + 1}
                      </span>
                    </td>
                    <td className="px-5 py-3.5 text-sm text-text-primary font-medium">
                      {tenant.name}
                    </td>
                    <td className="px-5 py-3.5">
                      <span className={`inline-flex items-center px-2 py-0.5 rounded-full text-xs font-medium ${PLAN_BADGE[tenant.plan]}`}>
                        {PLAN_LABELS[tenant.plan]}
                      </span>
                    </td>
                    <td className="px-5 py-3.5 text-sm tabular-nums text-text-primary">
                      {tenant.count.toLocaleString()}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}
    </section>
  )
}
