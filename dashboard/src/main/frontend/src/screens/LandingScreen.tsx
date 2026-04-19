import { Link } from 'react-router-dom'

// ── Icons ─────────────────────────────────────────────────────────────────────

function ShieldIcon() {
  return (
    <svg width="20" height="20" viewBox="0 0 24 24" fill="none"
      stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round">
      <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" />
    </svg>
  )
}

function ZapIcon() {
  return (
    <svg width="20" height="20" viewBox="0 0 24 24" fill="none"
      stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round">
      <polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2" />
    </svg>
  )
}

function LockIcon() {
  return (
    <svg width="20" height="20" viewBox="0 0 24 24" fill="none"
      stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round">
      <rect x="3" y="11" width="18" height="11" rx="2" ry="2" />
      <path d="M7 11V7a5 5 0 0 1 10 0v4" />
    </svg>
  )
}

function KeyIcon() {
  return (
    <svg width="20" height="20" viewBox="0 0 24 24" fill="none"
      stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round">
      <path d="M21 2l-2 2m-7.61 7.61a5.5 5.5 0 1 1-7.778 7.778 5.5 5.5 0 0 1 7.777-7.777zm0 0L15.5 7.5m0 0l3 3L22 7l-3-3m-3.5 3.5L19 4" />
    </svg>
  )
}

function CheckIcon() {
  return (
    <svg width="16" height="16" viewBox="0 0 24 24" fill="none"
      stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
      <polyline points="20 6 9 17 4 12" />
    </svg>
  )
}

function GlobeIcon() {
  return (
    <svg width="20" height="20" viewBox="0 0 24 24" fill="none"
      stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round">
      <circle cx="12" cy="12" r="10" />
      <line x1="2" y1="12" x2="22" y2="12" />
      <path d="M12 2a15.3 15.3 0 0 1 4 10 15.3 15.3 0 0 1-4 10 15.3 15.3 0 0 1-4-10 15.3 15.3 0 0 1 4-10z" />
    </svg>
  )
}

// ── Data ──────────────────────────────────────────────────────────────────────

const FEATURES = [
  {
    icon: <ShieldIcon />,
    title: 'eIDAS 2.0 compliant',
    description: 'Full support for OpenID4VP, SD-JWT VC, and ISO 18013-5 mDoc — the three credential formats required by the EU ARF.',
  },
  {
    icon: <ZapIcon />,
    title: 'Verify in under 200ms',
    description: 'Cryptographic verification with trust list caching. p95 under 200ms even under sustained load.',
  },
  {
    icon: <LockIcon />,
    title: 'Multi-tenant isolation',
    description: 'Row-level security at the database layer. Each tenant\'s data is physically isolated — not just filtered.',
  },
  {
    icon: <KeyIcon />,
    title: 'API-first',
    description: 'One POST request to start a verification session. Webhooks for async results. SDKs for Node, Python, and Java.',
  },
  {
    icon: <GlobeIcon />,
    title: 'Sovereign infrastructure',
    description: 'Hosted in France on OVHcloud. Your data never leaves the EU. RGPD-native by design.',
  },
  {
    icon: <ShieldIcon />,
    title: 'Built for regulated sectors',
    description: 'Designed for French banks and regulated entities. DORA-ready audit logs. ACPR export on demand.',
  },
]

const STEPS = [
  {
    number: '01',
    title: 'Get your API key',
    description: 'Create an account in 30 seconds. No credit card required to start.',
  },
  {
    number: '02',
    title: 'Initiate a session',
    description: 'POST to /v1/verify/sessions with the credential type and your webhook URL.',
  },
  {
    number: '03',
    title: 'Receive the result',
    description: 'We verify the credential cryptographically and send the result to your webhook.',
  },
]

const PLANS = [
  {
    name: 'Starter',
    price: '€149',
    quota: '1,000 verifications/mo',
    overage: '€0.20 / extra',
    features: ['OpenID4VP', 'SD-JWT VC', 'API access', 'Dashboard', 'Email support'],
    highlight: false,
    cta: 'Start free trial',
  },
  {
    name: 'Growth',
    price: '€499',
    quota: '10,000 verifications/mo',
    overage: '€0.10 / extra',
    features: ['Everything in Starter', 'mDoc / ISO 18013-5', 'Webhooks', 'Sandbox mode', 'Priority support'],
    highlight: true,
    cta: 'Get started',
  },
  {
    name: 'Scale',
    price: '€1,499',
    quota: '100,000 verifications/mo',
    overage: '€0.05 / extra',
    features: ['Everything in Growth', 'ACPR audit export', 'SLA 99.9%', 'Dedicated support', 'Sovereign add-on available'],
    highlight: false,
    cta: 'Contact us',
  },
]

