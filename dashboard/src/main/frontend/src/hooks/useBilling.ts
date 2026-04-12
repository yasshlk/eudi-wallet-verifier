import { useQuery } from '@tanstack/react-query'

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

// ── Mock helpers ───────────────────────────────────────────────────────────

function delay(ms: number) {
  return new Promise<void>((resolve) => setTimeout(resolve, ms))
}

function generateDailyUsage(month: string): DailyUsage[] {
  const [year, mon] = month.split('-').map(Number)
  const daysInMonth = new Date(year, mon, 0).getDate()
  const today = new Date()
  const isCurrentMonth =
    today.getFullYear() === year && today.getMonth() + 1 === mon

  const days = isCurrentMonth ? today.getDate() : daysInMonth

  // Seed-based pseudo-random so same month always returns same data
  const seed = year * 100 + mon
  const pseudo = (i: number) => ((seed * 17 + i * 31) % 97) / 97

  return Array.from({ length: days }, (_, i) => {
    const dayNum = i + 1
    // Simulate business-day pattern + gradual growth through the month
    const weekday = new Date(year, mon - 1, dayNum).getDay()
    const isWeekend = weekday === 0 || weekday === 6
    const base = isWeekend ? 12 : 32
    const count = Math.round(base + pseudo(i) * 28 + (i / daysInMonth) * 15)

    return {
      date: `${year}-${String(mon).padStart(2, '0')}-${String(dayNum).padStart(2, '0')}`,
      count,
    }
  })
}

// ── Hooks ──────────────────────────────────────────────────────────────────

export function useBillingSummary(month: string) {
  return useQuery<BillingSummary>({
    queryKey: ['billing-summary', month],
    queryFn: async () => {
      await delay(300)

      const daily = generateDailyUsage(month)
      const verifications = daily.reduce((sum, d) => sum + d.count, 0)
      const quota = 1000
      const baseCost = 149
      const overageUnits = Math.max(0, verifications - quota)
      const overage = parseFloat((overageUnits * 0.2).toFixed(2))

      const [year, mon] = month.split('-').map(Number)
      const nextMonth = mon === 12 ? 1 : mon + 1
      const nextYear = mon === 12 ? year + 1 : year
      const nextBillingDate = `${nextYear}-${String(nextMonth).padStart(2, '0')}-01`

      return {
        plan: 'Starter',
        verifications,
        quota,
        cost: baseCost,
        overage,
        nextBillingDate,
      }
    },
  })
}

export function useDailyUsage(month: string) {
  return useQuery<DailyUsage[]>({
    queryKey: ['billing-daily', month],
    queryFn: async () => {
      await delay(280)
      return generateDailyUsage(month)
    },
  })
}

export function useInvoices() {
  return useQuery<Invoice[]>({
    queryKey: ['invoices'],
    queryFn: async () => {
      await delay(320)

      return [
        {
          id: 'inv_2026_04',
          period: 'April 2026',
          amount: 149.0,
          status: 'pending',
          pdfUrl: null,
        },
        {
          id: 'inv_2026_03',
          period: 'March 2026',
          amount: 149.0,
          status: 'paid',
          pdfUrl: '/invoices/inv_2026_03.pdf',
        },
        {
          id: 'inv_2026_02',
          period: 'February 2026',
          amount: 168.6,
          status: 'paid',
          pdfUrl: '/invoices/inv_2026_02.pdf',
        },
        {
          id: 'inv_2026_01',
          period: 'January 2026',
          amount: 149.0,
          status: 'paid',
          pdfUrl: '/invoices/inv_2026_01.pdf',
        },
        {
          id: 'inv_2025_12',
          period: 'December 2025',
          amount: 149.0,
          status: 'paid',
          pdfUrl: '/invoices/inv_2025_12.pdf',
        },
      ]
    },
  })
}
