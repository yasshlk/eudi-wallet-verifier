import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'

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

// ── Mock state ─────────────────────────────────────────────────────────────
let mockWebhook: WebhookConfig = {
  id: 'wh_01j9x2m3',
  url: 'https://hook.example.com/e8f3a1b2c9d4',
  status: 'active',
  last_delivery_at: new Date(Date.now() - 3_600_000).toISOString(),
}

const MOCK_DELIVERIES: WebhookDelivery[] = Array.from({ length: 20 }, (_, i) => {
  const statuses: WebhookDelivery['status'][] = ['DELIVERED', 'DELIVERED', 'DELIVERED', 'FAILED', 'SSRF_BLOCKED']
  const status = statuses[Math.floor(Math.random() * statuses.length)]
  const hoursAgo = i * 2.5 + Math.random()
  const timestamp = new Date(Date.now() - hoursAgo * 3_600_000).toISOString()
  const eventTypes = ['verification.completed', 'verification.failed', 'verification.session_expired']

  return {
    id: `del_${i.toString().padStart(4, '0')}`,
    timestamp,
    status,
    http_code: status === 'DELIVERED' ? 200 : status === 'FAILED' ? 500 : null,
    event_type: eventTypes[i % eventTypes.length],
  }
})

// ── Queries / Mutations ────────────────────────────────────────────────────
export function useWebhookConfig() {
  return useQuery<WebhookConfig>({
    queryKey: ['webhook-config'],
    queryFn: async () => {
      await delay(300)
      return { ...mockWebhook }
    },
  })
}

export function useUpdateWebhook() {
  const queryClient = useQueryClient()

  return useMutation<WebhookConfig, Error, { url: string }>({
    mutationFn: async ({ url }) => {
      await delay(600)
      mockWebhook = { ...mockWebhook, url, status: 'active' }
      return { ...mockWebhook }
    },
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['webhook-config'] })
    },
  })
}

export function useWebhookDeliveries() {
  return useQuery<WebhookDelivery[]>({
    queryKey: ['webhook-deliveries'],
    queryFn: async () => {
      await delay(400)
      return [...MOCK_DELIVERIES]
    },
  })
}

function delay(ms: number) {
  return new Promise((resolve) => setTimeout(resolve, ms))
}
