import { useQuery } from '@tanstack/react-query'
import { api } from '../lib/api'

// ── Types ──────────────────────────────────────────────────────────────────

export interface BillingSummary {
  plan: string
  verifications: number
  quota: number
  cost: number
  overage: number
  nextBillingDate: string
}

export interface DailyUsage {
  date: string
  count: number
}

export interface Invoice {
  id: string
  period: string
  amount: number
  status: 'paid' | 'pending'
  pdfUrl: string | null
}

// ── Hooks ──────────────────────────────────────────────────────────────────

// month param is kept for API compatibility with BillingScreen (month navigation).
// The backend returns current-period data; the month param is passed as a query
// hint so caching is per-month, even if the backend ignores it for now.
export function useBillingSummary(month: string) {
  return useQuery<BillingSummary>({
    queryKey: ['billing-summary', month],
    queryFn: () => api.get<BillingSummary>(`/api/v1/billing/usage?month=${month}`),
  })
}

export function useDailyUsage(month: string) {
  return useQuery<DailyUsage[]>({
    queryKey: ['billing-daily', month],
    queryFn: () => api.get<DailyUsage[]>(`/api/v1/billing/usage/daily?month=${month}`),
  })
}

export function useInvoices() {
  return useQuery<Invoice[]>({
    queryKey: ['invoices'],
    queryFn: () => api.get<Invoice[]>('/api/v1/billing/invoices'),
  })
}
