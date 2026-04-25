import { useState } from 'react'

// ─────────────────────────────────────────────────────────────────────────────
// ARF 1.4 Conformance Checker — public tool, no auth required
// Theme: deep violet dark (#080612), same violet gradient as login button
// ─────────────────────────────────────────────────────────────────────────────

interface CheckItem {
  id: string
  name: string
  passed: boolean
  detail: string | null
}

interface ConformanceReport {
  compliant: boolean
  arfVersion: string
  checks: CheckItem[]
  testedAt: string
  processingMs: number
}

type ScreenState =
  | { kind: 'idle' }
  | { kind: 'loading' }
  | { kind: 'result'; report: ConformanceReport }
  | { kind: 'error'; message: string }

export default function ConformanceCheckerScreen() {
  const [vpToken, setVpToken] = useState('')
  const [state, setState] = useState<ScreenState>({ kind: 'idle' })

  async function handleCheck() {
    const trimmed = vpToken.trim()
    if (!trimmed) return

    setState({ kind: 'loading' })

    try {
      const res = await fetch('/public/conformance/check', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ vpToken: trimmed, format: 'sd_jwt_vc' }),
      })

      if (res.status === 429) {
        const body = await res.json() as { error: string }
        setState({ kind: 'error', message: body.error ?? 'Rate limit exceeded. Try again in 60 seconds.' })
        return
      }

      if (!res.ok) {
        const body = await res.json() as { error?: string }
        setState({ kind: 'error', message: body.error ?? `Server error (${res.status})` })
        return
      }

      const report = await res.json() as ConformanceReport
      setState({ kind: 'result', report })
    } catch {
      setState({ kind: 'error', message: 'Could not connect to conformance service.' })
    }
  }

  return (
    <div style={{
      background: '#080612',
      color: '#fff',
      minHeight: '100vh',
      fontFamily: "'Inter', system-ui, sans-serif",
      display: 'flex',
      flexDirection: 'column',
      alignItems: 'center',
      padding: '80px 24px 120px',
    }}>

      {/* ── Ambient glow ──────────────────────────────────────────────────── */}
      <div style={{ position: 'fixed', inset: 0, pointerEvents: 'none', zIndex: 0 }}>
        <div style={{
          position: 'absolute', top: '-10%', left: '50%', transform: 'translateX(-50%)',
          width: 800, height: 600,
          background: 'radial-gradient(ellipse at 50% 40%, rgba(147,51,234,0.30) 0%, transparent 65%)',
          filter: 'blur(60px)',
        }} />
        <div style={{
          position: 'absolute', inset: 0,
          backgroundImage: 'linear-gradient(rgba(255,255,255,0.02) 1px, transparent 1px), linear-gradient(90deg, rgba(255,255,255,0.02) 1px, transparent 1px)',
          backgroundSize: '64px 64px',
        }} />
      </div>

      {/* ── Content ───────────────────────────────────────────────────────── */}
      <div style={{ position: 'relative', zIndex: 1, maxWidth: 720, width: '100%' }}>

        {/* Badge */}
        <div style={{
          display: 'inline-flex', alignItems: 'center', gap: 8,
          padding: '6px 14px', borderRadius: 100, marginBottom: 24,
          background: 'rgba(147,51,234,0.15)',
          border: '1px solid rgba(147,51,234,0.4)',
        }}>
          <span style={{ fontSize: 11 }}>🇪🇺</span>
          <span style={{ fontSize: 12, fontWeight: 600, color: '#c084fc', letterSpacing: '0.04em' }}>
            ARF 1.4 · eIDAS 2.0
          </span>
        </div>

        {/* Title */}
        <h1 style={{
          fontSize: 'clamp(2rem, 5vw, 3rem)',
          fontWeight: 800,
          letterSpacing: '-0.03em',
          lineHeight: 1.1,
          marginBottom: 16,
          background: 'linear-gradient(135deg, #fff 30%, #c084fc 100%)',
          WebkitBackgroundClip: 'text',
          WebkitTextFillColor: 'transparent',
        }}>
          ARF Conformance Checker
        </h1>

        <p style={{ fontSize: 16, color: 'rgba(255,255,255,0.55)', marginBottom: 48, lineHeight: 1.6 }}>
          Paste a VP token to check eIDAS 2.0 / ARF 1.4 compliance.{' '}
          <span style={{ color: 'rgba(255,255,255,0.35)' }}>Free, no account required.</span>
        </p>

        {/* Input card */}
        <div style={{
          background: 'rgba(255,255,255,0.03)',
          border: '1px solid rgba(255,255,255,0.08)',
          borderRadius: 16,
          padding: 24,
          marginBottom: 24,
        }}>
          <label style={{ display: 'block', fontSize: 13, fontWeight: 600, color: 'rgba(255,255,255,0.5)', marginBottom: 10, letterSpacing: '0.04em' }}>
            VP TOKEN
          </label>
          <textarea
            value={vpToken}
            onChange={e => setVpToken(e.target.value)}
            placeholder="eyJ..."
            spellCheck={false}
            style={{
              width: '100%',
              minHeight: 160,
              background: 'rgba(255,255,255,0.05)',
              border: '1px solid rgba(255,255,255,0.10)',
              borderRadius: 12,
              padding: 16,
              color: '#fff',
              fontFamily: "'JetBrains Mono', 'Fira Code', 'Courier New', monospace",
              fontSize: 13,
              lineHeight: 1.6,
              resize: 'vertical',
              outline: 'none',
              boxSizing: 'border-box',
              transition: 'border-color 0.2s',
            }}
            onFocus={e => { e.currentTarget.style.borderColor = 'rgba(147,51,234,0.5)' }}
            onBlur={e => { e.currentTarget.style.borderColor = 'rgba(255,255,255,0.10)' }}
          />

          <button
            onClick={handleCheck}
            disabled={state.kind === 'loading' || !vpToken.trim()}
            style={{
              marginTop: 16,
              width: '100%',
              height: 44,
              borderRadius: 10,
              border: 'none',
              cursor: state.kind === 'loading' || !vpToken.trim() ? 'not-allowed' : 'pointer',
              background: state.kind === 'loading' || !vpToken.trim()
                ? 'rgba(147,51,234,0.35)'
                : 'linear-gradient(135deg, #9333ea, #7c3aed)',
              color: '#fff',
              fontSize: 14,
              fontWeight: 700,
              letterSpacing: '0.02em',
              boxShadow: state.kind === 'loading' || !vpToken.trim()
                ? 'none'
                : '0 4px 20px rgba(147,51,234,0.45)',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              gap: 8,
              transition: 'opacity 0.2s',
            }}
            onMouseEnter={e => { if (state.kind !== 'loading') e.currentTarget.style.opacity = '0.88' }}
            onMouseLeave={e => { e.currentTarget.style.opacity = '1' }}
          >
            {state.kind === 'loading' ? <Spinner /> : 'Check Compliance'}
          </button>
        </div>

        {/* ── Error state ──────────────────────────────────────────────────── */}
        {state.kind === 'error' && (
          <div style={{
            background: 'rgba(239,68,68,0.12)',
            border: '1px solid rgba(239,68,68,0.35)',
            borderRadius: 12,
            padding: '14px 18px',
            color: '#fca5a5',
            fontSize: 14,
            display: 'flex',
            alignItems: 'center',
            gap: 10,
          }}>
            <span style={{ fontSize: 18 }}>⚠</span>
            {state.message}
          </div>
        )}

        {/* ── Result state ─────────────────────────────────────────────────── */}
        {state.kind === 'result' && <ResultPanel report={state.report} />}
      </div>
    </div>
  )
}

