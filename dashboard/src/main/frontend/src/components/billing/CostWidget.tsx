import type { BillingSummary } from '../../hooks/useBilling'

interface CostWidgetProps {
  summary: BillingSummary
}

function formatCurrency(amount: number): string {
  return new Intl.NumberFormat('fr-FR', {
    style: 'currency',
    currency: 'EUR',
    minimumFractionDigits: 2,
  }).format(amount)
}

function formatDate(iso: string): string {
  return new Intl.DateTimeFormat('en-GB', {
    day: 'numeric',
    month: 'long',
    year: 'numeric',
  }).format(new Date(iso))
}

export default function CostWidget({ summary }: CostWidgetProps) {
  const { plan, verifications, quota, cost, overage, nextBillingDate } = summary
  const usagePercent = Math.min(100, (verifications / quota) * 100)
  const isNearLimit = usagePercent >= 80
  const total = cost + overage

  return (
    <article
      className="bg-[#0d1424] border border-white/10 rounded-2xl overflow-hidden"
      aria-label="Current billing period"
    >
      {/* Header band */}
      <div className="flex items-center justify-between px-6 pt-5 pb-4 border-b border-white/[0.06]">
        <div>
          <p className="text-xs text-text-muted uppercase tracking-widest mb-1.5">Current Plan</p>
          <div className="flex items-center gap-2.5">
            <span className="inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-semibold bg-emerald-900/50 text-emerald-400 border border-emerald-700/40 tracking-wide">
              {plan}
            </span>
            <span className="text-text-muted text-xs">€149 / month</span>
          </div>
        </div>
        <div className="text-right">
          <p className="text-xs text-text-muted uppercase tracking-widest mb-1">Next billing</p>
          <p className="text-sm text-text-primary font-medium">{formatDate(nextBillingDate)}</p>
        </div>
      </div>

      {/* Usage + cost */}
      <div className="px-6 py-5 grid grid-cols-1 sm:grid-cols-2 gap-6">
        {/* Verifications */}
        <div>
          <div className="flex items-baseline justify-between mb-3">
            <p className="text-xs text-text-muted uppercase tracking-widest">Verifications</p>
            <span className="text-xs text-text-muted">
              {usagePercent.toFixed(0)}% used
            </span>
          </div>

          {/* Count display */}
          <div className="flex items-baseline gap-1 mb-3">
            <span className={`text-2xl font-bold tabular-nums ${isNearLimit ? 'text-amber-400' : 'text-text-primary'}`}>
              {verifications.toLocaleString()}
            </span>
            <span className="text-text-muted text-sm">/ {quota.toLocaleString()}</span>
          </div>

          {/* Progress bar */}
          <div
            className="h-2 rounded-full bg-white/[0.07] overflow-hidden"
            role="progressbar"
            aria-valuenow={verifications}
            aria-valuemin={0}
            aria-valuemax={quota}
            aria-label={`${verifications} of ${quota} verifications used`}
          >
            <div
              className="h-full rounded-full transition-all duration-500"
              style={{
                width: `${usagePercent}%`,
                background: isNearLimit
                  ? 'linear-gradient(90deg, #10b981, #f59e0b)'
                  : '#10b981',
                boxShadow: isNearLimit
                  ? '0 0 8px rgba(245, 158, 11, 0.5)'
                  : '0 0 8px rgba(16, 185, 129, 0.45)',
              }}
            />
          </div>

          {isNearLimit && (
            <p className="mt-2 text-xs text-amber-400/80">
              Approaching quota — overage billed at €0.20 / verification
            </p>
          )}
        </div>

        {/* Cost breakdown */}
        <div>
          <p className="text-xs text-text-muted uppercase tracking-widest mb-3">Cost breakdown</p>
          <div className="space-y-2">
            <div className="flex items-center justify-between">
              <span className="text-sm text-text-muted">Base</span>
              <span className="text-sm text-text-primary font-medium tabular-nums">
                {formatCurrency(cost)}
              </span>
            </div>
            <div className="flex items-center justify-between">
              <span className="text-sm text-text-muted">Overage</span>
              <span className={`text-sm font-medium tabular-nums ${overage > 0 ? 'text-amber-400' : 'text-text-muted'}`}>
                {formatCurrency(overage)}
              </span>
            </div>
            <div className="h-px bg-white/[0.08] my-1" />
            <div className="flex items-center justify-between">
              <span className="text-sm font-semibold text-text-primary">Total</span>
              <span className="text-lg font-bold text-text-primary tabular-nums">
                {formatCurrency(total)}
              </span>
            </div>
          </div>
        </div>
      </div>
    </article>
  )
}
