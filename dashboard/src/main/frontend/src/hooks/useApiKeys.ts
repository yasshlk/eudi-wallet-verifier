import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'

export interface ApiKey {
  id: string
  key_prefix: string
  label: string
  created_at: string
}

export interface CreateApiKeyResponse {
  id: string
  key_prefix: string
  label: string
  created_at: string
  full_key: string // shown only once
}

// ── Mock data ──────────────────────────────────────────────────────────────
const MOCK_KEYS: ApiKey[] = [
  {
    id: 'key_01j9x2m3n4p5q6r7s8t9u0v',
    key_prefix: 'sk_live_Zx9k...',
    label: 'Production Integration',
    created_at: '2026-01-15T10:22:00Z',
  },
  {
    id: 'key_02j9x2m3n4p5q6r7s8t9u0v',
    key_prefix: 'sk_test_Am3p...',
    label: 'CI/CD Pipeline',
    created_at: '2026-02-08T14:05:00Z',
  },
  {
    id: 'key_03j9x2m3n4p5q6r7s8t9u0v',
    key_prefix: 'sk_live_Bn7q...',
    label: 'Mobile App Backend',
    created_at: '2026-03-22T09:44:00Z',
  },
]

let mockKeys = [...MOCK_KEYS]

// ── Query / Mutations ──────────────────────────────────────────────────────
export function useApiKeys() {
  return useQuery<ApiKey[]>({
    queryKey: ['api-keys'],
    queryFn: async () => {
      await delay(400)
      return [...mockKeys]
    },
  })
}

export function useCreateApiKey() {
  const queryClient = useQueryClient()

  return useMutation<CreateApiKeyResponse, Error, { label: string }>({
    mutationFn: async ({ label }) => {
      await delay(600)
      const id = `key_${Date.now()}`
      const suffix = Math.random().toString(36).slice(2, 6).toUpperCase()
      const fullKey = `sk_live_${Math.random().toString(36).slice(2, 18)}${Math.random().toString(36).slice(2, 10)}`
      const newKey: ApiKey = {
        id,
        key_prefix: `sk_live_${suffix}...`,
        label,
        created_at: new Date().toISOString(),
      }
      mockKeys = [newKey, ...mockKeys]
      return { ...newKey, full_key: fullKey }
    },
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['api-keys'] })
    },
  })
}

export function useRevokeApiKey() {
  const queryClient = useQueryClient()

  return useMutation<void, Error, { id: string }>({
    mutationFn: async ({ id }) => {
      await delay(500)
      mockKeys = mockKeys.filter((k) => k.id !== id)
    },
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['api-keys'] })
    },
  })
}

function delay(ms: number) {
  return new Promise((resolve) => setTimeout(resolve, ms))
}
