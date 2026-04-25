import { useOverviewStats } from '../hooks/useOverviewStats'
import DailyUsageChart from '../components/billing/DailyUsageChart'

// ── KPI helpers ────────────────────────────────────────────────────────────

function successRateColor(rate: number): string {
  if (rate >= 0.99) return 'text-violet-400'
  if (rate >= 0.97) return 'text-amber-400'
  return 'text-red-400'
}

function latencyColor(p95: number): string {
  if (p95 < 500) return 'text-violet-400'
  if (p95 < 2000) return 'text-amber-400'
  return 'text-red-400'
}

function formatNumber(n: number): string {
  return n.toLocaleString('en-US')
}

// ── Skeleton shimmer ───────────────────────────────────────────────────────

function Shimmer({ className }: { className?: string }) {
  return (
    <div
      className={`animate-pulse rounded bg-white/[0.06] ${className ?? ''}`}
      aria-hidden="true"
    />
  )
}

// ── KPI Tile ───────────────────────────────────────────────────────────────

interface KpiTileProps {
  label: string
  value: string
  valueColor?: string
  subtitle: string
  loading: boolean
}

function KpiTile({ label, value, valueColor = 'text-text-primary', subtitle, loading }: KpiTileProps) {
  return (
    <div style={{ background: 'rgba(255,255,255,0.03)', border: '1px solid rgba(255,255,255,0.08)', borderRadius: 16 }} className="p-5 flex flex-col gap-2">
      <p className="text-[10px] font-semibold uppercase tracking-widest text-text-muted select-none">
        {label}
      </p>
      {loading ? (
        <>
          <Shimmer className="h-8 w-24 mt-1" />
          <Shimmer className="h-3.5 w-32 mt-1" />
        </>
      ) : (
        <>
          <p className={`text-3xl font-bold tabular-nums leading-none ${valueColor}`}>
            {value}
          </p>
          <p className="text-xs text-text-muted">{subtitle}</p>
        </>
      )}
    </div>
  )
}

// ── Quota Bar ──────────────────────────────────────────────────────────────

interface QuotaBarProps {
  used: number
  limit: number
  loading: boolean
}

function QuotaBar({ used, limit, loading }: QuotaBarProps) {
  const pct = Math.min(100, Math.round((used / limit) * 100))
  const isWarning = pct >= 90
  const isElevated = pct >= 80

  const fillClass = isWarning
    ? 'bg-gradient-to-r from-amber-500 to-orange-500'
    : ''

  const fillStyle = isElevated && !isWarning
    ? { background: '#9333ea', boxShadow: '0 0 8px rgba(147,51,234,0.5)' }
    : isWarning
    ? { boxShadow: '0 0 8px rgba(245,158,11,0.5)' }
    : !isWarning
    ? { background: '#9333ea' }
    : {}

  return (
    <div style={{ background: 'rgba(255,255,255,0.03)', border: '1px solid rgba(255,255,255,0.08)', borderRadius: 16 }} className="p-5 flex flex-col gap-4">
      <div>
        <p className="text-[10px] font-semibold uppercase tracking-widest text-text-muted mb-1 select-none">
          Quota Usage
        </p>
        {loading ? (
          <Shimmer className="h-5 w-48 mt-1" />
        ) : (
          <p className="text-sm font-medium text-text-primary">
            Starter Plan{' '}
            <span className="text-text-muted font-normal">·</span>{' '}
            <span className="tabular-nums">{formatNumber(used)}</span>
            <span className="text-text-muted"> / {formatNumber(limit)} verifications</span>
          </p>
        )}
      </div>

      {loading ? (
        <Shimmer className="h-2.5 w-full rounded-full" />
      ) : (
        <div className="space-y-1.5">
          <div
            className="w-full h-2.5 rounded-full bg-white/[0.06] overflow-hidden"
            role="progressbar"
            aria-valuenow={pct}
            aria-valuemin={0}
            aria-valuemax={100}
            aria-label={`${pct}% of quota used`}
          >
            <div
              className={`h-full rounded-full transition-all duration-700 ${fillClass}`}
              style={{ width: `${pct}%`, ...fillStyle }}
            />
          </div>
          <div className="flex items-center justify-between">
            <span className="text-xs text-text-muted tabular-nums">{pct}% used</span>
            <span className="text-xs text-text-muted tabular-nums">{formatNumber(limit - used)} remaining</span>
          </div>
        </div>
      )}

      {!loading && (
        <p className="text-xs text-text-muted/70 border-t border-white/[0.06] pt-3">
          Upgrade to <span style={{ color: '#a78bfa' }} className="font-medium">Growth</span> for 10× more capacity at €499/mo
        </p>
      )}
    </div>
  )
}

// ── Top Claim Types ────────────────────────────────────────────────────────

interface ClaimTypesProps {
  items: { name: string; count: number }[]
  loading: boolean
}

