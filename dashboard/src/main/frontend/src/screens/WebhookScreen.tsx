import { useState, useEffect } from 'react'
import {
  useWebhookConfig,
  useUpdateWebhook,
  useWebhookDeliveries,
  type WebhookDelivery,
} from '../hooks/useWebhook'
import Button from '../components/ui/Button'
import Badge from '../components/ui/Badge'
import Table from '../components/ui/Table'

// ── Event types ────────────────────────────────────────────────────────────

const EVENT_TYPES = [
  { key: 'verification.completed', label: 'verification.completed' },
  { key: 'verification.failed', label: 'verification.failed' },
  { key: 'quota.exceeded', label: 'quota.exceeded' },
  { key: 'session.expired', label: 'session.expired' },
] as const

type EventTypeKey = typeof EVENT_TYPES[number]['key']

const DEFAULT_ENABLED_EVENTS: Record<EventTypeKey, boolean> = {
  'verification.completed': true,
  'verification.failed': true,
  'quota.exceeded': true,
  'session.expired': true,
}

function formatDate(iso: string): string {
  return new Intl.DateTimeFormat('en-GB', {
    day: 'numeric',
    month: 'short',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
  }).format(new Date(iso))
}

// RFC1918 + loopback check
const RFC1918_PATTERNS = [
  /^10\.\d+\.\d+\.\d+$/,
  /^172\.(1[6-9]|2\d|3[01])\.\d+\.\d+$/,
  /^192\.168\.\d+\.\d+$/,
  /^127\.\d+\.\d+\.\d+$/,
  /^localhost(:\d+)?$/i,
  /^::1(:\d+)?$/,
]

function validateWebhookUrl(url: string): string | null {
  if (!url) return 'URL is required.'

  if (!url.startsWith('https://')) {
    return 'URL must use HTTPS (https://).'
  }

  let hostname: string
  try {
    hostname = new URL(url).hostname
  } catch {
    return 'Invalid URL format.'
  }

  for (const pattern of RFC1918_PATTERNS) {
    if (pattern.test(hostname)) {
      return 'Private/loopback addresses are blocked (SSRF protection).'
    }
  }

  return null
}

function maskUrl(url: string): string {
  try {
    const u = new URL(url)
    const path = u.pathname
    if (path.length <= 1) return url
    const visible = path.slice(0, 2)
    const masked = '*'.repeat(Math.min(path.length - 2, 8))
    return `${u.origin}${visible}${masked}`
  } catch {
    return url
  }
}

// ── Delivery status badge ──────────────────────────────────────────────────
function DeliveryStatusBadge({ status }: { status: WebhookDelivery['status'] }) {
  if (status === 'DELIVERED') return <Badge variant="success">DELIVERED</Badge>
  if (status === 'FAILED') return <Badge variant="danger">FAILED</Badge>
  return <Badge variant="warning">SSRF_BLOCKED</Badge>
}

