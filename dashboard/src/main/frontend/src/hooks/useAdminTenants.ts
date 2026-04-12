import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'

// ── Types ──────────────────────────────────────────────────────────────────

export type Plan = 'starter' | 'growth' | 'scale'

export interface AdminTenant {
  id: string
  name: string
  plan: Plan
  verificationCount: number
  suspended: boolean
  createdAt: string
}

export interface AdminTenantDetail extends AdminTenant {
  apiKeys: { id: string; prefix: string; createdAt: string }[]
  recentVerifications: { id: string; status: string; timestamp: string; subject: string }[]
  invoices: { id: string; period: string; amount: number; status: 'paid' | 'pending' | 'overdue'; pdfUrl: string }[]
  auditLog: { id: string; timestamp: string; action: string; ip: string }[]
  quotaUsed: number
  quotaLimit: number
  dailyVerifications: { date: string; count: number }[]
}

export interface PlatformUsageSummary {
  totalTenants: number
  activeToday: number
  totalVerificationsThisMonth: number
  revenueThisMonth: number
  topTenants: { id: string; name: string; count: number; plan: Plan }[]
}

export interface TenantsListResult {
  tenants: AdminTenant[]
  total: number
  page: number
}

// ── Mock data ──────────────────────────────────────────────────────────────

let mockTenants: AdminTenant[] = [
  {
    id: 'tenant_bnp',
    name: 'BNP Paribas',
    plan: 'scale',
    verificationCount: 82_340,
    suspended: false,
    createdAt: '2025-11-03T09:00:00Z',
  },
  {
    id: 'tenant_socgen',
    name: 'Société Générale',
    plan: 'scale',
    verificationCount: 61_200,
    suspended: false,
    createdAt: '2025-11-15T11:30:00Z',
  },
  {
    id: 'tenant_ca',
    name: 'Crédit Agricole',
    plan: 'growth',
    verificationCount: 8_900,
    suspended: false,
    createdAt: '2025-12-01T08:45:00Z',
  },
  {
    id: 'tenant_lcl',
    name: 'LCL Banque',
    plan: 'growth',
    verificationCount: 4_210,
    suspended: true,
    createdAt: '2026-01-10T14:20:00Z',
  },
  {
    id: 'tenant_natixis',
    name: 'Natixis Payments',
    plan: 'starter',
    verificationCount: 740,
    suspended: false,
    createdAt: '2026-02-20T10:00:00Z',
  },
]

function buildDetail(tenant: AdminTenant): AdminTenantDetail {
  const dailyVerifications = Array.from({ length: 30 }, (_, i) => {
    const d = new Date('2026-03-13')
    d.setDate(d.getDate() + i)
    return {
      date: d.toISOString().slice(0, 10),
      count: Math.floor(Math.random() * 3000 + 200),
    }
  })

  const quotaLimit = tenant.plan === 'scale' ? 100_000 : tenant.plan === 'growth' ? 10_000 : 1_000

  return {
    ...tenant,
    quotaUsed: tenant.verificationCount,
    quotaLimit,
    dailyVerifications,
    apiKeys: [
      { id: 'ak_1', prefix: 'sk_live_Zx9k...', createdAt: '2025-12-01T10:00:00Z' },
      { id: 'ak_2', prefix: 'sk_live_Am3p...', createdAt: '2026-01-15T14:30:00Z' },
    ],
    recentVerifications: [
      { id: 'vrf_001', status: 'success', timestamp: '2026-04-12T11:42:00Z', subject: 'EUDI PID FR' },
      { id: 'vrf_002', status: 'failure', timestamp: '2026-04-12T11:38:00Z', subject: 'mDL ISO 18013' },
      { id: 'vrf_003', status: 'success', timestamp: '2026-04-12T11:30:00Z', subject: 'SD-JWT VC' },
    ],
    invoices: [
      { id: 'inv_mar', period: 'March 2026', amount: 1499, status: 'paid', pdfUrl: '#' },
      { id: 'inv_feb', period: 'February 2026', amount: 1499, status: 'paid', pdfUrl: '#' },
      { id: 'inv_jan', period: 'January 2026', amount: 1499, status: 'paid', pdfUrl: '#' },
    ],
    auditLog: [
      { id: 'aud_01', timestamp: '2026-04-12T09:12:00Z', action: 'API key created', ip: '185.93.12.44' },
      { id: 'aud_02', timestamp: '2026-04-11T16:40:00Z', action: 'Webhook endpoint updated', ip: '185.93.12.44' },
      { id: 'aud_03', timestamp: '2026-04-10T08:22:00Z', action: 'API key revoked', ip: '195.110.88.12' },
      { id: 'aud_04', timestamp: '2026-04-09T14:05:00Z', action: 'Plan upgraded to Scale', ip: '185.93.12.44' },
      { id: 'aud_05', timestamp: '2026-04-08T11:33:00Z', action: 'Admin login', ip: '10.0.0.1' },
      { id: 'aud_06', timestamp: '2026-04-07T09:55:00Z', action: 'Webhook test triggered', ip: '185.93.12.44' },
      { id: 'aud_07', timestamp: '2026-04-06T17:20:00Z', action: 'API key created', ip: '195.110.88.12' },
      { id: 'aud_08', timestamp: '2026-04-05T10:10:00Z', action: 'Quota alert acknowledged', ip: '185.93.12.44' },
      { id: 'aud_09', timestamp: '2026-04-04T08:44:00Z', action: 'Billing contact updated', ip: '185.93.12.44' },
      { id: 'aud_10', timestamp: '2026-04-03T15:30:00Z', action: 'Account created', ip: '127.0.0.1' },
    ],
  }
}

