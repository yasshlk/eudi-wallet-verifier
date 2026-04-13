import { useState } from 'react'
import {
  useSandboxSessions,
  useCreateSandboxSession,
  useSimulate,
  type SandboxSession,
  type SimulateScenario,
  type SimulateResult,
} from '../hooks/useSandbox'
import Button from '../components/ui/Button'
import Badge from '../components/ui/Badge'

// ── Icons ──────────────────────────────────────────────────────────────────

function PlusIcon() {
  return (
    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
      <line x1="12" y1="5" x2="12" y2="19" />
      <line x1="5" y1="12" x2="19" y2="12" />
    </svg>
  )
}

function FlaskIcon() {
  return (
    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.75" strokeLinecap="round" strokeLinejoin="round">
      <path d="M9 3h6l3 9H6L9 3z" />
      <path d="M6 12l-3 6a1 1 0 0 0 .9 1.5h16.2a1 1 0 0 0 .9-1.5L18 12" />
      <line x1="9" y1="3" x2="9" y2="9" />
      <line x1="15" y1="3" x2="15" y2="9" />
    </svg>
  )
}

function CheckIcon() {
  return (
    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
      <polyline points="20 6 9 17 4 12" />
    </svg>
  )
}

function XIcon() {
  return (
    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
      <line x1="18" y1="6" x2="6" y2="18" />
      <line x1="6" y1="6" x2="18" y2="18" />
    </svg>
  )
}

function ChevronDownIcon() {
  return (
    <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
      <polyline points="6 9 12 15 18 9" />
    </svg>
  )
}

// ── Helpers ────────────────────────────────────────────────────────────────

function formatRelative(iso: string): string {
  const diff = Math.round((Date.now() - new Date(iso).getTime()) / 1000)
  if (diff < 60) return `${diff}s ago`
  if (diff < 3600) return `${Math.round(diff / 60)}m ago`
  return `${Math.round(diff / 3600)}h ago`
}

const SCENARIOS: { value: SimulateScenario; label: string; icon: string; description: string }[] = [
  { value: 'success',  label: 'Success',  icon: '✓', description: 'Valid synthetic credential' },
  { value: 'timeout',  label: 'Timeout',  icon: '⏱', description: 'Wallet response timeout' },
  { value: 'expired',  label: 'Expired',  icon: '🔒', description: 'Force-expire the session' },
  { value: 'tampered', label: 'Tampered', icon: '⚠', description: 'Mismatched nonce / forged VP' },
]

// ── Simulate Dropdown ──────────────────────────────────────────────────────

interface SimulateDropdownProps {
  session: SandboxSession
  onSimulate: (sessionId: string, scenario: SimulateScenario) => void
  isPending: boolean
}

function SimulateDropdown({ session, onSimulate, isPending }: SimulateDropdownProps) {
  const [open, setOpen] = useState(false)

  if (session.result) {
    const ok = session.result.success
    return (
      <span
        className={`inline-flex items-center gap-1.5 text-xs font-medium px-2 py-1 rounded ${
          ok
            ? 'text-emerald-400 bg-emerald-900/30'
            : 'text-red-400 bg-red-900/30'
        }`}
      >
        {ok ? <CheckIcon /> : <XIcon />}
        {ok ? 'Verified' : session.result.error ?? 'Failed'}
      </span>
    )
  }

  return (
    <div className="relative">
      <Button
        variant="secondary"
        size="sm"
        icon={<ChevronDownIcon />}
        loading={isPending}
        onClick={() => setOpen((v) => !v)}
        aria-haspopup="listbox"
        aria-expanded={open}
      >
        Simulate
      </Button>
      {open && (
        <>
          {/* Backdrop */}
          <div
            className="fixed inset-0 z-10"
            aria-hidden="true"
            onClick={() => setOpen(false)}
          />
          <ul
            role="listbox"
            className="absolute right-0 mt-1.5 w-52 z-20 bg-bg-surface border border-border-subtle rounded-lg shadow-lg overflow-hidden py-1"
          >
            {SCENARIOS.map((s) => (
              <li key={s.value}>
                <button
                  role="option"
                  className="w-full text-left px-3 py-2 text-sm hover:bg-bg-hover transition-colors flex items-start gap-2.5 group"
                  onClick={() => {
                    setOpen(false)
                    onSimulate(session.id, s.value)
                  }}
                >
                  <span className="mt-px text-text-muted group-hover:text-text-primary font-mono text-xs w-4">
                    {s.icon}
                  </span>
                  <span>
                    <span className="block text-text-primary font-medium">{s.label}</span>
                    <span className="block text-text-muted text-xs mt-0.5">{s.description}</span>
                  </span>
                </button>
              </li>
            ))}
          </ul>
        </>
      )}
    </div>
  )
}

