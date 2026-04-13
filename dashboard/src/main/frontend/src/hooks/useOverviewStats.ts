import { useQuery } from '@tanstack/react-query'
import type { DailyUsage } from './useBilling'

// ── Types ──────────────────────────────────────────────────────────────────

export interface ClaimType {
  name: string
  count: number
}

export interface OverviewStats {
  total_verifications: number
  yesterday_count: number
  success_rate: number       // 0.0–1.0
  avg_latency_ms: number
  p95_latency_ms: number
  quota_used: number
  quota_limit: number
  top_claim_types: ClaimType[]
  daily_usage: DailyUsage[]
}

// ── Mock helpers ───────────────────────────────────────────────────────────

function delay(ms: number) {
  return new Promise<void>((resolve) => setTimeout(resolve, ms))
}

function generateLast30Days(): DailyUsage[] {
  const today = new Date()
  const days: DailyUsage[] = []

  for (let i = 29; i >= 0; i--) {
    const d = new Date(today)
    d.setDate(today.getDate() - i)

    const year = d.getFullYear()
    const mon = d.getMonth() + 1
    const dayNum = d.getDate()
    const weekday = d.getDay()
    const isWeekend = weekday === 0 || weekday === 6

    // Seed-based pseudo-random for deterministic data
    const seed = year * 10000 + mon * 100 + dayNum
    const pseudo = ((seed * 17 + i * 31) % 97) / 97

    const base = isWeekend ? 18 : 48
    const count = Math.round(base + pseudo * 35 + ((29 - i) / 29) * 20)

    const dateStr = `${year}-${String(mon).padStart(2, '0')}-${String(dayNum).padStart(2, '0')}`
    days.push({ date: dateStr, count })
  }

  return days
}

// ── Hook ───────────────────────────────────────────────────────────────────

export function useOverviewStats() {
  return useQuery<OverviewStats>({
    queryKey: ['overview-stats', 'month'],
    queryFn: async () => {
      await delay(320)

      const daily = generateLast30Days()

      return {
        total_verifications: 1247,
        yesterday_count: 89,
        success_rate: 0.994,
        avg_latency_ms: 312,
        p95_latency_ms: 748,
        quota_used: 1247,
        quota_limit: 2000,
        top_claim_types: [
          { name: 'given_name', count: 890 },
          { name: 'family_name', count: 890 },
          { name: 'birth_date', count: 650 },
          { name: 'nationality', count: 580 },
          { name: 'age_over_18', count: 420 },
        ],
        daily_usage: daily,
      }
    },
    refetchInterval: 30_000,
  })
}