function TopClaimTypes({ items, loading }: ClaimTypesProps) {
  const maxCount = items.length > 0 ? items[0].count : 1

  return (
    <div className="bg-[#0d1424] border border-white/[0.08] rounded-xl p-5 flex flex-col gap-4">
      <p className="text-[10px] font-semibold uppercase tracking-widest text-text-muted select-none">
        Top Claim Types
      </p>

      {loading ? (
        <div className="space-y-3">
          {Array.from({ length: 5 }).map((_, i) => (
            <div key={i} className="flex items-center gap-3">
              <Shimmer className="h-3.5 w-24 flex-shrink-0" />
              <Shimmer className="h-2 flex-1" />
              <Shimmer className="h-3.5 w-10 flex-shrink-0" />
            </div>
          ))}
        </div>
      ) : (
        <div className="space-y-3">
          {items.map((item) => {
            const barPct = Math.round((item.count / maxCount) * 100)
            return (
              <div key={item.name} className="flex items-center gap-3">
                <span className="text-xs font-mono text-text-muted w-24 flex-shrink-0 truncate" title={item.name}>
                  {item.name}
                </span>
                <div className="flex-1 h-2 rounded-full bg-white/[0.06] overflow-hidden">
                  <div
                    className="h-full rounded-full bg-violet-600/80 transition-all duration-500"
                    style={{ width: `${barPct}%` }}
                  />
                </div>
                <span className="text-xs tabular-nums text-text-muted w-12 text-right flex-shrink-0">
                  {formatNumber(item.count)}
                </span>
              </div>
            )
          })}
        </div>
      )}
    </div>
  )
}

// ── First Verification Empty State ────────────────────────────────────────

function FirstVerificationCard() {
  const curlSnippet = `curl -X POST https://api.eudi-verifier.eu/v1/verify \\
  -H "X-API-Key: sk_test_..." \\
  -H "Content-Type: application/json" \\
  -d '{"type": "eu.europa.ec.eudi.pid.1"}'`

  return (
    <div
      style={{
        background: 'rgba(255,255,255,0.02)',
        border: '1px solid rgba(255,255,255,0.07)',
        borderRadius: 16,
        padding: 32,
        marginBottom: 24,
      }}
    >
      {/* Shield icon */}
      <div style={{ marginBottom: 16 }}>
        <svg
          width="36"
          height="36"
          viewBox="0 0 24 24"
          fill="none"
          stroke="#a855f7"
          strokeWidth="1.75"
          strokeLinecap="round"
          strokeLinejoin="round"
          aria-hidden="true"
        >
          <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" />
        </svg>
      </div>

      <p style={{ fontSize: 16, fontWeight: 700, color: '#f9fafb', marginBottom: 6 }}>
        Make your first verification
      </p>
      <p style={{ fontSize: 14, color: 'rgba(255,255,255,0.45)', marginBottom: 20, lineHeight: 1.6 }}>
        Use your API key to call the verification endpoint:
      </p>

      {/* Code block */}
      <pre
        style={{
          background: 'rgba(0,0,0,0.3)',
          borderRadius: 8,
          padding: 16,
          fontFamily: 'monospace',
          fontSize: 12,
          color: 'rgba(255,255,255,0.7)',
          overflowX: 'auto',
          marginBottom: 20,
          lineHeight: 1.7,
          whiteSpace: 'pre',
        }}
      >
        {curlSnippet}
      </pre>

      <a
        href="/docs/developer-guide.html"
        style={{ color: '#a855f7', fontSize: 14, textDecoration: 'none', fontWeight: 500 }}
      >
        → View API docs
      </a>
    </div>
  )
}

// ── Main Screen ────────────────────────────────────────────────────────────

export default function OverviewScreen() {
  const { data: stats, isLoading } = useOverviewStats()

  const successRateFmt = stats ? `${(stats.success_rate * 100).toFixed(1)}%` : '—'
  const p95Fmt = stats ? `${stats.p95_latency_ms}ms` : '—'
  const totalFmt = stats ? formatNumber(stats.total_verifications) : '—'
  const yesterdayFmt = stats ? formatNumber(stats.yesterday_count) : '—'

  const showEmptyState = !isLoading && stats?.total_verifications === 0

  return (
    <section aria-labelledby="overview-heading">
      {/* Page header */}
      <div className="mb-6">
        <h2
          id="overview-heading"
          className="text-xl font-semibold text-text-primary tracking-tight"
        >
          Overview
        </h2>
        <p className="text-sm text-text-muted mt-1">
          Verification activity · current month
        </p>
      </div>

      {/* Empty state — shown only when zero verifications */}
      {showEmptyState && <FirstVerificationCard />}

      {/* KPI tiles — 2-col mobile, 4-col lg */}
      <div className="grid grid-cols-2 lg:grid-cols-4 gap-4 mb-6">
        <KpiTile
          label="Total Verifications"
          value={totalFmt}
          subtitle="+18% vs last month"
          loading={isLoading}
        />
        <KpiTile
          label="Yesterday"
          value={yesterdayFmt}
          subtitle="verifications processed"
          loading={isLoading}
        />
        <KpiTile
          label="Success Rate"
          value={successRateFmt}
          valueColor={stats ? successRateColor(stats.success_rate) : 'text-text-primary'}
          subtitle="last 30 days"
          loading={isLoading}
        />
        <KpiTile
          label="p95 Latency"
          value={p95Fmt}
          valueColor={stats ? latencyColor(stats.p95_latency_ms) : 'text-text-primary'}
          subtitle={stats ? `avg ${stats.avg_latency_ms}ms` : 'avg —'}
          loading={isLoading}
        />
      </div>

      {/* Daily chart */}
      <div className="bg-[#0d1424] border border-white/[0.08] rounded-xl p-5 mb-6">
        <p className="text-[10px] font-semibold uppercase tracking-widest text-text-muted mb-4 select-none">
          Daily Verification Activity
        </p>
        {isLoading ? (
          <Shimmer className="h-[200px] w-full" />
        ) : (
          <DailyUsageChart data={stats?.daily_usage ?? []} />
        )}
      </div>

      {/* Bottom two-column row */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
        <QuotaBar
          used={stats?.quota_used ?? 0}
          limit={stats?.quota_limit ?? 2000}
          loading={isLoading}
        />
        <TopClaimTypes
          items={stats?.top_claim_types ?? []}
          loading={isLoading}
        />
      </div>
    </section>
  )
}
