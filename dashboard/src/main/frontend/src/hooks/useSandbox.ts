import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'

// ── Types ──────────────────────────────────────────────────────────────────

export type SimulateScenario = 'success' | 'expired' | 'tampered' | 'timeout'

export type SessionStatus = 'PENDING' | 'COMPLETED' | 'EXPIRED' | 'FAILED'

export interface SandboxSession {
  id: string
  apiKey: string
  createdAt: string
  status: SessionStatus
  scenario?: SimulateScenario
  result?: SimulateResult
}

export interface SimulateResult {
  scenario: SimulateScenario
  success: boolean
  error?: string
  details?: Record<string, unknown>
}

// ── Mock data ──────────────────────────────────────────────────────────────

let mockSessions: SandboxSession[] = [
  {
    id: 'sess_sandbox_01abc',
    apiKey: 'sk_test_Zx9k...',
    createdAt: new Date(Date.now() - 5 * 60_000).toISOString(),
    status: 'PENDING',
  },
  {
    id: 'sess_sandbox_02def',
    apiKey: 'sk_test_Am3p...',
    createdAt: new Date(Date.now() - 12 * 60_000).toISOString(),
    status: 'PENDING',
  },
  {
    id: 'sess_sandbox_03ghi',
    apiKey: 'sk_test_Bn7q...',
    createdAt: new Date(Date.now() - 2 * 60_000).toISOString(),
    status: 'PENDING',
  },
]

let sessionCounter = 4

// ── Queries / Mutations ────────────────────────────────────────────────────

export function useSandboxSessions() {
  return useQuery<SandboxSession[]>({
    queryKey: ['sandbox-sessions'],
    queryFn: async () => {
      await delay(300)
      return [...mockSessions]
    },
  })
}

export function useCreateSandboxSession() {
  const queryClient = useQueryClient()

  return useMutation<SandboxSession, Error, void>({
    mutationFn: async () => {
      await delay(500)
      const suffix = Math.random().toString(36).slice(2, 6).toUpperCase()
      const newSession: SandboxSession = {
        id: `sess_sandbox_0${sessionCounter++}${suffix.toLowerCase()}`,
        apiKey: `sk_test_${suffix}...`,
        createdAt: new Date().toISOString(),
        status: 'PENDING',
      }
      mockSessions = [newSession, ...mockSessions]
      return newSession
    },
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['sandbox-sessions'] })
    },
  })
}

export function useSimulate() {
  const queryClient = useQueryClient()

  return useMutation<
    SimulateResult,
    Error,
    { sessionId: string; scenario: SimulateScenario }
  >({
    mutationFn: async ({ sessionId: _sessionId, scenario }) => {
      await delay(scenario === 'timeout' ? 1_200 : 600)

      // Mock response per scenario
      switch (scenario) {
        case 'success':
          return {
            scenario,
            success: true,
            details: {
              given_name: 'Jean',
              family_name: 'Dupont',
              birth_date: '1990-01-15',
              nationality: 'FR',
              age_over_18: true,
            },
          }
        case 'expired':
          return { scenario, success: false, error: 'SESSION_EXPIRED' }
        case 'tampered':
          return { scenario, success: false, error: 'TAMPERED' }
        case 'timeout':
          return { scenario, success: false, error: 'TIMEOUT_SIMULATED' }
      }
    },
    onSuccess: (result, { sessionId }) => {
      // Update the mock session record inline
      mockSessions = mockSessions.map((s) =>
        s.id === sessionId
          ? {
              ...s,
              scenario: result.scenario,
              result,
              status: result.success ? 'COMPLETED' : 'FAILED',
            }
          : s,
      )
      void queryClient.invalidateQueries({ queryKey: ['sandbox-sessions'] })
    },
  })
}

// ── Helpers ────────────────────────────────────────────────────────────────

function delay(ms: number) {
  return new Promise<void>((resolve) => setTimeout(resolve, ms))
}
