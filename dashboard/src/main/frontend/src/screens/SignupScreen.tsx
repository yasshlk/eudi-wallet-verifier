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

// ── Component ─────────────────────────────────────────────────────────────────

export default function SignupScreen() {
  const navigate = useNavigate()

  const [step, setStep] = useState<Step>('form')
  const [form, setForm] = useState<FormState>({
    companyName: '',
    email: '',
    plan: 'starter',
  })
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({})
  const [submitting, setSubmitting] = useState(false)
  const [serverError, setServerError] = useState<string | null>(null)
  const [apiKey, setApiKey] = useState<string | null>(null)
  const [copied, setCopied] = useState(false)

  // ── Validation ──────────────────────────────────────────────────────────────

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

  // ── Submit ──────────────────────────────────────────────────────────────────

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault()
    if (!validate()) return

    setSubmitting(true)
    setServerError(null)

    try {
      const res = await fetch('/tenants/register', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          companyName: form.companyName.trim(),
          email: form.email.trim(),
          plan: form.plan,
        }),
      })

      if (res.status === 409) {
        setServerError('This email address is already registered. Sign in with your API key.')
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

  // ── Copy & go ───────────────────────────────────────────────────────────────

  function handleCopyAndEnter() {
    if (!apiKey) return
    navigator.clipboard.writeText(apiKey).catch(() => {})
    localStorage.setItem('eudi_api_key', apiKey)
    setCopied(true)
    setTimeout(() => navigate('/dashboard'), 800)
  }

  // ── Step: success ───────────────────────────────────────────────────────────

  if (step === 'success' && apiKey) {
    return (
      <div className="min-h-screen bg-[#0a0e1a] flex items-center justify-center px-4">
        <div className="w-full max-w-md">
          <div className="flex flex-col items-center mb-8">
            <div className="w-12 h-12 rounded-xl bg-emerald-900/40 border border-emerald-700/40 flex items-center justify-center mb-4">
              <svg width="22" height="22" viewBox="0 0 24 24" fill="none"
                stroke="#10b981" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
                <path d="M22 11.08V12a10 10 0 1 1-5.93-9.14" />
                <polyline points="22 4 12 14.01 9 11.01" />
              </svg>
            </div>
            <h1 className="text-lg font-semibold text-white tracking-tight">Account created</h1>
            <p className="text-sm text-white/40 mt-1">Save your API key — shown only once</p>
          </div>

          <div className="bg-white/[0.04] border border-white/10 rounded-2xl p-6 backdrop-blur-sm space-y-5">
            {/* Key display */}
            <div>
              <p className="text-xs font-medium text-white/50 uppercase tracking-widest mb-2">
                Your API Key
              </p>
              <div className="flex items-center gap-2">
                <code className="flex-1 px-3 py-2.5 rounded-lg bg-white/[0.06] border border-white/10
                  text-emerald-400 text-xs font-mono break-all leading-relaxed">
                  {apiKey}
                </code>
              </div>
            </div>

            {/* Info box */}
            <div className="rounded-lg border border-amber-500/20 bg-amber-500/5 px-4 py-3">
              <p className="text-xs text-amber-300/80 leading-relaxed">
                This key won't be shown again. We've also sent it to <strong>{form.email}</strong>.
                Store it somewhere safe before continuing.
              </p>
            </div>

            {/* CTA */}
            <button
              onClick={handleCopyAndEnter}
              className="w-full h-10 rounded-lg bg-emerald-600 hover:bg-emerald-500 active:bg-emerald-700
                text-white text-sm font-semibold transition-colors"
            >
              {copied ? 'Copied! Opening dashboard…' : 'Copy key & open dashboard'}
            </button>
          </div>

          <p className="text-center text-xs text-white/25 mt-4 leading-relaxed">
            Your key is stored locally in your browser
          </p>
        </div>
      </div>
    )
  }

  // ── Step: form ──────────────────────────────────────────────────────────────

  return (
    <div className="min-h-screen bg-[#0a0e1a] flex items-center justify-center px-4 py-12">
      <div className="w-full max-w-lg">
        {/* Header */}
        <div className="flex flex-col items-center mb-8">
          <div className="w-12 h-12 rounded-xl bg-emerald-900/40 border border-emerald-700/40 flex items-center justify-center mb-4">
            <svg width="22" height="22" viewBox="0 0 24 24" fill="none"
              stroke="#10b981" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
              <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" />
            </svg>
          </div>
          <h1 className="text-lg font-semibold text-white tracking-tight">Create your account</h1>
          <p className="text-sm text-white/40 mt-1">eIDAS 2.0 credential verification, API-first</p>
        </div>

        <form onSubmit={handleSubmit} noValidate>
          <div className="bg-white/[0.04] border border-white/10 rounded-2xl p-6 backdrop-blur-sm space-y-5">

            {/* Company name */}
            <div>
              <label htmlFor="company" className="block text-xs font-medium text-white/50 uppercase tracking-widest mb-2">
                Company name
              </label>
              <input
                id="company"
                type="text"
                value={form.companyName}
                onChange={(e) => {
                  setForm((f) => ({ ...f, companyName: e.target.value }))
                  if (fieldErrors.companyName) setFieldErrors((fe) => ({ ...fe, companyName: undefined }))
                }}
                placeholder="Acme Corp"
                autoComplete="organization"
                autoFocus
                className={`w-full h-10 px-3.5 rounded-lg bg-white/[0.06] border text-white text-sm
                  placeholder:text-white/20 focus:outline-none focus:ring-1 transition-colors ${
                  fieldErrors.companyName
                    ? 'border-red-500/50 focus:border-red-400 focus:ring-red-400/20'
                    : 'border-white/10 focus:border-emerald-500/60 focus:ring-emerald-500/20'
                }`}
              />
              {fieldErrors.companyName && (
                <p className="mt-1.5 text-xs text-red-400">{fieldErrors.companyName}</p>
              )}
            </div>

            {/* Email */}
            <div>
              <label htmlFor="email" className="block text-xs font-medium text-white/50 uppercase tracking-widest mb-2">
                Work email
              </label>
              <input
                id="email"
                type="email"
                value={form.email}
                onChange={(e) => {
                  setForm((f) => ({ ...f, email: e.target.value }))
                  if (fieldErrors.email) setFieldErrors((fe) => ({ ...fe, email: undefined }))
                }}
                placeholder="you@company.com"
                autoComplete="email"
                className={`w-full h-10 px-3.5 rounded-lg bg-white/[0.06] border text-white text-sm
                  placeholder:text-white/20 focus:outline-none focus:ring-1 transition-colors ${
                  fieldErrors.email
                    ? 'border-red-500/50 focus:border-red-400 focus:ring-red-400/20'
                    : 'border-white/10 focus:border-emerald-500/60 focus:ring-emerald-500/20'
                }`}
              />
              {fieldErrors.email && (
                <p className="mt-1.5 text-xs text-red-400">{fieldErrors.email}</p>
              )}
            </div>

            {/* Plan selector */}
            <div>
              <p className="text-xs font-medium text-white/50 uppercase tracking-widest mb-3">Plan</p>
              <div className="grid grid-cols-3 gap-2">
                {PLANS.map((plan) => (
                  <button
                    key={plan.id}
                    type="button"
                    onClick={() => setForm((f) => ({ ...f, plan: plan.id }))}
                    className={`relative flex flex-col items-start p-3 rounded-xl border text-left transition-colors ${
                      form.plan === plan.id
                        ? 'border-emerald-500/60 bg-emerald-500/10'
                        : 'border-white/10 bg-white/[0.03] hover:bg-white/[0.06]'
                    }`}
                  >
                    {plan.highlight && (
                      <span className="absolute -top-2.5 left-1/2 -translate-x-1/2 text-[10px] font-semibold
                        bg-emerald-600 text-white px-2 py-0.5 rounded-full whitespace-nowrap">
                        Popular
                      </span>
                    )}
                    <span className="text-xs font-semibold text-white">{plan.name}</span>
                    <span className="text-base font-bold text-white mt-1">{plan.price}<span className="text-xs font-normal text-white/40">/mo</span></span>
                    <span className="text-[11px] text-white/40 mt-1 leading-tight">{plan.quota}</span>
                    <span className="text-[10px] text-white/25 mt-0.5">{plan.overage}</span>
                    {form.plan === plan.id && (
                      <span className="absolute top-2 right-2 w-4 h-4 rounded-full bg-emerald-500 flex items-center justify-center">
                        <svg width="10" height="10" viewBox="0 0 12 12" fill="none" stroke="white" strokeWidth="2">
                          <polyline points="2 6 5 9 10 3" />
                        </svg>
                      </span>
                    )}
                  </button>
                ))}
              </div>
            </div>

            {/* Server error */}
            {serverError && (
              <div className="rounded-lg border border-red-500/20 bg-red-500/5 px-4 py-3">
                <p className="text-xs text-red-400">{serverError}</p>
              </div>
            )}

            {/* Submit */}
            <button
              type="submit"
              disabled={submitting}
              className="w-full h-10 rounded-lg bg-emerald-600 hover:bg-emerald-500 active:bg-emerald-700
                disabled:opacity-50 disabled:cursor-not-allowed text-white text-sm font-semibold transition-colors"
            >
              {submitting ? 'Creating account…' : 'Create account'}
            </button>
          </div>
        </form>

        {/* Sign in link */}
        <p className="text-center text-xs text-white/30 mt-4">
          Already have an account?{' '}
          <Link to="/login" className="text-emerald-400 hover:text-emerald-300 transition-colors">
            Sign in
          </Link>
        </p>

        {/* Legal */}
        <p className="text-center text-xs text-white/20 mt-3 leading-relaxed">
          By creating an account you agree to our Terms of Service and Privacy Policy.
        </p>
      </div>
    </div>
  )
}
