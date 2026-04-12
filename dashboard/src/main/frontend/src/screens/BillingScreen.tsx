import { useState } from 'react'
import {
  useBillingSummary,
  useDailyUsage,
  useInvoices,
  type Invoice,
} from '../hooks/useBilling'
import CostWidget from '../components/billing/CostWidget'
import DailyUsageChart from '../components/billing/DailyUsageChart'

// ── Helpers ────────────────────────────────────────────────────────────────

function getCurrentMonth(): string {
  const now = new Date()
  const year = now.getFullYear()
  const mon = String(now.getMonth() + 1).padStart(2, '0')
  return `${year}-${mon}`
}

function formatMonthLabel(month: string): string {
  const [year, mon] = month.split('-').map(Number)
  return new Intl.DateTimeFormat('en-GB', { month: 'long', year: 'numeric' }).format(
    new Date(year, mon - 1, 1),
  )
}

function prevMonth(month: string): string {
  const [year, mon] = month.split('-').map(Number)
  const d = new Date(year, mon - 2, 1)
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`
}

function nextMonth(month: string): string {
  const [year, mon] = month.split('-').map(Number)
  const d = new Date(year, mon, 1)
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`
}

function formatCurrency(amount: number): string {
  return new Intl.NumberFormat('fr-FR', {
    style: 'currency',
    currency: 'EUR',
    minimumFractionDigits: 2,
  }).format(amount)
}

// ── Skeleton ───────────────────────────────────────────────────────────────

function SkeletonCostWidget() {
  return (
    <div className="bg-[#0d1424] border border-white/10 rounded-2xl p-6 animate-pulse">
      <div className="grid grid-cols-1 sm:grid-cols-2 gap-6">
        <div className="space-y-3">
          <div className="h-3 w-24 bg-white/[0.07] rounded" />
          <div className="h-7 w-32 bg-white/[0.07] rounded" />
          <div className="h-2 w-full bg-white/[0.07] rounded-full" />
        </div>
        <div className="space-y-3">
          <div className="h-3 w-28 bg-white/[0.07] rounded" />
          <div className="h-4 w-full bg-white/[0.07] rounded" />
          <div className="h-4 w-full bg-white/[0.07] rounded" />
          <div className="h-6 w-24 bg-white/[0.07] rounded ml-auto" />
        </div>
      </div>
    </div>
  )
}

function SkeletonChart() {
  return (
    <div className="animate-pulse space-y-2">
      <div className="flex items-end gap-1" style={{ height: 160 }}>
        {Array.from({ length: 20 }, (_, i) => (
          <div
            key={i}
            className="flex-1 bg-white/[0.06] rounded-sm"
            style={{ height: `${30 + Math.sin(i) * 25 + 25}%` }}
          />
        ))}
      </div>
      <div className="h-2 w-full bg-white/[0.04] rounded" />
    </div>
  )
}

function SkeletonTable() {
  return (
    <div className="animate-pulse divide-y divide-white/[0.06]">
      {Array.from({ length: 3 }, (_, i) => (
        <div key={i} className="flex items-center gap-4 px-5 py-4">
          <div className="h-3 w-28 bg-white/[0.07] rounded" />
          <div className="h-3 w-20 bg-white/[0.07] rounded ml-auto" />
          <div className="h-5 w-14 bg-white/[0.07] rounded-full" />
          <div className="h-3 w-8 bg-white/[0.07] rounded" />
        </div>
      ))}
    </div>
  )
}

// ── Invoice row ────────────────────────────────────────────────────────────

function InvoiceRow({ invoice }: { invoice: Invoice }) {
  return (
    <tr className="border-t border-white/[0.05] hover:bg-white/[0.02] transition-colors">
      <td className="px-5 py-3.5 text-sm text-text-primary">{invoice.period}</td>
      <td className="px-5 py-3.5 text-sm text-text-primary tabular-nums font-medium">
        {formatCurrency(invoice.amount)}
      </td>
      <td className="px-5 py-3.5">
        {invoice.status === 'paid' ? (
          <span className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-xs font-medium bg-emerald-900/40 text-emerald-400 border border-emerald-800/50">
            <span className="w-1.5 h-1.5 rounded-full bg-emerald-400 flex-shrink-0" />
            Paid
          </span>
        ) : (
          <span className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-xs font-medium bg-amber-900/40 text-amber-400 border border-amber-800/50">
            <span className="w-1.5 h-1.5 rounded-full bg-amber-400 flex-shrink-0" />
            Pending
          </span>
        )}
      </td>
      <td className="px-5 py-3.5">
        {invoice.pdfUrl ? (
          <a
            href={invoice.pdfUrl}
            className="inline-flex items-center gap-1.5 text-xs text-accent hover:text-emerald-300 transition-colors"
            aria-label={`Download PDF for ${invoice.period}`}
            download
          >
            <svg
              width="14"
              height="14"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              strokeWidth="2"
              strokeLinecap="round"
              strokeLinejoin="round"
              aria-hidden="true"
            >
              <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4" />
              <polyline points="7 10 12 15 17 10" />
              <line x1="12" y1="15" x2="12" y2="3" />
            </svg>
            PDF
          </a>
        ) : (
          <span className="text-text-muted/40 text-xs select-none">—</span>
        )}
      </td>
    </tr>
  )
}

// ── Main screen ────────────────────────────────────────────────────────────

