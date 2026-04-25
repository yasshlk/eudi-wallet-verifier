import { useState } from 'react'
import { useNavigate, Link } from 'react-router-dom'

// ── Plan definitions ──────────────────────────────────────────────────────────

interface Plan {
  id: 'starter' | 'growth' | 'scale'
  name: string
  price: string
  quota: string
  overage: string
  highlight: boolean
}

const PLANS: Plan[] = [
  {
    id: 'starter',
    name: 'Starter',
    price: '€149',
    quota: '1,000 verifications / mo',
    overage: '€0.20 / extra',
    highlight: false,
  },
  {
    id: 'growth',
    name: 'Growth',
    price: '€499',
    quota: '10,000 verifications / mo',
    overage: '€0.10 / extra',
    highlight: true,
  },
  {
    id: 'scale',
    name: 'Scale',
    price: '€1,499',
    quota: '100,000 verifications / mo',
    overage: '€0.05 / extra',
    highlight: false,
  },
]

const FEATURES = [
  { icon: '⚡', title: 'Sub-200ms p95', desc: 'Real latency. Caffeine cache, PgBouncer pooling.' },
  { icon: '🛡', title: 'RGPD by design', desc: 'VP tokens never stored. Right to erasure via API.' },
  { icon: '🔒', title: 'Row-level isolation', desc: 'PostgreSQL RLS at DB layer. Physically isolated.' },
  { icon: '🇪🇺', title: '100% EU-hosted', desc: 'OVHcloud SecNumCloud. EU LOTL validated hourly.' },
]

// ── Types ─────────────────────────────────────────────────────────────────────

type Step = 'form' | 'success'

interface FormState {
  companyName: string
  email: string
  plan: Plan['id']
}

interface FieldErrors {
  companyName?: string
  email?: string
}

// ── Shared helpers ────────────────────────────────────────────────────────────

const labelStyle: React.CSSProperties = {
  display: 'block',
  fontSize: 11,
  fontWeight: 600,
  color: 'rgba(255,255,255,0.4)',
  textTransform: 'uppercase',
  letterSpacing: '0.1em',
  marginBottom: 8,
}

function inputStyle(hasError: boolean, focused: boolean): React.CSSProperties {
  return {
    width: '100%',
    height: 44,
    padding: '0 14px',
    borderRadius: 12,
    background: 'rgba(255,255,255,0.05)',
    border: hasError
      ? '1px solid rgba(239,68,68,0.6)'
      : focused
      ? '1px solid rgba(147,51,234,0.7)'
      : '1px solid rgba(255,255,255,0.09)',
    boxShadow: hasError
      ? '0 0 0 3px rgba(239,68,68,0.12)'
      : focused
      ? '0 0 0 3px rgba(147,51,234,0.18)'
      : 'none',
    color: '#f9fafb',
    fontSize: 14,
    outline: 'none',
    transition: 'border-color 150ms, box-shadow 150ms',
    boxSizing: 'border-box',
    fontFamily: "'Inter', -apple-system, BlinkMacSystemFont, sans-serif",
  }
}

function ShieldIcon() {
  return (
    <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="white" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" />
    </svg>
  )
}

// ── Controlled input with focus state ─────────────────────────────────────────

interface TextInputProps {
  id: string
  type?: string
  value: string
  onChange: (v: string) => void
  placeholder?: string
  autoComplete?: string
  autoFocus?: boolean
  hasError: boolean
}

function TextInput({ id, type = 'text', value, onChange, placeholder, autoComplete, autoFocus, hasError }: TextInputProps) {
  const [focused, setFocused] = useState(false)
  return (
    <input
      id={id}
      type={type}
      value={value}
      onChange={(e) => onChange(e.target.value)}
      onFocus={() => setFocused(true)}
      onBlur={() => setFocused(false)}
      placeholder={placeholder}
      autoComplete={autoComplete}
      autoFocus={autoFocus}
      style={inputStyle(hasError, focused)}
    />
  )
}

// ── Left panel shared component ───────────────────────────────────────────────