// ── Main Screen ────────────────────────────────────────────────────────────
export default function WebhookScreen() {
  const { data: webhook, isLoading: webhookLoading } = useWebhookConfig()
  const { data: deliveries, isLoading: deliveriesLoading } = useWebhookDeliveries()
  const { mutate: updateWebhook, isPending: updatePending } = useUpdateWebhook()

  const [editing, setEditing] = useState(false)
  const [urlInput, setUrlInput] = useState('')
  const [urlError, setUrlError] = useState<string | null>(null)
  const [saveSuccess, setSaveSuccess] = useState(false)

  // New: event type checkboxes
  const [enabledEvents, setEnabledEvents] = useState<Record<EventTypeKey, boolean>>(DEFAULT_ENABLED_EVENTS)

  // New: test webhook state
  const [testPending, setTestPending] = useState(false)
  const [testResult, setTestResult] = useState<{ status: number; ok: boolean } | null>(null)

  const toggleEvent = (key: EventTypeKey) => {
    setEnabledEvents((prev) => ({ ...prev, [key]: !prev[key] }))
  }

  const handleTestWebhook = async () => {
    setTestPending(true)
    setTestResult(null)
    // Simulate a test delivery with 800ms delay
    await new Promise<void>((resolve) => setTimeout(resolve, 800))
    // Mock: 90% success rate
    const ok = Math.random() > 0.1
    setTestResult({ status: ok ? 200 : 503, ok })
    setTestPending(false)
  }

  // Prefill form when webhook loads or edit starts
  useEffect(() => {
    if (editing && webhook) {
      setUrlInput(webhook.url)
      setUrlError(null)
    }
  }, [editing, webhook])

  const handleUrlChange = (val: string) => {
    setUrlInput(val)
    if (urlError) setUrlError(validateWebhookUrl(val))
  }

  const handleSave = () => {
    const error = validateWebhookUrl(urlInput)
    if (error) {
      setUrlError(error)
      return
    }
    updateWebhook(
      { url: urlInput },
      {
        onSuccess: () => {
          setEditing(false)
          setSaveSuccess(true)
          setTimeout(() => setSaveSuccess(false), 3000)
        },
      },
    )
  }

  const deliveryColumns = [
    {
      key: 'timestamp',
      header: 'Timestamp',
      render: (row: WebhookDelivery) => (
        <span className="text-xs text-text-muted whitespace-nowrap">{formatDate(row.timestamp)}</span>
      ),
    },
    {
      key: 'event_type',
      header: 'Event',
      render: (row: WebhookDelivery) => (
        <code className="text-xs font-mono text-text-primary/80">{row.event_type}</code>
      ),
    },
    {
      key: 'status',
      header: 'Status',
      render: (row: WebhookDelivery) => <DeliveryStatusBadge status={row.status} />,
    },
    {
      key: 'http_code',
      header: 'HTTP',
      className: 'w-20',
      render: (row: WebhookDelivery) =>
        row.http_code !== null ? (
          <span
            className={`font-mono text-xs font-semibold ${
              row.http_code >= 200 && row.http_code < 300 ? 'text-emerald-400' : 'text-danger'
            }`}
          >
            {row.http_code}
          </span>
        ) : (
          <span className="text-text-muted/40 text-xs">—</span>
        ),
    },
  ]

  return (
    <section aria-labelledby="webhook-heading" className="max-w-3xl">
      <div className="mb-6">
        <h2 id="webhook-heading" className="text-xl font-semibold text-text-primary tracking-tight">
          Webhook Config
        </h2>
        <p className="text-sm text-text-muted mt-1">
          Configure where verification events are delivered.
        </p>
      </div>

      {/* Current config card */}
      <div className="bg-bg-surface border border-border-subtle rounded-xl p-5 mb-6">
        <div className="flex items-start justify-between gap-4 mb-4">
          <div>
            <p className="text-xs text-text-muted uppercase tracking-widest mb-2">Endpoint URL</p>
            {webhookLoading ? (
              <div className="h-5 w-64 bg-bg-hover rounded animate-pulse" />
            ) : webhook ? (
              <div className="flex items-center gap-2.5">
                <code className="text-sm font-mono text-text-primary">{maskUrl(webhook.url)}</code>
                <Badge
                  variant={webhook.status === 'active' ? 'success' : webhook.status === 'failing' ? 'warning' : 'neutral'}
                  dot
                >
                  {webhook.status}
                </Badge>
              </div>
            ) : (
              <p className="text-sm text-text-muted italic">No webhook configured</p>
            )}
          </div>
          {!editing && (
            <Button
              variant="secondary"
              size="sm"
              onClick={() => setEditing(true)}
            >
              {webhook ? 'Edit URL' : 'Configure'}
            </Button>
          )}
        </div>

        {/* Webhook stats */}
        {webhook?.last_delivery_at && (
          <p className="text-xs text-text-muted">
            Last delivery:{' '}
            <span className="text-text-primary">{formatDate(webhook.last_delivery_at)}</span>
          </p>
        )}

        {/* Success notification */}
        {saveSuccess && (
          <div className="flex items-center gap-2 mt-3 p-2.5 rounded-md bg-emerald-900/20 border border-emerald-800/40 animate-fade-in">
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#10b981" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
              <polyline points="20 6 9 17 4 12" />
            </svg>
            <p className="text-xs text-emerald-400">Webhook URL updated successfully.</p>
          </div>
        )}
      </div>

      {/* Edit form */}
      {editing && (
        <div className="bg-bg-surface border border-border-subtle rounded-xl p-5 mb-6 animate-fade-in">
          <p className="text-sm font-semibold text-text-primary mb-4">Update Webhook URL</p>

          <div className="space-y-4">
            <div>
              <label htmlFor="webhook-url" className="block text-xs font-medium text-text-muted uppercase tracking-widest mb-1.5">
                HTTPS Endpoint
              </label>
              <div className="relative">
                <input
                  id="webhook-url"
                  type="url"
                  value={urlInput}
                  onChange={(e) => handleUrlChange(e.target.value)}
                  onKeyDown={(e) => { if (e.key === 'Enter') handleSave() }}
                  placeholder="https://your-server.example.com/webhooks/eudi"
                  className={`w-full h-9 px-3 rounded-md bg-bg-primary border text-text-primary text-sm placeholder:text-text-muted/50 focus:outline-none focus:ring-1 transition-colors ${
                    urlError
                      ? 'border-danger/60 focus:border-danger focus:ring-danger/20'
                      : 'border-border-subtle focus:border-accent/60 focus:ring-accent/20'
                  }`}
                  autoFocus
                />
              </div>

              {/* Validation feedback */}
              {urlError ? (
                <div className="flex items-center gap-1.5 mt-1.5">
                  <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="#ef4444" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
                    <circle cx="12" cy="12" r="10" />
                    <line x1="12" y1="8" x2="12" y2="12" />
                    <line x1="12" y1="16" x2="12.01" y2="16" />
                  </svg>
                  <p className="text-xs text-danger">{urlError}</p>
                </div>
              ) : urlInput && !urlError ? (
                <div className="flex items-center gap-1.5 mt-1.5">
                  <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="#10b981" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
                    <polyline points="20 6 9 17 4 12" />
                  </svg>
                  <p className="text-xs text-accent">Valid HTTPS endpoint</p>
                </div>
              ) : null}
            </div>

            {/* Constraints info */}
            <div className="p-3 rounded-md bg-bg-primary border border-border-subtle">
              <p className="text-xs font-medium text-text-muted mb-2 uppercase tracking-widest">Requirements</p>
              <ul className="space-y-1 text-xs text-text-muted">
                <li className="flex items-center gap-2">
                  <span className="w-1.5 h-1.5 rounded-full bg-accent-dim border border-accent/30 flex-shrink-0" />
                  Must use HTTPS
                </li>
                <li className="flex items-center gap-2">
                  <span className="w-1.5 h-1.5 rounded-full bg-accent-dim border border-accent/30 flex-shrink-0" />
                  No private/RFC1918 addresses (SSRF protection)
                </li>
                <li className="flex items-center gap-2">
                  <span className="w-1.5 h-1.5 rounded-full bg-accent-dim border border-accent/30 flex-shrink-0" />
                  Delivery timeout: 10 seconds, up to 5 retries
                </li>
              </ul>
            </div>

            <div className="flex justify-end gap-2 pt-1">
              <Button variant="ghost" onClick={() => { setEditing(false); setUrlError(null) }}>
                Cancel
              </Button>
              <Button
                variant="primary"
                onClick={handleSave}
                loading={updatePending}
                disabled={!urlInput}
              >
                Save Webhook URL
              </Button>
            </div>
          </div>
        </div>
      )}

      {/* Event type subscriptions */}
      <div className="bg-bg-surface border border-border-subtle rounded-xl p-5 mb-6">
        <h3 className="text-sm font-semibold text-text-primary mb-1">Event Subscriptions</h3>
        <p className="text-xs text-text-muted mb-4">Choose which events trigger webhook deliveries.</p>
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
          {EVENT_TYPES.map(({ key, label }) => (
            <label
              key={key}
              className="flex items-center gap-3 p-3 rounded-lg border border-border-subtle hover:border-white/20 hover:bg-bg-hover cursor-pointer transition-colors"
            >
              <input
                type="checkbox"
                checked={enabledEvents[key]}
                onChange={() => toggleEvent(key)}
                className="w-4 h-4 rounded border border-border-subtle bg-bg-primary text-accent accent-emerald-500 cursor-pointer"
              />
              <code className="text-xs font-mono text-text-primary/90">{label}</code>
            </label>
          ))}
        </div>
      </div>

      {/* Test webhook + retry policy */}
      <div className="bg-bg-surface border border-border-subtle rounded-xl p-5 mb-6">
        <div className="flex flex-wrap items-start justify-between gap-4">
          {/* Retry policy */}
          <div>
            <h3 className="text-sm font-semibold text-text-primary mb-1">Retry Policy</h3>
            <p className="text-xs text-text-muted mb-2">Automatic retries on delivery failure.</p>
            <div className="flex flex-wrap items-center gap-1.5">
              <span className="text-xs text-text-muted">5 retries with exponential backoff:</span>
              {['1s', '2s', '4s', '8s', '16s'].map((t) => (
                <span
                  key={t}
                  className="inline-block px-2 py-0.5 rounded text-xs font-mono text-emerald-400 bg-emerald-900/30 border border-emerald-800/40"
                >
                  {t}
                </span>
              ))}
            </div>
          </div>

          {/* Test webhook button */}
          <div className="flex flex-col items-end gap-2">
            <button
              onClick={handleTestWebhook}
              disabled={testPending || !webhook}
              className="inline-flex items-center gap-2 px-4 py-2 rounded-md border border-white/10 text-xs font-semibold text-text-muted hover:text-text-primary hover:border-white/20 hover:bg-white/[0.04] transition-all disabled:opacity-40 disabled:cursor-not-allowed"
            >
              {testPending ? (
                <>
                  <svg className="animate-spin" width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
                    <path d="M21 12a9 9 0 1 1-6.219-8.56" />
                  </svg>
                  Sending test…
                </>
              ) : (
                <>
                  <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
                    <polygon points="5 3 19 12 5 21 5 3" />
                  </svg>
                  Send Test Event
                </>
              )}
            </button>
            {testResult && (
              <div
                className={`flex items-center gap-1.5 px-2.5 py-1.5 rounded-md text-xs font-medium animate-fade-in ${
                  testResult.ok
                    ? 'bg-emerald-900/20 border border-emerald-800/40 text-emerald-400'
                    : 'bg-red-900/20 border border-red-800/40 text-red-400'
                }`}
              >
                {testResult.ok ? (
                  <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
                    <polyline points="20 6 9 17 4 12" />
                  </svg>
                ) : (
                  <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
                    <line x1="18" y1="6" x2="6" y2="18" /><line x1="6" y1="6" x2="18" y2="18" />
                  </svg>
                )}
                HTTP {testResult.status} — {testResult.ok ? 'test delivered' : 'delivery failed'}
              </div>
            )}
            {!webhook && (
              <p className="text-xs text-text-muted/60">Configure a webhook URL first.</p>
            )}
          </div>
        </div>
      </div>

      {/* Delivery history */}
      <div>
        <h3 className="text-sm font-semibold text-text-primary mb-3 tracking-wide">Delivery History</h3>

        <div className="bg-bg-surface rounded-xl border border-border-subtle overflow-hidden">
          <Table
            columns={deliveryColumns}
            rows={deliveries ?? []}
            keyExtractor={(row) => row.id}
            loading={deliveriesLoading}
            emptyState={
              <div className="flex flex-col items-center gap-3 py-4">
                <svg width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="#6b7280" strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round">
                  <path d="M18 16.98h-5.99c-1.1 0-1.95.68-2.49 1.66C9 19.96 7.69 21 6 21c-2.21 0-4-1.79-4-4a4 4 0 0 1 4-4h1" />
                  <path d="M6 7.02h5.99c1.1 0 1.95-.68 2.49-1.66C15 4.04 16.31 3 18 3c2.21 0 4 1.79 4 4a4 4 0 0 1-4 4h-1" />
                </svg>
                <div className="text-center">
                  <p className="text-sm font-medium text-text-primary">No deliveries yet</p>
                  <p className="text-xs text-text-muted mt-1">
                    Delivery attempts will appear here once verification events are triggered.
                  </p>
                </div>
              </div>
            }
          />
        </div>

        {/* Delivery legend */}
        <div className="flex items-center gap-4 mt-3">
          <div className="flex items-center gap-1.5">
            <Badge variant="success">DELIVERED</Badge>
            <span className="text-xs text-text-muted">HTTP 2xx received</span>
          </div>
          <div className="flex items-center gap-1.5">
            <Badge variant="danger">FAILED</Badge>
            <span className="text-xs text-text-muted">Network or HTTP error</span>
          </div>
          <div className="flex items-center gap-1.5">
            <Badge variant="warning">SSRF_BLOCKED</Badge>
            <span className="text-xs text-text-muted">Private address blocked</span>
          </div>
        </div>
      </div>
    </section>
  )
}
