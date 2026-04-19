import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { api } from '../lib/api'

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

// ── Query / Mutations ──────────────────────────────────────────────────────

export function useApiKeys() {
  return useQuery<ApiKey[]>({
    queryKey: ['api-keys'],
    queryFn: () => api.get<ApiKey[]>('/api/v1/dashboard/api-keys'),
  })
}

export function useCreateApiKey() {
  const queryClient = useQueryClient()

  return useMutation<CreateApiKeyResponse, Error, { label: string; environment?: string }>({
    mutationFn: ({ label, environment = 'production' }) =>
      api.post<CreateApiKeyResponse>('/api/v1/dashboard/api-keys', { label, environment }),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['api-keys'] })
    },
  })
}

export function useRevokeApiKey() {
  const queryClient = useQueryClient()

  return useMutation<void, Error, { id: string }>({
    mutationFn: ({ id }) => api.delete<void>(`/api/v1/dashboard/api-keys/${id}`),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['api-keys'] })
    },
  })
}
