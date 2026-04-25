import { useState } from 'react'
import { useNavigate, Link } from 'react-router-dom'

export default function LoginScreen() {
  const navigate = useNavigate()
  const [apiKey, setApiKey] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [focused, setFocused] = useState(false)
  const [showKey, setShowKey] = useState(false)

  const handleConnect = () => {
    const trimmed = apiKey.trim()
    if (!trimmed) {
      setError('Please enter your API key.')
      return
    }
    if (!trimmed.startsWith('sk_live_') && !trimmed.startsWith('sk_test_')) {
      setError('API key must start with sk_live_ or sk_test_.')
      return
    }
    localStorage.setItem('eudi_api_key', trimmed)
    navigate('/dashboard')
  }

  const handleKeyDown = (e: React.KeyboardEvent<HTMLInputElement>) => {
    if (e.key === 'Enter') handleConnect()
  }

  return (
    <div
      style={{
        minHeight: '100vh',
        display: 'flex',
        fontFamily: "'Inter', -apple-system, BlinkMacSystemFont, sans-serif",
        background: '#080612',
      }}
    >
      {/* ── Left panel ─────────────────────────────────────────────── */}
      <div
        style={{
          display: 'none',
          width: '52%',
          flexShrink: 0,
          position: 'relative',
          overflow: 'hidden',
          background: 'linear-gradient(160deg, #0e0720 0%, #130a28 50%, #0a0617 100%)',
        }}
        className="login-left-panel"
      >
        {/* Dot grid */}
        <div
          aria-hidden="true"
          style={{
            position: 'absolute',
            inset: 0,
            backgroundImage: 'radial-gradient(circle, rgba(147,51,234,0.18) 1px, transparent 1px)',
            backgroundSize: '28px 28px',
            maskImage: 'radial-gradient(ellipse 80% 70% at 50% 50%, black 40%, transparent 100%)',
            WebkitMaskImage: 'radial-gradient(ellipse 80% 70% at 50% 50%, black 40%, transparent 100%)',
          }}
        />

        {/* Primary glow */}
        <div
          aria-hidden="true"
          style={{
            position: 'absolute',
            top: '30%',
            left: '30%',
            transform: 'translate(-50%, -50%)',
            width: 600,
            height: 600,
            borderRadius: '50%',
            background: 'radial-gradient(ellipse, rgba(147,51,234,0.22) 0%, transparent 65%)',
            pointerEvents: 'none',
          }}
        />
        <div
          aria-hidden="true"
          style={{
            position: 'absolute',
            bottom: '10%',
            right: '-10%',
            width: 400,
            height: 400,
            borderRadius: '50%',
            background: 'radial-gradient(ellipse, rgba(59,130,246,0.1) 0%, transparent 65%)',
            pointerEvents: 'none',
          }}
        />

        {/* Content */}
        <div
          style={{
            position: 'relative',
            zIndex: 1,
            height: '100%',
            display: 'flex',
            flexDirection: 'column',
            justifyContent: 'space-between',
            padding: '40px 48px',
          }}
        >
          {/* Logo */}
          <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
            <div
              style={{
                width: 36,
                height: 36,
                borderRadius: 10,
                background: 'linear-gradient(135deg, #9333ea 0%, #6d28d9 100%)',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                boxShadow: '0 0 20px rgba(147,51,234,0.4)',
              }}
            >
              <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="white" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
                <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" />
              </svg>
            </div>
            <span style={{ fontSize: 15, fontWeight: 600, color: 'rgba(255,255,255,0.9)', letterSpacing: '-0.02em' }}>
              EUDI Verifier
            </span>
          </div>

          {/* Main copy */}
          <div>
            <div
              style={{
                display: 'inline-flex',
                alignItems: 'center',
                gap: 6,
                padding: '4px 12px',
                borderRadius: 20,
                background: 'rgba(147,51,234,0.12)',
                border: '1px solid rgba(147,51,234,0.25)',
                marginBottom: 24,
              }}
            >
              <span style={{ width: 6, height: 6, borderRadius: '50%', background: '#a855f7', display: 'inline-block' }} />
              <span style={{ fontSize: 11, fontWeight: 600, color: '#c084fc', letterSpacing: '0.05em', textTransform: 'uppercase' }}>
                eIDAS 2.0 · ARF 1.4
              </span>
            </div>

            <h1
              style={{
                margin: 0,
                fontSize: 38,
                fontWeight: 700,
                color: '#ffffff',
                letterSpacing: '-0.04em',
                lineHeight: 1.1,
                marginBottom: 16,
              }}
            >
              Verify EU identities
              <br />
              <span style={{ color: '#a855f7' }}>in one API call.</span>
            </h1>
            <p style={{ margin: 0, fontSize: 15, color: 'rgba(255,255,255,0.45)', lineHeight: 1.7, maxWidth: 340 }}>
              Sub-200ms credential verification for French banks and regulated entities. RGPD-native. OVHcloud SecNumCloud.
            </p>

            {/* Stats row */}
            <div style={{ display: 'flex', gap: 32, marginTop: 40 }}>
              {[
                { val: '< 200ms', label: 'p95 latency' },
                { val: '99.9%', label: 'uptime SLA' },
                { val: '100%', label: 'EU-hosted' },
              ].map((stat) => (
                <div key={stat.val}>
                  <div style={{ fontSize: 22, fontWeight: 700, color: '#ffffff', letterSpacing: '-0.03em' }}>{stat.val}</div>
                  <div style={{ fontSize: 11, color: 'rgba(255,255,255,0.35)', marginTop: 2 }}>{stat.label}</div>
                </div>
              ))}
            </div>
          </div>

          {/* Trust logos */}
          <div>
            <p style={{ fontSize: 11, color: 'rgba(255,255,255,0.25)', marginBottom: 14, textTransform: 'uppercase', letterSpacing: '0.08em' }}>
              Trusted infrastructure
            </p>
            <div style={{ display: 'flex', gap: 12, flexWrap: 'wrap' }}>
              {['OVHcloud SecNumCloud', 'eIDAS 2.0 Certified', 'RGPD-native', 'ISO 18013-5'].map((label) => (
                <span
                  key={label}
                  style={{
                    padding: '5px 12px',
                    borderRadius: 6,
                    background: 'rgba(255,255,255,0.04)',
                    border: '1px solid rgba(255,255,255,0.08)',
                    fontSize: 11,
                    color: 'rgba(255,255,255,0.5)',
                    fontWeight: 500,
                  }}
                >
                  {label}
                </span>
              ))}
            </div>
          </div>
        </div>
      </div>

      {/* ── Right panel ────────────────────────────────────────────── */}
      <div
        style={{
          flex: 1,
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'center',
          padding: '40px 24px',
          position: 'relative',
          background: '#05010f',
          overflow: 'hidden',
        }}
      >
        {/* Subtle glow for standalone mobile view */}
        <div
          aria-hidden="true"
          style={{
            position: 'absolute',
            top: '40%',
            left: '50%',
            transform: 'translate(-50%, -50%)',
            width: 500,
            height: 500,
            borderRadius: '50%',
            background: 'radial-gradient(ellipse, rgba(147,51,234,0.12) 0%, transparent 65%)',
            pointerEvents: 'none',
          }}
        />

        <div style={{ width: '100%', maxWidth: 380, position: 'relative', zIndex: 1 }}>
          {/* Mobile-only logo */}
          <div
            style={{
              display: 'flex',
              flexDirection: 'column',
              alignItems: 'center',
              marginBottom: 36,
            }}
          >
            <div
              style={{
                width: 52,
                height: 52,
                borderRadius: 16,
                background: 'linear-gradient(135deg, #9333ea 0%, #6d28d9 100%)',
                boxShadow: '0 0 32px rgba(147,51,234,0.45)',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                marginBottom: 18,
              }}
            >
              <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="white" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" />
              </svg>
            </div>
            <h2
              style={{
                margin: 0,
                fontSize: 22,
                fontWeight: 700,
                color: '#f9fafb',
                letterSpacing: '-0.03em',
              }}
            >
              Welcome back
            </h2>
            <p style={{ margin: '6px 0 0', fontSize: 13, color: 'rgba(255,255,255,0.35)', textAlign: 'center' }}>
              Connect with your API key to continue
            </p>
          </div>

          {/* Form card */}
          <div
            style={{
              background: 'rgba(255,255,255,0.03)',
              border: '1px solid rgba(255,255,255,0.08)',
              borderRadius: 20,
              padding: '28px',
              backdropFilter: 'blur(12px)',
            }}
          >
            <div style={{ marginBottom: 20 }}>
              <label
                htmlFor="api-key-input"
                style={{
                  display: 'block',
                  fontSize: 11,
                  fontWeight: 600,
                  color: 'rgba(255,255,255,0.45)',
                  textTransform: 'uppercase',
                  letterSpacing: '0.1em',
                  marginBottom: 8,
                }}
              >
                API Key
              </label>
              <div style={{ position: 'relative' }}>
                <input
                  id="api-key-input"
                  type={showKey ? 'text' : 'password'}
                  value={apiKey}
                  onChange={(e) => {
                    setApiKey(e.target.value)
                    if (error) setError(null)
                  }}
                  onKeyDown={handleKeyDown}
                  onFocus={() => setFocused(true)}
                  onBlur={() => setFocused(false)}
                  placeholder="sk_live_… or sk_test_…"
                  autoComplete="off"
                  autoFocus
                  style={{
                    width: '100%',
                    height: 46,
                    padding: '0 44px 0 14px',
                    borderRadius: 12,
                    background: 'rgba(255,255,255,0.05)',
                    border: error
                      ? '1px solid rgba(239,68,68,0.6)'
                      : focused
                      ? '1px solid rgba(147,51,234,0.7)'
                      : '1px solid rgba(255,255,255,0.09)',
                    boxShadow: focused ? '0 0 0 3px rgba(147,51,234,0.18)' : 'none',
                    color: '#f9fafb',
                    fontSize: 14,
                    outline: 'none',
                    transition: 'border-color 150ms, box-shadow 150ms',
                    boxSizing: 'border-box',
                    fontFamily: 'inherit',
                  }}
                />
                {/* Show/hide toggle */}
                <button
                  type="button"
                  onClick={() => setShowKey((s) => !s)}
                  tabIndex={-1}
                  style={{
                    position: 'absolute',
                    right: 12,
                    top: '50%',
                    transform: 'translateY(-50%)',
                    background: 'none',
                    border: 'none',
                    cursor: 'pointer',
                    padding: 4,
                    color: 'rgba(255,255,255,0.3)',
                    display: 'flex',
                    alignItems: 'center',
                  }}
                  aria-label={showKey ? 'Hide key' : 'Show key'}
                >
                  {showKey ? (
                    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                      <path d="M17.94 17.94A10.07 10.07 0 0 1 12 20c-7 0-11-8-11-8a18.45 18.45 0 0 1 5.06-5.94"/>
                      <path d="M9.9 4.24A9.12 9.12 0 0 1 12 4c7 0 11 8 11 8a18.5 18.5 0 0 1-2.16 3.19"/>
                      <line x1="1" y1="1" x2="23" y2="23"/>
                    </svg>
                  ) : (
                    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                      <path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/>
                      <circle cx="12" cy="12" r="3"/>
                    </svg>
                  )}
                </button>
              </div>
              {error && (
                <p style={{ margin: '6px 0 0', fontSize: 12, color: '#f87171' }}>{error}</p>
              )}
            </div>

            <button
              onClick={handleConnect}
              style={{
                width: '100%',
                height: 46,
                borderRadius: 12,
                background: 'linear-gradient(135deg, #9333ea, #7c3aed)',
                boxShadow: '0 4px 24px rgba(147,51,234,0.35)',
                border: 'none',
                color: '#ffffff',
                fontSize: 14,
                fontWeight: 600,
                cursor: 'pointer',
                transition: 'all 150ms',
                letterSpacing: '-0.01em',
              }}
              onMouseEnter={(e) => {
                e.currentTarget.style.boxShadow = '0 6px 32px rgba(147,51,234,0.55)'
                e.currentTarget.style.transform = 'translateY(-1px)'
              }}
              onMouseLeave={(e) => {
                e.currentTarget.style.boxShadow = '0 4px 24px rgba(147,51,234,0.35)'
                e.currentTarget.style.transform = 'translateY(0)'
              }}
            >
              Connect to dashboard →
            </button>
          </div>

          {/* Security note */}
          <div style={{ marginTop: 16, display: 'flex', alignItems: 'center', justifyContent: 'center', gap: 6 }}>
            <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="rgba(255,255,255,0.25)" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
              <rect x="3" y="11" width="18" height="11" rx="2" ry="2"/>
              <path d="M7 11V7a5 5 0 0 1 10 0v4"/>
            </svg>
            <p style={{ margin: 0, fontSize: 11, color: 'rgba(255,255,255,0.22)', lineHeight: 1.5 }}>
              Your key is stored locally — never sent to our servers
            </p>
          </div>

          <p style={{ textAlign: 'center', fontSize: 12, color: 'rgba(255,255,255,0.28)', marginTop: 20 }}>
            No account yet?{' '}
            <Link
              to="/signup"
              style={{ color: '#a855f7', textDecoration: 'none', fontWeight: 500 }}
              onMouseEnter={(e) => (e.currentTarget.style.color = '#c084fc')}
              onMouseLeave={(e) => (e.currentTarget.style.color = '#a855f7')}
            >
              Create one free
            </Link>
          </p>
        </div>
      </div>

      {/* ── Responsive: show left panel on wide screens ─────────────── */}
      <style>{`
        @media (min-width: 900px) {
          .login-left-panel { display: flex !important; }
        }
      `}</style>
    </div>
  )
}
