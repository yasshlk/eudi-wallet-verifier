import { useState } from 'react'
import { useApiKeys, useCreateApiKey, useRevokeApiKey, type ApiKey, type CreateApiKeyResponse } from '../hooks/useApiKeys'
import Button from '../components/ui/Button'
import Modal from '../components/ui/Modal'
import Table from '../components/ui/Table'

function formatDate(iso: string): string {
  return new Intl.DateTimeFormat('en-GB', {
    day: 'numeric',
    month: 'short',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  }).format(new Date(iso))
}

function PlusIcon() {
  return (
    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
      <line x1="12" y1="5" x2="12" y2="19" />
      <line x1="5" y1="12" x2="19" y2="12" />
    </svg>
  )
}

function CopyIcon() {
  return (
    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
      <rect x="9" y="9" width="13" height="13" rx="2" ry="2" />
      <path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1" />
    </svg>
  )
}

function TrashIcon() {
  return (
    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
      <polyline points="3 6 5 6 21 6" />
      <path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2" />
    </svg>
  )
}

// ── Create Key Modal ───────────────────────────────────────────────────────
interface CreateKeyModalProps {
  open: boolean
  onClose: () => void
}

function CreateKeyModal({ open, onClose }: CreateKeyModalProps) {
  const [label, setLabel] = useState('')
  const [created, setCreated] = useState<CreateApiKeyResponse | null>(null)
  const [copied, setCopied] = useState(false)
  const { mutate, isPending } = useCreateApiKey()

  const handleCreate = () => {
    if (!label.trim()) return
    mutate(
      { label: label.trim() },
      {
        onSuccess: (data) => setCreated(data),
      },
    )
  }

  const handleCopy = async () => {
    if (!created) return
    await navigator.clipboard.writeText(created.full_key)
    setCopied(true)
    setTimeout(() => setCopied(false), 2000)
  }

  const handleClose = () => {
    setLabel('')
    setCreated(null)
    setCopied(false)
    onClose()
  }

  return (
    <Modal open={open} onClose={handleClose} title={created ? 'API Key Created' : 'Create API Key'} size="md">
      {!created ? (
        <div className="space-y-5">
          <div>
            <label htmlFor="key-label" className="block text-sm font-medium text-text-primary mb-2">
              Key Label
            </label>
            <input
              id="key-label"
              type="text"
              value={label}
              onChange={(e) => setLabel(e.target.value)}
              onKeyDown={(e) => { if (e.key === 'Enter') handleCreate() }}
              placeholder="e.g. Production Integration, CI/CD Pipeline…"
              maxLength={80}
              className="w-full h-9 px-3 rounded-md bg-bg-primary border border-border-subtle text-text-primary text-sm placeholder:text-text-muted/60 focus:outline-none focus:border-accent/60 focus:ring-1 focus:ring-accent/30 transition-colors"
            />
            <p className="mt-1.5 text-xs text-text-muted">
              A descriptive name helps identify where this key is used.
            </p>
          </div>
          <div className="flex justify-end gap-2 pt-2 border-t border-border-subtle">
            <Button variant="ghost" onClick={handleClose}>
              Cancel
            </Button>
            <Button
              variant="primary"
              onClick={handleCreate}
              loading={isPending}
              disabled={!label.trim()}
            >
              Generate Key
            </Button>
          </div>
        </div>
      ) : (
        <div className="space-y-5">
          {/* Warning banner */}
          <div className="flex items-start gap-3 p-3.5 rounded-md bg-amber-900/20 border border-amber-800/40">
            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="#f59e0b" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" className="mt-0.5 flex-shrink-0">
              <path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z" />
              <line x1="12" y1="9" x2="12" y2="13" />
              <line x1="12" y1="17" x2="12.01" y2="17" />
            </svg>
            <p className="text-xs text-amber-300 leading-relaxed">
              <span className="font-semibold">This key will never be shown again.</span> Copy it now and store it securely. If lost, you must revoke and create a new key.
            </p>
          </div>

          {/* Key display */}
          <div>
            <p className="text-xs font-medium text-text-muted uppercase tracking-widest mb-2">Your API Key</p>
            <div className="flex items-center gap-2 p-3 rounded-md bg-bg-primary border border-border-subtle group">
              <code className="flex-1 text-xs font-mono text-accent break-all leading-relaxed">
                {created.full_key}
              </code>
              <button
                onClick={handleCopy}
                className={`flex-shrink-0 p-1.5 rounded transition-all ${
                  copied
                    ? 'text-accent bg-accent-dim'
                    : 'text-text-muted hover:text-text-primary hover:bg-bg-hover'
                }`}
                title="Copy to clipboard"
                aria-label="Copy API key"
              >
                {copied ? (
                  <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
                    <polyline points="20 6 9 17 4 12" />
                  </svg>
                ) : (
                  <CopyIcon />
                )}
              </button>
            </div>
          </div>

          {/* Key metadata */}
          <div className="grid grid-cols-2 gap-3 text-xs">
            <div>
              <span className="text-text-muted">Label</span>
              <p className="text-text-primary font-medium mt-0.5">{created.label}</p>
            </div>
            <div>
              <span className="text-text-muted">Prefix</span>
              <p className="font-mono text-text-primary mt-0.5">{created.key_prefix}</p>
            </div>
          </div>

          <div className="flex justify-end pt-2 border-t border-border-subtle">
            <Button variant="primary" onClick={handleClose}>
              Done — I've saved the key
            </Button>
          </div>
        </div>
      )}
    </Modal>
  )
}

