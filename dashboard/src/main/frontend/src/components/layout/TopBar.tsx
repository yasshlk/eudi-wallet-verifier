import { useLocation } from 'react-router-dom'

const pageTitles: Record<string, { title: string; description: string }> = {
  '/api-keys': {
    title: 'API Keys',
    description: 'Manage authentication keys for verifier endpoint access',
  },
  '/verification-log': {
    title: 'Verification Log',
    description: 'Audit trail of credential verification sessions',
  },
  '/webhook': {
    title: 'Webhook Config',
    description: 'Configure outbound event delivery for verification results',
  },
}

export default function TopBar() {
  const location = useLocation()
  const page = pageTitles[location.pathname] ?? { title: 'Dashboard', description: '' }

  return (
    <header className="h-16 border-b border-border-subtle bg-bg-surface/50 backdrop-blur-sm flex items-center justify-between px-6 flex-shrink-0">
      <div className="flex flex-col justify-center min-w-0">
        <h1 className="text-base font-semibold text-text-primary tracking-wide leading-none">
          {page.title}
        </h1>
        {page.description && (
          <p className="text-xs text-text-muted mt-0.5 truncate">{page.description}</p>
        )}
      </div>

      <div className="flex items-center gap-3">
        {/* Environment badge */}
        <span className="hidden sm:flex items-center gap-1.5 px-2.5 py-1 rounded-md bg-accent-dim border border-accent/20 text-accent text-xs font-medium">
          <span className="w-1.5 h-1.5 rounded-full bg-accent animate-pulse" />
          Development
        </span>

        {/* Tenant */}
        <div className="flex items-center gap-2 pl-3 border-l border-border-subtle">
          <div className="w-7 h-7 rounded-md bg-bg-hover border border-border-subtle flex items-center justify-center">
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#6b7280" strokeWidth="1.75" strokeLinecap="round" strokeLinejoin="round">
              <path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2" />
              <circle cx="12" cy="7" r="4" />
            </svg>
          </div>
          <div className="hidden sm:block">
            <p className="text-xs font-medium text-text-primary leading-none">Tenant Alpha</p>
            <p className="text-xs text-text-muted mt-0.5">admin</p>
          </div>
        </div>

        {/* Sign out */}
        <button
          className="text-text-muted hover:text-danger transition-colors p-1.5 rounded-md hover:bg-bg-hover"
          title="Sign out"
          aria-label="Sign out"
        >
          <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.75" strokeLinecap="round" strokeLinejoin="round">
            <path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4" />
            <polyline points="16 17 21 12 16 7" />
            <line x1="21" y1="12" x2="9" y2="12" />
          </svg>
        </button>
      </div>
    </header>
  )
}