export default function BillingScreen() {
  const [month, setMonth] = useState(getCurrentMonth)
  const currentMonth = getCurrentMonth()
  const isCurrentMonth = month === currentMonth

  const summaryQuery = useBillingSummary(month)
  const dailyQuery = useDailyUsage(month)
  const invoicesQuery = useInvoices()

  return (
    <section aria-labelledby="billing-heading">
      {/* Page header */}
      <div className="mb-7">
        <h2
          id="billing-heading"
          className="text-xl font-semibold text-text-primary tracking-tight"
        >
          Billing
        </h2>
        <p className="text-sm text-text-muted mt-1">
          Usage and invoices for your Starter plan
        </p>
      </div>

      {/* Month navigation */}
      <div className="flex items-center justify-center gap-4 mb-6">
        <button
          onClick={() => setMonth(prevMonth(month))}
          className="w-8 h-8 flex items-center justify-center rounded-lg border border-white/10 text-text-muted hover:text-text-primary hover:border-white/20 hover:bg-white/[0.04] transition-all"
          aria-label="Previous month"
        >
          <svg
            width="14"
            height="14"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            strokeWidth="2.5"
            strokeLinecap="round"
            strokeLinejoin="round"
          >
            <polyline points="15 18 9 12 15 6" />
          </svg>
        </button>

        <span className="text-base font-semibold text-text-primary w-44 text-center select-none">
          {formatMonthLabel(month)}
        </span>

        <button
          onClick={() => setMonth(nextMonth(month))}
          disabled={isCurrentMonth}
          className="w-8 h-8 flex items-center justify-center rounded-lg border border-white/10 text-text-muted hover:text-text-primary hover:border-white/20 hover:bg-white/[0.04] transition-all disabled:opacity-30 disabled:cursor-not-allowed disabled:hover:border-white/10 disabled:hover:bg-transparent disabled:hover:text-text-muted"
          aria-label="Next month"
        >
          <svg
            width="14"
            height="14"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            strokeWidth="2.5"
            strokeLinecap="round"
            strokeLinejoin="round"
          >
            <polyline points="9 18 15 12 9 6" />
          </svg>
        </button>
      </div>

      {/* Cost widget */}
      <div className="mb-6">
        {summaryQuery.isLoading || !summaryQuery.data ? (
          <SkeletonCostWidget />
        ) : (
          <CostWidget summary={summaryQuery.data} />
        )}
      </div>

      {/* Daily usage chart */}
      <div className="bg-[#0d1424] border border-white/10 rounded-2xl px-6 py-5 mb-6">
        <div className="flex items-baseline justify-between mb-5">
          <h3 className="text-sm font-semibold text-text-primary tracking-tight">
            Daily Verification Activity
          </h3>
          {dailyQuery.data && (
            <p className="text-xs text-text-muted">
              {dailyQuery.data.length} days recorded
            </p>
          )}
        </div>

        {dailyQuery.isLoading || !dailyQuery.data ? (
          <SkeletonChart />
        ) : dailyQuery.data.length === 0 ? (
          <div className="flex flex-col items-center justify-center py-10 text-text-muted">
            <svg
              width="28"
              height="28"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              strokeWidth="1.5"
              strokeLinecap="round"
              strokeLinejoin="round"
              className="mb-2 opacity-40"
            >
              <polyline points="22 12 18 12 15 21 9 3 6 12 2 12" />
            </svg>
            <p className="text-sm">No activity recorded for this period.</p>
          </div>
        ) : (
          <DailyUsageChart data={dailyQuery.data} />
        )}
      </div>

      {/* Invoices */}
      <div className="bg-[#0d1424] border border-white/10 rounded-2xl overflow-hidden">
        <div className="px-5 py-4 border-b border-white/[0.06]">
          <h3 className="text-sm font-semibold text-text-primary tracking-tight">Invoices</h3>
        </div>

        {invoicesQuery.isLoading ? (
          <SkeletonTable />
        ) : !invoicesQuery.data || invoicesQuery.data.length === 0 ? (
          <div className="flex flex-col items-center justify-center py-12 text-text-muted">
            <svg
              width="32"
              height="32"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              strokeWidth="1.25"
              strokeLinecap="round"
              strokeLinejoin="round"
              className="mb-3 opacity-30"
            >
              <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z" />
              <polyline points="14 2 14 8 20 8" />
              <line x1="16" y1="13" x2="8" y2="13" />
              <line x1="16" y1="17" x2="8" y2="17" />
              <polyline points="10 9 9 9 8 9" />
            </svg>
            <p className="text-sm">No invoices yet.</p>
            <p className="text-xs mt-1 opacity-60">Your first invoice will appear after your billing cycle ends.</p>
          </div>
        ) : (
          <table className="w-full" aria-label="Invoice history">
            <thead>
              <tr>
                <th className="px-5 py-3 text-left text-xs text-text-muted uppercase tracking-widest font-medium">
                  Period
                </th>
                <th className="px-5 py-3 text-left text-xs text-text-muted uppercase tracking-widest font-medium">
                  Amount
                </th>
                <th className="px-5 py-3 text-left text-xs text-text-muted uppercase tracking-widest font-medium">
                  Status
                </th>
                <th className="px-5 py-3 text-left text-xs text-text-muted uppercase tracking-widest font-medium">
                  PDF
                </th>
              </tr>
            </thead>
            <tbody>
              {invoicesQuery.data.map((invoice) => (
                <InvoiceRow key={invoice.id} invoice={invoice} />
              ))}
            </tbody>
          </table>
        )}
      </div>
    </section>
  )
}