// ── Session Row ────────────────────────────────────────────────────────────

interface SessionRowProps {
  session: SandboxSession
  onSimulate: (sessionId: string, scenario: SimulateScenario) => void
  simulatingId: string | null
}

function SessionRow({ session, onSimulate, simulatingId }: SessionRowProps) {
  const isPending = simulatingId === session.id

  return (
    <tr className="border-b border-border-subtle/50 last:border-0 hover:bg-bg-hover/30 transition-colors">
      {/* Session ID */}
      <td className="px-4 py-3">
        <code className="font-mono text-xs text-accent bg-accent-dim/50 px-2 py-1 rounded">
          {session.id}
        </code>
      </td>

      {/* API Key */}
      <td className="px-4 py-3 hidden sm:table-cell">
        <code className="font-mono text-xs text-amber-400 bg-amber-900/20 border border-amber-800/30 px-2 py-1 rounded">
          {session.apiKey}
        </code>
      </td>

      {/* Created */}
      <td className="px-4 py-3 hidden md:table-cell">
        <span className="text-xs text-text-muted">{formatRelative(session.createdAt)}</span>
      </td>

      {/* Status */}
      <td className="px-4 py-3">
        <SessionStatusBadge session={session} />
      </td>

      {/* Simulate */}
      <td className="px-4 py-3 text-right">
        <SimulateDropdown
          session={session}
          onSimulate={onSimulate}
          isPending={isPending}
        />
      </td>
    </tr>
  )
}

function SessionStatusBadge({ session }: { session: SandboxSession }) {
  if (session.result) {
    if (session.result.success) {
      return <Badge variant="success" dot>Completed</Badge>
    }
    const errMap: Record<string, React.ReactNode> = {
      SESSION_EXPIRED:    <Badge variant="neutral" dot>Expired</Badge>,
      TAMPERED:           <Badge variant="danger" dot>Tampered</Badge>,
      TIMEOUT_SIMULATED:  <Badge variant="warning" dot>Timeout</Badge>,
    }
    return errMap[session.result.error ?? ''] ?? <Badge variant="danger" dot>Failed</Badge>
  }
  return <Badge variant="info" dot>Pending</Badge>
}

// ── Inline Result Panel ────────────────────────────────────────────────────

interface ResultDetailProps {
  result: SimulateResult
}

function ResultDetail({ result }: ResultDetailProps) {
  if (!result.success) return null
  const claims = result.details
  if (!claims) return null

  return (
    <div className="mt-4 p-4 rounded-lg bg-emerald-900/10 border border-emerald-800/30">
      <p className="text-xs font-semibold text-emerald-400 uppercase tracking-widest mb-3">
        Disclosed Claims
      </p>
      <dl className="grid grid-cols-2 gap-x-6 gap-y-2">
        {Object.entries(claims)
          .filter(([k]) => !k.startsWith('_'))
          .map(([k, v]) => (
            <div key={k}>
              <dt className="text-xs text-text-muted capitalize">{k.replace(/_/g, ' ')}</dt>
              <dd className="text-sm text-text-primary font-medium mt-0.5">{String(v)}</dd>
            </div>
          ))}
      </dl>
    </div>
  )
}

// ── Main Screen ────────────────────────────────────────────────────────────