function delay(ms: number): Promise<void> {
  return new Promise((resolve) => setTimeout(resolve, ms))
}

// ── Hooks ──────────────────────────────────────────────────────────────────

interface TenantsFilters {
  page?: number
  search?: string
  plan?: Plan | 'all'
}

export function useAdminTenants({ page = 1, search = '', plan = 'all' }: TenantsFilters = {}) {
  return useQuery<TenantsListResult>({
    queryKey: ['admin-tenants', page, search, plan],
    queryFn: async () => {
      await delay(300)
      let filtered = [...mockTenants]

      if (search.trim()) {
        const q = search.toLowerCase()
        filtered = filtered.filter((t) => t.name.toLowerCase().includes(q))
      }

      if (plan !== 'all') {
        filtered = filtered.filter((t) => t.plan === plan)
      }

      const pageSize = 10
      const total = filtered.length
      const start = (page - 1) * pageSize
      const tenants = filtered.slice(start, start + pageSize)

      return { tenants, total, page }
    },
  })
}

export function useAdminTenantDetail(id: string) {
  return useQuery<AdminTenantDetail>({
    queryKey: ['admin-tenant-detail', id],
    queryFn: async () => {
      await delay(400)
      const tenant = mockTenants.find((t) => t.id === id)
      if (!tenant) throw new Error(`Tenant ${id} not found`)
      return buildDetail(tenant)
    },
    enabled: Boolean(id),
  })
}

export function usePlatformUsageSummary() {
  return useQuery<PlatformUsageSummary>({
    queryKey: ['admin-platform-summary'],
    queryFn: async () => {
      await delay(400)
      const topTenants = [...mockTenants]
        .sort((a, b) => b.verificationCount - a.verificationCount)
        .slice(0, 10)
        .map((t) => ({ id: t.id, name: t.name, count: t.verificationCount, plan: t.plan }))

      return {
        totalTenants: mockTenants.length,
        activeToday: mockTenants.filter((t) => !t.suspended).length,
        totalVerificationsThisMonth: mockTenants.reduce((sum, t) => sum + t.verificationCount, 0),
        revenueThisMonth: 2 * 1499 + 2 * 499 + 149,
        topTenants,
      }
    },
  })
}

export function useSuspendTenant() {
  const queryClient = useQueryClient()

  return useMutation<void, Error, { id: string }>({
    mutationFn: async ({ id }) => {
      await delay(500)
      mockTenants = mockTenants.map((t) => (t.id === id ? { ...t, suspended: true } : t))
    },
    onSuccess: (_data, { id }) => {
      void queryClient.invalidateQueries({ queryKey: ['admin-tenants'] })
      void queryClient.invalidateQueries({ queryKey: ['admin-tenant-detail', id] })
      void queryClient.invalidateQueries({ queryKey: ['admin-platform-summary'] })
    },
  })
}

export function useUnsuspendTenant() {
  const queryClient = useQueryClient()

  return useMutation<void, Error, { id: string }>({
    mutationFn: async ({ id }) => {
      await delay(500)
      mockTenants = mockTenants.map((t) => (t.id === id ? { ...t, suspended: false } : t))
    },
    onSuccess: (_data, { id }) => {
      void queryClient.invalidateQueries({ queryKey: ['admin-tenants'] })
      void queryClient.invalidateQueries({ queryKey: ['admin-tenant-detail', id] })
      void queryClient.invalidateQueries({ queryKey: ['admin-platform-summary'] })
    },
  })
}
