import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { api } from '../lib/api'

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

// ── Local session store ────────────────────────────────────────────────────
// Session list and creation are local-only (no dedicated backend list endpoint).
// The simulate call hits the real backend.

let mockSessions: SandboxSession[] = []
let sessionCounter = 1

// ── Queries / Mutations ────────────────────────────────────────────────────

export function useSandboxSessions() {
  return useQuery<SandboxSession[]>({
    queryKey: ['sandbox-sessions'],
    queryFn: (): Promise<SandboxSession[]> => Promise.resolve([...mockSessions]),
  })
}

export function useCreateSandboxSession() {
  const queryClient = useQueryClient()

  return useMutation<SandboxSession, Error, void>({
    mutationFn: (): Promise<SandboxSession> => {
      const suffix = Math.random().toString(36).slice(2, 6).toUpperCase()
      const newSession: SandboxSession = {
        id: `sess_sandbox_${String(sessionCounter++).padStart(2, '0')}${suffix.toLowerCase()}`,
        apiKey: `sk_test_${suffix}...`,
        createdAt: new Date().toISOString(),
        status: 'PENDING',
      }
      mockSessions = [newSession, ...mockSessions]
      return Promise.resolve(newSession)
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
    mutationFn: ({ sessionId, scenario }) =>
      api.post<SimulateResult>(
        `/api/v1/sandbox/simulate/${sessionId}?scenario=${scenario}`,
        {},
      ),
    onSuccess: (result, { sessionId }) => {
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