export default function SandboxScreen() {
  const { data: sessions, isLoading } = useSandboxSessions()
  const { mutate: createSession, isPending: isCreating } = useCreateSandboxSession()
  const { mutate: simulate, isPending: isSimulating, variables: simulatingVars } = useSimulate()

  const simulatingId = isSimulating ? (simulatingVars?.sessionId ?? null) : null

  const handleSimulate = (sessionId: string, scenario: SimulateScenario) => {
    simulate({ sessionId, scenario })
  }

  const lastResult = sessions?.find((s) => s.result?.success)?.result

  return (
    <section aria-labelledby="sandbox-heading">
      {/* ── Page header ──────────────────────────────────────────────────── */}
      <div className="flex items-start justify-between mb-6 gap-4">
        <div>
          <div className="flex items-center gap-2.5 mb-1">
            <h2 id="sandbox-heading" className="text-xl font-semibold text-text-primary tracking-tight">
              Sandbox
            </h2>
            <Badge variant="warning">sk_test_ keys only</Badge>
          </div>
          <p className="text-sm text-text-muted">
            Simulate wallet responses without real credentials or quota consumption.
          </p>
        </div>
        <Button
          variant="primary"
          icon={<PlusIcon />}
          loading={isCreating}
          onClick={() => createSession()}
        >
          Create Test Session
        </Button>
      </div>

      {/* ── Info box ──────────────────────────────────────────────────────── */}
      <div className="flex items-start gap-3 px-4 py-3.5 mb-6 rounded-lg bg-amber-900/15 border border-amber-800/35">
        <FlaskIcon />
        <div className="text-sm text-amber-300/90 leading-relaxed space-y-0.5">
          <p>
            <span className="font-semibold text-amber-300">Sandbox verifications never count against your quota.</span>{' '}
            Use <code className="font-mono text-xs bg-amber-900/40 px-1.5 py-0.5 rounded">sk_test_</code> API keys
            with these sessions. All credential data is synthetic — no real PII is processed.
          </p>
        </div>
      </div>

      {/* ── Result detail panel (last success) ───────────────────────────── */}
      {lastResult && <ResultDetail result={lastResult} />}

      {/* ── Sessions table ────────────────────────────────────────────────── */}
      <div className="mt-6 bg-bg-surface rounded-xl border border-border-subtle overflow-hidden">
        <div className="px-4 py-3 border-b border-border-subtle flex items-center justify-between">
          <p className="text-xs font-semibold text-text-muted uppercase tracking-widest">
            Test Sessions
          </p>
          {!isLoading && sessions && (
            <span className="text-xs text-text-muted">
              {sessions.length} session{sessions.length !== 1 ? 's' : ''}
            </span>
          )}
        </div>

        {isLoading ? (
          <div className="flex items-center justify-center py-12">
            <svg className="animate-spin text-text-muted" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
              <path d="M21 12a9 9 0 1 1-6.219-8.56" />
            </svg>
          </div>
        ) : sessions && sessions.length > 0 ? (
          <div className="overflow-x-auto">
            <table className="w-full text-sm" role="table" aria-label="Sandbox sessions">
              <thead>
                <tr className="border-b border-border-subtle bg-bg-hover/40">
                  <th className="px-4 py-2.5 text-left text-xs font-semibold text-text-muted uppercase tracking-wider">
                    Session ID
                  </th>
                  <th className="px-4 py-2.5 text-left text-xs font-semibold text-text-muted uppercase tracking-wider hidden sm:table-cell">
                    API Key
                  </th>
                  <th className="px-4 py-2.5 text-left text-xs font-semibold text-text-muted uppercase tracking-wider hidden md:table-cell">
                    Created
                  </th>
                  <th className="px-4 py-2.5 text-left text-xs font-semibold text-text-muted uppercase tracking-wider">
                    Status
                  </th>
                  <th className="px-4 py-2.5 text-right text-xs font-semibold text-text-muted uppercase tracking-wider">
                    Simulate
                  </th>
                </tr>
              </thead>
              <tbody>
                {sessions.map((session) => (
                  <SessionRow
                    key={session.id}
                    session={session}
                    onSimulate={handleSimulate}
                    simulatingId={simulatingId}
                  />
                ))}
              </tbody>
            </table>
          </div>
        ) : (
          /* ── Empty state ── */
          <div className="flex flex-col items-center gap-4 py-14 px-6 text-center">
            <div className="w-12 h-12 rounded-xl bg-amber-900/20 border border-amber-800/30 flex items-center justify-center">
              <FlaskIcon />
            </div>
            <div className="space-y-1">
              <p className="text-sm font-medium text-text-primary">No sandbox sessions yet</p>
              <p className="text-xs text-text-muted max-w-xs">
                Create one above to start testing your integration. Sandbox sessions use synthetic
                credentials and never affect your quota.
              </p>
            </div>
            <Button
              variant="secondary"
              size="sm"
              icon={<PlusIcon />}
              loading={isCreating}
              onClick={() => createSession()}
            >
              Create Test Session
            </Button>
          </div>
        )}
      </div>

      {/* ── Footer note ───────────────────────────────────────────────────── */}
      <p className="mt-4 text-xs text-text-muted">
        Sandbox sessions are isolated from production traffic. Configure your integration with{' '}
        <code className="font-mono text-text-primary/80 bg-bg-hover px-1 py-0.5 rounded text-xs">sk_test_</code>{' '}
        keys to run end-to-end tests safely.
      </p>
    </section>
  )
}
