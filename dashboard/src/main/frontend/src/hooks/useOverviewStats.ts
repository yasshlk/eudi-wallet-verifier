import { useQuery } from '@tanstack/react-query'
import { api } from '../lib/api'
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

// ── Hook ───────────────────────────────────────────────────────────────────

export function useOverviewStats() {
  return useQuery<OverviewStats>({
    queryKey: ['overview-stats', 'month'],
    queryFn: () => api.get<OverviewStats>('/api/v1/dashboard/overview'),
    refetchInterval: 30_000,
  })
}