// ── Revoke Confirm Modal ───────────────────────────────────────────────────
interface RevokeModalProps {
  apiKey: ApiKey | null
  onClose: () => void
}

function RevokeModal({ apiKey, onClose }: RevokeModalProps) {
  const { mutate, isPending } = useRevokeApiKey()

  const handleRevoke = () => {
    if (!apiKey) return
    mutate({ id: apiKey.id }, { onSuccess: onClose })
  }

  return (
    <Modal open={!!apiKey} onClose={onClose} title="Revoke API Key" size="sm">
      <div className="space-y-5">
        <p className="text-sm text-text-muted leading-relaxed">
          Are you sure you want to revoke{' '}
          <span className="font-mono text-text-primary text-xs bg-bg-hover px-1.5 py-0.5 rounded">
            {apiKey?.key_prefix}
          </span>{' '}
          (<span className="text-text-primary">{apiKey?.label}</span>)?
          <br />
          <br />
          Any service using this key will immediately lose access. This action cannot be undone.
        </p>
        <div className="flex justify-end gap-2 pt-2 border-t border-border-subtle">
          <Button variant="ghost" onClick={onClose}>
            Cancel
          </Button>
          <Button variant="danger" onClick={handleRevoke} loading={isPending}>
            Revoke Key
          </Button>
        </div>
      </div>
    </Modal>
  )
}