// ── Sub-components ─────────────────────────────────────────────────────────────

function ResultPanel({ report }: { report: ConformanceReport }) {
  return (
    <div style={{
      background: 'rgba(255,255,255,0.03)',
      border: `1px solid ${report.compliant ? 'rgba(34,197,94,0.35)' : 'rgba(239,68,68,0.35)'}`,
      borderRadius: 16,
      padding: 24,
    }}>
      {/* Overall verdict */}
      <div style={{ display: 'flex', alignItems: 'center', gap: 14, marginBottom: 28 }}>
        <div style={{
          width: 48, height: 48, borderRadius: 12,
          background: report.compliant ? 'rgba(34,197,94,0.15)' : 'rgba(239,68,68,0.15)',
          border: `1px solid ${report.compliant ? 'rgba(34,197,94,0.4)' : 'rgba(239,68,68,0.4)'}`,
          display: 'flex', alignItems: 'center', justifyContent: 'center',
          fontSize: 22,
          flexShrink: 0,
        }}>
          {report.compliant ? '✅' : '❌'}
        </div>
        <div>
          <div style={{
            fontSize: 20, fontWeight: 800, letterSpacing: '-0.02em',
            color: report.compliant ? '#4ade80' : '#f87171',
          }}>
            {report.compliant ? 'ARF 1.4 Compliant' : 'Not Compliant'}
          </div>
          <div style={{ fontSize: 13, color: 'rgba(255,255,255,0.35)', marginTop: 2 }}>
            ARF version {report.arfVersion}
          </div>
        </div>
      </div>

      {/* Individual checks */}
      <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
        {report.checks.map(item => (
          <CheckRow key={item.id} item={item} />
        ))}
      </div>

      {/* Footer */}
      <div style={{
        marginTop: 20, paddingTop: 16,
        borderTop: '1px solid rgba(255,255,255,0.06)',
        fontSize: 12, color: 'rgba(255,255,255,0.25)',
        display: 'flex', justifyContent: 'space-between',
      }}>
        <span>Checked in {report.processingMs}ms</span>
        <span>{new Date(report.testedAt).toLocaleString()}</span>
      </div>
    </div>
  )
}

function CheckRow({ item }: { item: CheckItem }) {
  return (
    <div style={{
      display: 'flex', alignItems: 'flex-start', gap: 12,
      padding: '10px 14px',
      borderRadius: 8,
      background: item.passed ? 'rgba(34,197,94,0.06)' : 'rgba(239,68,68,0.06)',
      border: `1px solid ${item.passed ? 'rgba(34,197,94,0.15)' : 'rgba(239,68,68,0.15)'}`,
    }}>
      <span style={{ fontSize: 15, flexShrink: 0, marginTop: 1 }}>
        {item.passed ? '✓' : '✗'}
      </span>
      <div style={{ flex: 1, minWidth: 0 }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
          <span style={{
            fontSize: 10, fontWeight: 700, letterSpacing: '0.06em',
            color: 'rgba(255,255,255,0.3)',
            fontFamily: "'JetBrains Mono', monospace",
          }}>
            {item.id}
          </span>
          <span style={{ fontSize: 13, fontWeight: 600, color: item.passed ? '#86efac' : '#fca5a5' }}>
            {item.name}
          </span>
        </div>
        {item.detail && (
          <div style={{ fontSize: 12, color: 'rgba(255,255,255,0.4)', marginTop: 4 }}>
            {item.detail}
          </div>
        )}
      </div>
    </div>
  )
}

function Spinner() {
  return (
    <div style={{
      width: 16, height: 16, borderRadius: '50%',
      border: '2px solid rgba(255,255,255,0.3)',
      borderTopColor: '#fff',
      animation: 'spin 0.7s linear infinite',
    }}>
      <style>{`@keyframes spin { to { transform: rotate(360deg); } }`}</style>
    </div>
  )
}
