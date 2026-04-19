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

// ── Admin request helper ───────────────────────────────────────────────────
// Admin routes use X-Admin-Key header, not X-API-Key.

function adminRequest<T>(path: string, options?: RequestInit): Promise<T> {
  const adminKey = localStorage.getItem('eudi_admin_key') ?? ''
  return fetch(path, {
    ...options,
    headers: {
      'Content-Type': 'application/json',
      'X-Admin-Key': adminKey,
      ...options?.headers,
    },
  }).then((r) => {
    if (!r.ok) return r.text().then((t) => Promise.reject(new Error(t)))
    if (r.status === 204) return undefined as T
    return r.json() as Promise<T>
  })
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
    queryFn: () => {
      const qs = new URLSearchParams()
      qs.set('page', String(page - 1)) // backend is 0-based
      qs.set('size', '10')
      if (search.trim()) qs.set('search', search.trim())
      if (plan !== 'all') qs.set('planName', plan)
      return adminRequest<TenantsListResult>(`/admin/tenants?${qs}`)
    },
  })
}

export function useAdminTenantDetail(id: string) {
  return useQuery<AdminTenantDetail>({
    queryKey: ['admin-tenant-detail', id],
    queryFn: () => adminRequest<AdminTenantDetail>(`/admin/tenants/${id}`),
    enabled: Boolean(id),
  })
}

export function usePlatformUsageSummary() {
  return useQuery<PlatformUsageSummary>({
    queryKey: ['admin-platform-summary'],
    queryFn: () => adminRequest<PlatformUsageSummary>('/admin/usage/summary'),
  })
}

export function useSuspendTenant() {
  const queryClient = useQueryClient()

  return useMutation<void, Error, { id: string }>({
    mutationFn: ({ id }) =>
      adminRequest<void>(`/admin/tenants/${id}`, {
        method: 'PATCH',
        body: JSON.stringify({ suspended: true }),
      }),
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
    mutationFn: ({ id }) =>
      adminRequest<void>(`/admin/tenants/${id}`, {
        method: 'PATCH',
        body: JSON.stringify({ suspended: false }),
      }),
    onSuccess: (_data, { id }) => {
      void queryClient.invalidateQueries({ queryKey: ['admin-tenants'] })
      void queryClient.invalidateQueries({ queryKey: ['admin-tenant-detail', id] })
      void queryClient.invalidateQueries({ queryKey: ['admin-platform-summary'] })
    },
  })
}