// ── Main Screen ────────────────────────────────────────────────────────────
export default function ApiKeysScreen() {
  const { data: keys, isLoading } = useApiKeys()
  const [createOpen, setCreateOpen] = useState(false)
  const [revokeTarget, setRevokeTarget] = useState<ApiKey | null>(null)

  const columns = [
    {
      key: 'key_prefix',
      header: 'Key Prefix',
      render: (row: ApiKey) => (
        <code className="font-mono text-xs text-accent bg-accent-dim/50 px-2 py-1 rounded">
          {row.key_prefix}
        </code>
      ),
    },
    {
      key: 'label',
      header: 'Label',
      render: (row: ApiKey) => (
        <span className="text-text-primary font-medium">{row.label}</span>
      ),
    },
    {
      key: 'created_at',
      header: 'Created',
      render: (row: ApiKey) => (
        <span className="text-text-muted text-xs">{formatDate(row.created_at)}</span>
      ),
    },
    {
      key: 'actions',
      header: '',
      className: 'w-24 text-right',
      render: (row: ApiKey) => (
        <Button
          variant="danger"
          size="sm"
          icon={<TrashIcon />}
          onClick={(e) => {
            e.stopPropagation()
            setRevokeTarget(row)
          }}
          aria-label={`Revoke key ${row.label}`}
        >
          Revoke
        </Button>
      ),
    },
  ]

  return (
    <section aria-labelledby="api-keys-heading">
      {/* Page header */}
      <div className="flex items-center justify-between mb-6">
        <div>
          <h2 id="api-keys-heading" className="text-xl font-semibold text-text-primary tracking-tight">
            API Keys
          </h2>
          <p className="text-sm text-text-muted mt-1">
            {keys ? `${keys.length} key${keys.length === 1 ? '' : 's'} active` : 'Loading…'}
          </p>
        </div>
        <Button
          variant="primary"
          icon={<PlusIcon />}
          onClick={() => setCreateOpen(true)}
        >
          Create new key
        </Button>
      </div>

      {/* Stats strip */}
      <div className="grid grid-cols-2 sm:grid-cols-3 gap-3 mb-6">
        <div className="bg-bg-surface border border-border-subtle rounded-lg p-4">
          <p className="text-xs text-text-muted uppercase tracking-widest mb-1">Total Keys</p>
          <p className="text-2xl font-bold text-text-primary">{isLoading ? '—' : keys?.length ?? 0}</p>
        </div>
        <div className="bg-bg-surface border border-border-subtle rounded-lg p-4">
          <p className="text-xs text-text-muted uppercase tracking-widest mb-1">Live Keys</p>
          <p className="text-2xl font-bold text-accent">
            {isLoading ? '—' : keys?.filter((k) => k.key_prefix.startsWith('sk_live')).length ?? 0}
          </p>
        </div>
        <div className="bg-bg-surface border border-border-subtle rounded-lg p-4 col-span-2 sm:col-span-1">
          <p className="text-xs text-text-muted uppercase tracking-widest mb-1">Test Keys</p>
          <p className="text-2xl font-bold text-text-muted">
            {isLoading ? '—' : keys?.filter((k) => k.key_prefix.startsWith('sk_test')).length ?? 0}
          </p>
        </div>
      </div>

      {/* Table */}
      <div className="bg-bg-surface rounded-xl border border-border-subtle overflow-hidden">
        <Table
          columns={columns}
          rows={keys ?? []}
          keyExtractor={(row) => row.id}
          loading={isLoading}
          emptyState={
            <div className="flex flex-col items-center gap-3">
              <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="#6b7280" strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round">
                <circle cx="7.5" cy="15.5" r="5.5" />
                <path d="M21 2l-9.6 9.6" />
                <path d="M15.5 7.5l3 3" />
              </svg>
              <div>
                <p className="text-sm font-medium text-text-primary">No API keys yet</p>
                <p className="text-xs text-text-muted mt-1">Create your first key to start making authenticated requests.</p>
              </div>
              <Button variant="primary" size="sm" icon={<PlusIcon />} onClick={() => setCreateOpen(true)}>
                Create first key
              </Button>
            </div>
          }
        />
      </div>

      {/* Security note */}
      <p className="mt-4 text-xs text-text-muted">
        Keys authenticate requests via the{' '}
        <code className="font-mono text-text-primary/80 bg-bg-hover px-1 py-0.5 rounded text-xs">X-API-Key</code>{' '}
        header. Treat them as passwords — never expose in client-side code or public repositories.
      </p>

      <CreateKeyModal open={createOpen} onClose={() => setCreateOpen(false)} />
      <RevokeModal apiKey={revokeTarget} onClose={() => setRevokeTarget(null)} />
    </section>
  )
}
