import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { api } from '../lib/api'

export interface WebhookConfig {
  id: string
  url: string
  status: 'active' | 'failing' | 'disabled'
  last_delivery_at: string | null
}

export interface WebhookDelivery {
  id: string
  timestamp: string
  status: 'DELIVERED' | 'FAILED' | 'SSRF_BLOCKED'
  http_code: number | null
  event_type: string
}

// Backend returns an array of webhooks; the screen only ever shows the first one.
// useWebhookConfig() returns the first webhook or undefined.
export function useWebhookConfig() {
  return useQuery<WebhookConfig | undefined>({
    queryKey: ['webhook-config'],
    queryFn: async () => {
      const list = await api.get<WebhookConfig[]>('/api/v1/dashboard/webhooks')
      return list[0]
    },
  })
}

// Updates the URL of the existing webhook (first one).
// If none exists, creates one with default events.
export function useUpdateWebhook() {
  const queryClient = useQueryClient()

  return useMutation<WebhookConfig, Error, { url: string }>({
    mutationFn: async ({ url }) => {
      const list = await api.get<WebhookConfig[]>('/api/v1/dashboard/webhooks')
      const existing = list[0]
      if (existing) {
        // Delete old and recreate with new URL (no PATCH on webhooks endpoint)
        await api.delete(`/api/v1/dashboard/webhooks/${existing.id}`)
      }
      return api.post<WebhookConfig>('/api/v1/dashboard/webhooks', {
        url,
        events: [
          'verification.completed',
          'verification.failed',
          'quota.exceeded',
          'session.expired',
        ],
      })
    },
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['webhook-config'] })
      void queryClient.invalidateQueries({ queryKey: ['webhook-deliveries'] })
    },
  })
}

// Delivery history is not yet a dedicated backend endpoint;
// return empty array until the backend exposes it.
export function useWebhookDeliveries() {
  return useQuery<WebhookDelivery[]>({
    queryKey: ['webhook-deliveries'],
    queryFn: (): Promise<WebhookDelivery[]> => Promise.resolve([]),
  })
}