function LeftPanel({ title, subtitle }: { title: React.ReactNode; subtitle: string }) {
  return (
    <div
      className="signup-left-panel"
      style={{
        display: 'none',
        width: '48%',
        flexShrink: 0,
        position: 'relative',
        overflow: 'hidden',
        background: 'linear-gradient(160deg, #0e0720 0%, #130a28 55%, #0a0617 100%)',
      }}
    >
      {/* Dot grid */}
      <div
        aria-hidden="true"
        style={{
          position: 'absolute',
          inset: 0,
          backgroundImage: 'radial-gradient(circle, rgba(147,51,234,0.2) 1px, transparent 1px)',
          backgroundSize: '28px 28px',
          maskImage: 'radial-gradient(ellipse 80% 70% at 40% 50%, black 30%, transparent 100%)',
          WebkitMaskImage: 'radial-gradient(ellipse 80% 70% at 40% 50%, black 30%, transparent 100%)',
        }}
      />
      {/* Glows */}
      <div aria-hidden="true" style={{ position: 'absolute', top: '25%', left: '20%', width: 500, height: 500, borderRadius: '50%', background: 'radial-gradient(ellipse, rgba(147,51,234,0.2) 0%, transparent 65%)', pointerEvents: 'none' }} />
      <div aria-hidden="true" style={{ position: 'absolute', bottom: '5%', right: '-15%', width: 350, height: 350, borderRadius: '50%', background: 'radial-gradient(ellipse, rgba(59,130,246,0.08) 0%, transparent 65%)', pointerEvents: 'none' }} />

      <div style={{ position: 'relative', zIndex: 1, height: '100%', display: 'flex', flexDirection: 'column', justifyContent: 'space-between', padding: '40px 48px' }}>
        {/* Logo */}
        <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
          <div style={{ width: 34, height: 34, borderRadius: 10, background: 'linear-gradient(135deg, #9333ea, #6d28d9)', display: 'flex', alignItems: 'center', justifyContent: 'center', boxShadow: '0 0 20px rgba(147,51,234,0.4)' }}>
            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="white" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
              <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" />
            </svg>
          </div>
          <span style={{ fontSize: 14, fontWeight: 600, color: 'rgba(255,255,255,0.9)', letterSpacing: '-0.02em' }}>EUDI Verifier</span>
        </div>

        {/* Main copy */}
        <div>
          <div style={{ display: 'inline-flex', alignItems: 'center', gap: 6, padding: '4px 12px', borderRadius: 20, background: 'rgba(147,51,234,0.12)', border: '1px solid rgba(147,51,234,0.25)', marginBottom: 20 }}>
            <span style={{ width: 6, height: 6, borderRadius: '50%', background: '#a855f7', display: 'inline-block' }} />
            <span style={{ fontSize: 10, fontWeight: 700, color: '#c084fc', letterSpacing: '0.06em', textTransform: 'uppercase' }}>Free to start · No credit card</span>
          </div>

          <h1 style={{ margin: 0, fontSize: 34, fontWeight: 700, color: '#ffffff', letterSpacing: '-0.04em', lineHeight: 1.1, marginBottom: 14 }}>
            {title}
          </h1>
          <p style={{ margin: 0, fontSize: 14, color: 'rgba(255,255,255,0.42)', lineHeight: 1.7, maxWidth: 320 }}>
            {subtitle}
          </p>

          {/* Feature list */}
          <div style={{ marginTop: 36, display: 'flex', flexDirection: 'column', gap: 18 }}>
            {FEATURES.map((f) => (
              <div key={f.title} style={{ display: 'flex', gap: 14, alignItems: 'flex-start' }}>
                <div style={{ width: 34, height: 34, borderRadius: 9, background: 'rgba(147,51,234,0.1)', border: '1px solid rgba(147,51,234,0.2)', display: 'flex', alignItems: 'center', justifyContent: 'center', flexShrink: 0, fontSize: 15 }}>
                  {f.icon}
                </div>
                <div>
                  <div style={{ fontSize: 13, fontWeight: 600, color: 'rgba(255,255,255,0.85)', marginBottom: 2 }}>{f.title}</div>
                  <div style={{ fontSize: 12, color: 'rgba(255,255,255,0.35)', lineHeight: 1.5 }}>{f.desc}</div>
                </div>
              </div>
            ))}
          </div>
        </div>

        {/* Trust */}
        <div>
          <p style={{ fontSize: 10, color: 'rgba(255,255,255,0.22)', marginBottom: 12, textTransform: 'uppercase', letterSpacing: '0.08em' }}>Compliance & hosting</p>
          <div style={{ display: 'flex', flexWrap: 'wrap', gap: 8 }}>
            {['OVHcloud SecNumCloud', 'eIDAS 2.0', 'ISO 18013-5', 'RGPD Art. 17'].map((label) => (
              <span key={label} style={{ padding: '4px 10px', borderRadius: 6, background: 'rgba(255,255,255,0.04)', border: '1px solid rgba(255,255,255,0.08)', fontSize: 10, color: 'rgba(255,255,255,0.45)', fontWeight: 500 }}>
                {label}
              </span>
            ))}
          </div>
        </div>
      </div>
    </div>
  )
}