// ── Component ─────────────────────────────────────────────────────────────────

export default function LandingScreen() {
  return (
    <div className="min-h-screen bg-[#0a0e1a] text-white">

      {/* ── Nav ─────────────────────────────────────────────────────────── */}
      <nav className="fixed top-0 inset-x-0 z-50 border-b border-white/[0.06] bg-[#0a0e1a]/80 backdrop-blur-md">
        <div className="max-w-6xl mx-auto px-6 h-14 flex items-center justify-between">
          {/* Logo */}
          <div className="flex items-center gap-2.5">
            <div className="w-7 h-7 rounded-lg bg-emerald-900/40 border border-emerald-700/40 flex items-center justify-center">
              <svg width="14" height="14" viewBox="0 0 24 24" fill="none"
                stroke="#10b981" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" />
              </svg>
            </div>
            <span className="text-sm font-semibold tracking-tight">EUDI Verifier</span>
          </div>

          {/* Links */}
          <div className="hidden md:flex items-center gap-6 text-sm text-white/50">
            <a href="#features" className="hover:text-white transition-colors">Features</a>
            <a href="#how-it-works" className="hover:text-white transition-colors">How it works</a>
            <a href="#pricing" className="hover:text-white transition-colors">Pricing</a>
            <a href="/docs/developer-guide.html" className="hover:text-white transition-colors">Docs</a>
          </div>

          {/* Auth */}
          <div className="flex items-center gap-3">
            <Link to="/login"
              className="text-sm text-white/60 hover:text-white transition-colors">
              Sign in
            </Link>
            <Link to="/signup"
              className="h-8 px-4 rounded-lg bg-emerald-600 hover:bg-emerald-500 text-white text-sm font-semibold transition-colors flex items-center">
              Get started
            </Link>
          </div>
        </div>
      </nav>

      {/* ── Hero ────────────────────────────────────────────────────────── */}
      <section className="pt-32 pb-12 px-6">
        <div className="max-w-4xl mx-auto text-center">
          {/* Badge */}
          <div className="inline-flex items-center gap-2 px-3 py-1.5 rounded-full border border-emerald-500/20 bg-emerald-500/5 text-emerald-400 text-xs font-medium mb-8">
            <span className="w-1.5 h-1.5 rounded-full bg-emerald-400 animate-pulse" />
            eIDAS 2.0 — EU Digital Identity Wallet compliant
          </div>

          <h1 className="text-4xl sm:text-5xl lg:text-6xl font-bold tracking-tight leading-[1.1] mb-6">
            Verify EU digital credentials{' '}
            <span className="text-emerald-400">in one API call</span>
          </h1>

          <p className="text-lg text-white/50 max-w-2xl mx-auto leading-relaxed mb-10">
            eIDAS 2.0 credential verification for French banks and regulated entities.
            OpenID4VP, SD-JWT VC, and mDoc — production-ready, RGPD-native, hosted in France.
          </p>

          <div className="flex flex-col sm:flex-row items-center justify-center gap-3">
            <Link to="/signup"
              className="h-11 px-6 rounded-xl bg-emerald-600 hover:bg-emerald-500 text-white font-semibold transition-colors flex items-center gap-2">
              Start free trial
              <svg width="16" height="16" viewBox="0 0 24 24" fill="none"
                stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <line x1="5" y1="12" x2="19" y2="12" />
                <polyline points="12 5 19 12 12 19" />
              </svg>
            </Link>
            <a href="/docs/developer-guide.html"
              className="h-11 px-6 rounded-xl border border-white/10 hover:border-white/20 text-white/70 hover:text-white font-semibold transition-colors flex items-center gap-2">
              Read the docs
            </a>
          </div>

          {/* Social proof */}
          <p className="mt-8 text-xs text-white/25">
            No credit card required · EU data residency · RGPD compliant
          </p>
        </div>

        {/* Code snippet */}
        <div className="max-w-2xl mx-auto mt-16">
          <div className="rounded-2xl border border-white/10 bg-white/[0.03] overflow-hidden">
            <div className="flex items-center gap-1.5 px-4 py-3 border-b border-white/[0.06]">
              <span className="w-3 h-3 rounded-full bg-white/10" />
              <span className="w-3 h-3 rounded-full bg-white/10" />
              <span className="w-3 h-3 rounded-full bg-white/10" />
              <span className="ml-2 text-xs text-white/30">Verify a credential</span>
            </div>
            <pre className="px-5 py-4 text-sm font-mono overflow-x-auto text-left leading-relaxed">
              <span className="text-white/30">{'# Start a verification session\n'}</span>
              <span className="text-emerald-400">{'curl '}</span>
              <span className="text-white/70">{'-X POST https://api.eudi-verifier.eu/v1/verify/sessions \\\n'}</span>
              <span className="text-emerald-400">{'  -H '}</span>
              <span className="text-amber-300">{'"X-API-Key: sk_live_…" \\\n'}</span>
              <span className="text-emerald-400">{'  -d '}</span>
              <span className="text-amber-300">{"'{"}</span>
              <span className="text-white/60">{'"credentialType"'}</span>
              <span className="text-amber-300">{':'}</span>
              <span className="text-white/60">{'"sd_jwt_vc"'}</span>
              <span className="text-amber-300">{',\n      '}</span>
              <span className="text-white/60">{'"webhookUrl"'}</span>
              <span className="text-amber-300">{':'}</span>
              <span className="text-white/60">{'"https://your-app.com/webhook"'}</span>
              <span className="text-amber-300">{"}'"}
              </span>
            </pre>
          </div>
        </div>
      </section>

      {/* ── How it works ────────────────────────────────────────────────── */}
      <section id="how-it-works" className="pt-8 pb-24 px-6 border-t border-white/[0.06] scroll-mt-14">
        <div className="max-w-5xl mx-auto">
          <div className="text-center mb-16">
            <p className="text-xs font-semibold text-emerald-400 uppercase tracking-widest mb-3">How it works</p>
            <h2 className="text-3xl font-bold tracking-tight">Three steps to production</h2>
          </div>

          <div className="grid md:grid-cols-3 gap-8">
            {STEPS.map((step) => (
              <div key={step.number} className="relative">
                <div className="text-5xl font-bold text-white/[0.06] mb-4 font-mono">{step.number}</div>
                <h3 className="text-base font-semibold text-white mb-2">{step.title}</h3>
                <p className="text-sm text-white/50 leading-relaxed">{step.description}</p>
              </div>
            ))}
          </div>
        </div>
      </section>

      {/* ── Features ────────────────────────────────────────────────────── */}
      <section id="features" className="py-24 px-6 border-t border-white/[0.06] scroll-mt-14">
        <div className="max-w-5xl mx-auto">
          <div className="text-center mb-16">
            <p className="text-xs font-semibold text-emerald-400 uppercase tracking-widest mb-3">Features</p>
            <h2 className="text-3xl font-bold tracking-tight">Built for regulated sectors</h2>
            <p className="text-white/50 mt-3 max-w-xl mx-auto text-sm leading-relaxed">
              Not a generic identity tool. Every decision made for French banks, fintechs, and regulated entities.
            </p>
          </div>

          <div className="grid sm:grid-cols-2 lg:grid-cols-3 gap-6">
            {FEATURES.map((feature) => (
              <div key={feature.title}
                className="p-5 rounded-2xl border border-white/[0.07] bg-white/[0.02] hover:bg-white/[0.04] transition-colors">
                <div className="w-9 h-9 rounded-xl bg-emerald-900/30 border border-emerald-700/30 flex items-center justify-center text-emerald-400 mb-4">
                  {feature.icon}
                </div>
                <h3 className="text-sm font-semibold text-white mb-1.5">{feature.title}</h3>
                <p className="text-xs text-white/45 leading-relaxed">{feature.description}</p>
              </div>
            ))}
          </div>
        </div>
      </section>

      {/* ── Pricing ─────────────────────────────────────────────────────── */}
      <section id="pricing" className="py-24 px-6 border-t border-white/[0.06] scroll-mt-14">
        <div className="max-w-5xl mx-auto">
          <div className="text-center mb-16">
            <p className="text-xs font-semibold text-emerald-400 uppercase tracking-widest mb-3">Pricing</p>
            <h2 className="text-3xl font-bold tracking-tight">Simple, usage-based pricing</h2>
            <p className="text-white/50 mt-3 text-sm">Pay for what you verify. Overage billed per call, not per seat.</p>
          </div>

          <div className="grid md:grid-cols-3 gap-6">
            {PLANS.map((plan) => (
              <div key={plan.name}
                className={`relative flex flex-col rounded-2xl border p-6 ${
                  plan.highlight
                    ? 'border-emerald-500/40 bg-emerald-500/[0.07]'
                    : 'border-white/[0.07] bg-white/[0.02]'
                }`}>
                {plan.highlight && (
                  <div className="absolute -top-3.5 left-1/2 -translate-x-1/2">
                    <span className="text-[11px] font-semibold bg-emerald-600 text-white px-3 py-1 rounded-full">
                      Most popular
                    </span>
                  </div>
                )}

                <div className="mb-5">
                  <p className="text-sm font-semibold text-white/70 mb-1">{plan.name}</p>
                  <p className="text-3xl font-bold text-white">
                    {plan.price}
                    <span className="text-sm font-normal text-white/40">/mo</span>
                  </p>
                  <p className="text-xs text-white/40 mt-1">{plan.quota}</p>
                  <p className="text-xs text-white/30 mt-0.5">{plan.overage}</p>
                </div>

                <ul className="space-y-2.5 flex-1 mb-6">
                  {plan.features.map((f) => (
                    <li key={f} className="flex items-start gap-2 text-xs text-white/60">
                      <span className="mt-0.5 text-emerald-400 flex-shrink-0"><CheckIcon /></span>
                      {f}
                    </li>
                  ))}
                </ul>

                <Link to="/signup"
                  className={`h-9 rounded-lg text-sm font-semibold transition-colors flex items-center justify-center ${
                    plan.highlight
                      ? 'bg-emerald-600 hover:bg-emerald-500 text-white'
                      : 'border border-white/10 hover:border-white/20 text-white/70 hover:text-white'
                  }`}>
                  {plan.cta}
                </Link>
              </div>
            ))}
          </div>

          {/* Enterprise note */}
          <div className="mt-8 text-center">
            <p className="text-sm text-white/40">
              Need 100k+ verifications or OVHcloud sovereign hosting?{' '}
              <a href="mailto:contact@eudi-verifier.eu" className="text-emerald-400 hover:text-emerald-300 transition-colors">
                Talk to us
              </a>
            </p>
          </div>
        </div>
      </section>

      {/* ── CTA ─────────────────────────────────────────────────────────── */}
      <section className="py-24 px-6 border-t border-white/[0.06]">
        <div className="max-w-2xl mx-auto text-center">
          <h2 className="text-3xl font-bold tracking-tight mb-4">
            Ready to verify your first credential?
          </h2>
          <p className="text-white/50 text-sm mb-8 leading-relaxed">
            Create an account in 30 seconds. Your first 100 verifications are free.
          </p>
          <Link to="/signup"
            className="inline-flex h-11 px-8 rounded-xl bg-emerald-600 hover:bg-emerald-500 text-white font-semibold transition-colors items-center gap-2">
            Get started free
            <svg width="16" height="16" viewBox="0 0 24 24" fill="none"
              stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
              <line x1="5" y1="12" x2="19" y2="12" />
              <polyline points="12 5 19 12 12 19" />
            </svg>
          </Link>
        </div>
      </section>

      {/* ── Footer ──────────────────────────────────────────────────────── */}
      <footer className="border-t border-white/[0.06] py-10 px-6">
        <div className="max-w-6xl mx-auto flex flex-col sm:flex-row items-center justify-between gap-4">
          <div className="flex items-center gap-2">
            <div className="w-6 h-6 rounded-md bg-emerald-900/40 border border-emerald-700/40 flex items-center justify-center">
              <svg width="11" height="11" viewBox="0 0 24 24" fill="none"
                stroke="#10b981" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" />
              </svg>
            </div>
            <span className="text-xs text-white/40">EUDI Verifier — Hosted in France</span>
          </div>
          <div className="flex items-center gap-5 text-xs text-white/30">
            <a href="/docs/developer-guide.html" className="hover:text-white/60 transition-colors">Docs</a>
            <a href="mailto:contact@eudi-verifier.eu" className="hover:text-white/60 transition-colors">Contact</a>
            <span>© 2026</span>
          </div>
        </div>
      </footer>

    </div>
  )
}