// ── Component ─────────────────────────────────────────────────────────────────

export default function SignupScreen() {
  const navigate = useNavigate()

  const [step, setStep] = useState<Step>('form')
  const [form, setForm] = useState<FormState>({ companyName: '', email: '', plan: 'growth' })
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({})
  const [submitting, setSubmitting] = useState(false)
  const [serverError, setServerError] = useState<string | null>(null)
  const [apiKey, setApiKey] = useState<string | null>(null)
  const [copied, setCopied] = useState(false)

  function validate(): boolean {
    const errors: FieldErrors = {}
    if (!form.companyName.trim()) errors.companyName = 'Company name is required.'
    if (!form.email.trim()) {
      errors.email = 'Email is required.'
    } else if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email.trim())) {
      errors.email = 'Enter a valid email address.'
    }
    setFieldErrors(errors)
    return Object.keys(errors).length === 0
  }

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault()
    if (!validate()) return
    setSubmitting(true)
    setServerError(null)
    try {
      const res = await fetch('/tenants/register', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ companyName: form.companyName.trim(), email: form.email.trim(), plan: form.plan }),
      })
      if (res.status === 409) {
        setServerError('This email is already registered. Sign in with your API key.')
        return
      }
      if (!res.ok) {
        const data = await res.json().catch(() => ({}))
        setServerError((data as { message?: string }).message ?? 'Registration failed. Please try again.')
        return
      }
      const data = await res.json() as { apiKey: string }
      setApiKey(data.apiKey)
      setStep('success')
    } catch {
      setServerError('Could not connect to the server. Please try again.')
    } finally {
      setSubmitting(false)
    }
  }

  function handleCopyAndEnter() {
    if (!apiKey) return
    navigator.clipboard.writeText(apiKey).catch(() => {})
    localStorage.setItem('eudi_api_key', apiKey)
    setCopied(true)
    setTimeout(() => navigate('/dashboard'), 800)
  }

  // ── Wrapper ─────────────────────────────────────────────────────────────────

  const pageWrapper = (leftPanel: React.ReactNode, rightContent: React.ReactNode) => (
    <div style={{ minHeight: '100vh', display: 'flex', fontFamily: "'Inter', -apple-system, BlinkMacSystemFont, sans-serif", background: '#05010f' }}>
      {leftPanel}
      <div style={{ flex: 1, display: 'flex', alignItems: 'center', justifyContent: 'center', padding: '40px 24px', position: 'relative', overflow: 'hidden' }}>
        <div aria-hidden="true" style={{ position: 'absolute', top: '40%', left: '50%', transform: 'translate(-50%, -50%)', width: 500, height: 500, borderRadius: '50%', background: 'radial-gradient(ellipse, rgba(147,51,234,0.1) 0%, transparent 65%)', pointerEvents: 'none' }} />
        <div style={{ width: '100%', maxWidth: 460, position: 'relative', zIndex: 1 }}>
          {rightContent}
        </div>
      </div>
      <style>{`
        @media (min-width: 900px) { .signup-left-panel { display: flex !important; } }
        input::placeholder { color: rgba(255,255,255,0.22); }
      `}</style>
    </div>
  )

  // ── Step: success ───────────────────────────────────────────────────────────

  if (step === 'success' && apiKey) {
    return pageWrapper(
      <LeftPanel
        title={<>Your account<br /><span style={{ color: '#a855f7' }}>is ready.</span></>}
        subtitle="Save your API key carefully — it's shown exactly once. We've also emailed it to you."
      />,
      <>
        {/* Header */}
        <div style={{ display: 'flex', flexDirection: 'column', alignItems: 'center', marginBottom: 32 }}>
          <div style={{ width: 52, height: 52, borderRadius: 16, background: 'linear-gradient(135deg, #059669 0%, #047857 100%)', boxShadow: '0 0 32px rgba(5,150,105,0.4)', display: 'flex', alignItems: 'center', justifyContent: 'center', marginBottom: 18 }}>
            <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="white" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
              <path d="M22 11.08V12a10 10 0 1 1-5.93-9.14" />
              <polyline points="22 4 12 14.01 9 11.01" />
            </svg>
          </div>
          <h2 style={{ margin: 0, fontSize: 22, fontWeight: 700, color: '#f9fafb', letterSpacing: '-0.03em' }}>Account created!</h2>
          <p style={{ margin: '6px 0 0', fontSize: 13, color: 'rgba(255,255,255,0.35)', textAlign: 'center' }}>
            Save your API key — shown only once
          </p>
        </div>

        <div style={{ background: 'rgba(255,255,255,0.03)', border: '1px solid rgba(255,255,255,0.08)', borderRadius: 20, padding: '28px' }}>
          {/* Key display */}
          <div style={{ marginBottom: 20 }}>
            <p style={labelStyle}>Your API Key</p>
            <div style={{ padding: '14px 16px', borderRadius: 12, background: 'rgba(147,51,234,0.06)', border: '1px solid rgba(147,51,234,0.22)' }}>
              <code style={{ display: 'block', color: '#c084fc', fontSize: 12, fontFamily: "'JetBrains Mono', 'Fira Code', monospace", wordBreak: 'break-all', lineHeight: 1.7 }}>
                {apiKey}
              </code>
            </div>
          </div>

          {/* Warning */}
          <div style={{ borderRadius: 12, border: '1px solid rgba(245,158,11,0.2)', background: 'rgba(245,158,11,0.04)', padding: '12px 16px', marginBottom: 20 }}>
            <p style={{ margin: 0, fontSize: 12, color: 'rgba(251,191,36,0.8)', lineHeight: 1.6 }}>
              This key won't be shown again. We've sent it to{' '}
              <strong style={{ color: 'rgba(251,191,36,0.95)' }}>{form.email}</strong>.
              Store it somewhere safe before continuing.
            </p>
          </div>

          {/* CTA */}
          <button
            onClick={handleCopyAndEnter}
            style={{ width: '100%', height: 46, borderRadius: 12, background: 'linear-gradient(135deg, #9333ea, #7c3aed)', boxShadow: '0 4px 24px rgba(147,51,234,0.35)', border: 'none', color: '#ffffff', fontSize: 14, fontWeight: 600, cursor: 'pointer', transition: 'all 150ms', letterSpacing: '-0.01em' }}
            onMouseEnter={(e) => { e.currentTarget.style.boxShadow = '0 6px 32px rgba(147,51,234,0.55)'; e.currentTarget.style.transform = 'translateY(-1px)' }}
            onMouseLeave={(e) => { e.currentTarget.style.boxShadow = '0 4px 24px rgba(147,51,234,0.35)'; e.currentTarget.style.transform = 'translateY(0)' }}
          >
            {copied ? '✓ Copied! Opening dashboard…' : 'Copy key & open dashboard →'}
          </button>
        </div>

        <p style={{ textAlign: 'center', fontSize: 11, color: 'rgba(255,255,255,0.2)', marginTop: 16, lineHeight: 1.6 }}>
          Your key is stored locally in your browser
        </p>
      </>
    )
  }

  // ── Step: form ──────────────────────────────────────────────────────────────

  return pageWrapper(
    <LeftPanel
      title={<>Start verifying EU<br /><span style={{ color: '#a855f7' }}>identities today.</span></>}
      subtitle="API-first eIDAS 2.0 credential verification for French banks and regulated entities. No per-seat pricing."
    />,
    <>
      {/* Mobile-only header */}
      <div style={{ display: 'flex', flexDirection: 'column', alignItems: 'center', marginBottom: 32 }}>
        <div style={{ width: 52, height: 52, borderRadius: 16, background: 'linear-gradient(135deg, #9333ea 0%, #6d28d9 100%)', boxShadow: '0 0 32px rgba(147,51,234,0.45)', display: 'flex', alignItems: 'center', justifyContent: 'center', marginBottom: 18 }}>
          <ShieldIcon />
        </div>
        <h2 style={{ margin: 0, fontSize: 22, fontWeight: 700, color: '#f9fafb', letterSpacing: '-0.03em' }}>Create your account</h2>
        <p style={{ margin: '6px 0 0', fontSize: 13, color: 'rgba(255,255,255,0.35)', textAlign: 'center' }}>
          eIDAS 2.0 credential verification, API-first
        </p>
      </div>

      <form onSubmit={handleSubmit} noValidate>
        <div style={{ background: 'rgba(255,255,255,0.03)', border: '1px solid rgba(255,255,255,0.08)', borderRadius: 20, padding: '28px', display: 'flex', flexDirection: 'column', gap: 18 }}>
          {/* Company name */}
          <div>
            <label htmlFor="company" style={labelStyle}>Company name</label>
            <TextInput
              id="company"
              value={form.companyName}
              onChange={(v) => { setForm((f) => ({ ...f, companyName: v })); if (fieldErrors.companyName) setFieldErrors((fe) => ({ ...fe, companyName: undefined })) }}
              placeholder="Acme Corp"
              autoComplete="organization"
              autoFocus
              hasError={!!fieldErrors.companyName}
            />
            {fieldErrors.companyName && <p style={{ margin: '5px 0 0', fontSize: 12, color: '#f87171' }}>{fieldErrors.companyName}</p>}
          </div>

          {/* Email */}
          <div>
            <label htmlFor="email" style={labelStyle}>Work email</label>
            <TextInput
              id="email"
              type="email"
              value={form.email}
              onChange={(v) => { setForm((f) => ({ ...f, email: v })); if (fieldErrors.email) setFieldErrors((fe) => ({ ...fe, email: undefined })) }}
              placeholder="you@company.com"
              autoComplete="email"
              hasError={!!fieldErrors.email}
            />
            {fieldErrors.email && <p style={{ margin: '5px 0 0', fontSize: 12, color: '#f87171' }}>{fieldErrors.email}</p>}
          </div>

          {/* Plan selector */}
          <div>
            <p style={labelStyle}>Plan</p>
            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr 1fr', gap: 10 }}>
              {PLANS.map((plan) => {
                const selected = form.plan === plan.id
                return (
                  <button
                    key={plan.id}
                    type="button"
                    onClick={() => setForm((f) => ({ ...f, plan: plan.id }))}
                    style={{
                      position: 'relative',
                      display: 'flex',
                      flexDirection: 'column',
                      alignItems: 'flex-start',
                      padding: '12px 10px',
                      borderRadius: 12,
                      border: selected ? '1px solid rgba(147,51,234,0.55)' : '1px solid rgba(255,255,255,0.08)',
                      background: selected ? 'rgba(147,51,234,0.08)' : 'rgba(255,255,255,0.02)',
                      boxShadow: selected ? '0 0 32px rgba(147,51,234,0.14)' : 'none',
                      cursor: 'pointer',
                      textAlign: 'left',
                      transition: 'all 150ms',
                    }}
                  >
                    {/* Recommended badge */}
                    {plan.highlight && (
                      <span style={{ position: 'absolute', top: -10, left: '50%', transform: 'translateX(-50%)', fontSize: 8, fontWeight: 700, background: 'linear-gradient(135deg, #9333ea, #7c3aed)', color: '#ffffff', padding: '2px 8px', borderRadius: 20, whiteSpace: 'nowrap', letterSpacing: '0.05em', textTransform: 'uppercase' }}>
                        Recommended
                      </span>
                    )}
                    <span style={{ fontSize: 11, fontWeight: 600, color: 'rgba(255,255,255,0.85)' }}>{plan.name}</span>
                    <span style={{ fontSize: 16, fontWeight: 700, color: '#f9fafb', marginTop: 4 }}>
                      {plan.price}
                      <span style={{ fontSize: 10, fontWeight: 400, color: 'rgba(255,255,255,0.3)' }}>/mo</span>
                    </span>
                    <span style={{ fontSize: 10, color: 'rgba(255,255,255,0.38)', marginTop: 5, lineHeight: 1.4 }}>{plan.quota}</span>
                    <span style={{ fontSize: 9, color: 'rgba(255,255,255,0.22)', marginTop: 2 }}>{plan.overage}</span>
                    {selected && (
                      <span style={{ position: 'absolute', top: 8, right: 8, width: 16, height: 16, borderRadius: '50%', background: 'linear-gradient(135deg, #9333ea, #7c3aed)', display: 'flex', alignItems: 'center', justifyContent: 'center' }}>
                        <svg width="9" height="9" viewBox="0 0 12 12" fill="none" stroke="white" strokeWidth="2.5"><polyline points="2 6 5 9 10 3" /></svg>
                      </span>
                    )}
                  </button>
                )
              })}
            </div>
          </div>

          {/* Server error */}
          {serverError && (
            <div style={{ borderRadius: 10, border: '1px solid rgba(239,68,68,0.22)', background: 'rgba(239,68,68,0.05)', padding: '10px 14px' }}>
              <p style={{ margin: 0, fontSize: 12, color: '#f87171' }}>{serverError}</p>
            </div>
          )}

          {/* Submit */}
          <button
            type="submit"
            disabled={submitting}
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
              cursor: submitting ? 'not-allowed' : 'pointer',
              opacity: submitting ? 0.55 : 1,
              transition: 'all 150ms',
              letterSpacing: '-0.01em',
            }}
            onMouseEnter={(e) => { if (!submitting) { e.currentTarget.style.boxShadow = '0 6px 32px rgba(147,51,234,0.55)'; e.currentTarget.style.transform = 'translateY(-1px)' } }}
            onMouseLeave={(e) => { if (!submitting) { e.currentTarget.style.boxShadow = '0 4px 24px rgba(147,51,234,0.35)'; e.currentTarget.style.transform = 'translateY(0)' } }}
          >
            {submitting ? 'Creating account…' : 'Create account →'}
          </button>
        </div>
      </form>

      <p style={{ textAlign: 'center', fontSize: 12, color: 'rgba(255,255,255,0.28)', marginTop: 20 }}>
        Already have an account?{' '}
        <Link to="/login" style={{ color: '#a855f7', textDecoration: 'none', fontWeight: 500 }} onMouseEnter={(e) => (e.currentTarget.style.color = '#c084fc')} onMouseLeave={(e) => (e.currentTarget.style.color = '#a855f7')}>
          Sign in
        </Link>
      </p>

      <p style={{ textAlign: 'center', fontSize: 11, color: 'rgba(255,255,255,0.16)', marginTop: 10, lineHeight: 1.6 }}>
        By creating an account you agree to our Terms of Service and Privacy Policy.
      </p>
    </>
  )
}
