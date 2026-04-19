import { Link } from 'react-router-dom'

// ── Tiny inline SVG icons ──────────────────────────────────────────────────────
const Icon = {
  shield: (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round">
      <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/>
    </svg>
  ),
  zap: (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round">
      <polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"/>
    </svg>
  ),
  lock: (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round">
      <rect x="3" y="11" width="18" height="11" rx="2"/><path d="M7 11V7a5 5 0 0 1 10 0v4"/>
    </svg>
  ),
  globe: (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round">
      <circle cx="12" cy="12" r="10"/><line x1="2" y1="12" x2="22" y2="12"/>
      <path d="M12 2a15.3 15.3 0 0 1 4 10 15.3 15.3 0 0 1-4 10 15.3 15.3 0 0 1-4-10 15.3 15.3 0 0 1 4-10z"/>
    </svg>
  ),
  key: (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round">
      <path d="M21 2l-2 2m-7.61 7.61a5.5 5.5 0 1 1-7.778 7.778 5.5 5.5 0 0 1 7.777-7.777zm0 0L15.5 7.5m0 0l3 3L22 7l-3-3m-3.5 3.5L19 4"/>
    </svg>
  ),
  check: (
    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
      <polyline points="20 6 9 17 4 12"/>
    </svg>
  ),
  arrow: (
    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
      <line x1="5" y1="12" x2="19" y2="12"/><polyline points="12 5 19 12 12 19"/>
    </svg>
  ),
  layers: (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round">
      <polygon points="12 2 2 7 12 12 22 7 12 2"/><polyline points="2 17 12 22 22 17"/><polyline points="2 12 12 17 22 12"/>
    </svg>
  ),
}

const PLANS = [
  { name: 'Starter', price: '149', quota: '1,000', overage: '0.20', features: ['OpenID4VP + SD-JWT VC', 'Dashboard access', 'Webhook delivery', 'Email support'], highlight: false },
  { name: 'Growth', price: '499', quota: '10,000', overage: '0.10', features: ['Everything in Starter', 'mDoc / ISO 18013-5', 'Sandbox environment', 'Priority support'], highlight: true },
  { name: 'Scale', price: '1,499', quota: '100,000', overage: '0.05', features: ['Everything in Growth', 'ACPR audit export', 'SLA 99.9%', 'Dedicated support'], highlight: false },
]

export default function LandingScreen() {
  return (
    <div className="min-h-screen bg-[#060912] text-white overflow-x-hidden">

      {/* ── Dot grid background ──────────────────────────────────────────── */}
      <div className="fixed inset-0 pointer-events-none" style={{
        backgroundImage: 'radial-gradient(circle, rgba(255,255,255,0.04) 1px, transparent 1px)',
        backgroundSize: '32px 32px',
      }}/>

      {/* ── Glow blobs ──────────────────────────────────────────────────── */}
      <div className="fixed top-[-200px] left-1/2 -translate-x-1/2 w-[800px] h-[500px] rounded-full pointer-events-none"
        style={{ background: 'radial-gradient(ellipse, rgba(16,185,129,0.08) 0%, transparent 70%)' }}/>
      <div className="fixed top-[40%] right-[-100px] w-[400px] h-[400px] rounded-full pointer-events-none"
        style={{ background: 'radial-gradient(ellipse, rgba(16,185,129,0.04) 0%, transparent 70%)' }}/>

      {/* ── Nav ─────────────────────────────────────────────────────────── */}
      <nav className="fixed top-0 inset-x-0 z-50 h-14 flex items-center"
        style={{ background: 'rgba(6,9,18,0.8)', backdropFilter: 'blur(16px)', borderBottom: '1px solid rgba(255,255,255,0.06)' }}>
        <div className="max-w-7xl mx-auto w-full px-6 flex items-center justify-between">
          <div className="flex items-center gap-2.5">
            <div className="w-7 h-7 rounded-lg flex items-center justify-center"
              style={{ background: 'rgba(16,185,129,0.15)', border: '1px solid rgba(16,185,129,0.3)' }}>
              <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="#10b981" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/>
              </svg>
            </div>
            <span className="text-sm font-semibold text-white/90 tracking-tight">EUDI Verifier</span>
          </div>

          <div className="hidden md:flex items-center gap-8 text-sm text-white/40">
            <a href="#features" className="hover:text-white/80 transition-colors">Features</a>
            <a href="#how-it-works" className="hover:text-white/80 transition-colors">How it works</a>
            <a href="#pricing" className="hover:text-white/80 transition-colors">Pricing</a>
            <a href="/docs/developer-guide.html" className="hover:text-white/80 transition-colors">Docs</a>
          </div>

          <div className="flex items-center gap-3">
            <Link to="/login" className="text-sm text-white/40 hover:text-white/80 transition-colors">Sign in</Link>
            <Link to="/signup"
              className="h-8 px-4 rounded-lg text-sm font-semibold text-white flex items-center gap-1.5 transition-all"
              style={{ background: 'linear-gradient(135deg, #10b981, #059669)', boxShadow: '0 0 20px rgba(16,185,129,0.25)' }}>
              Get started
            </Link>
          </div>
        </div>
      </nav>

      {/* ── Hero ────────────────────────────────────────────────────────── */}
      <section className="relative pt-32 pb-20 px-6">
        <div className="max-w-7xl mx-auto grid lg:grid-cols-2 gap-16 items-center">

          {/* Left */}
          <div>
            {/* Badge */}
            <div className="inline-flex items-center gap-2 mb-6 px-3 py-1.5 rounded-full text-xs font-medium text-emerald-400"
              style={{ background: 'rgba(16,185,129,0.08)', border: '1px solid rgba(16,185,129,0.2)' }}>
              <span className="w-1.5 h-1.5 rounded-full bg-emerald-400" style={{ boxShadow: '0 0 6px #10b981' }}/>
              eIDAS 2.0 · ARF 1.4 compliant · Hosted in France
            </div>

            <h1 className="text-5xl lg:text-6xl font-bold tracking-tight leading-[1.05] mb-6">
              Verify EU
              <br/>
              <span style={{ background: 'linear-gradient(135deg, #10b981 0%, #34d399 50%, #6ee7b7 100%)', WebkitBackgroundClip: 'text', WebkitTextFillColor: 'transparent' }}>
                digital credentials
              </span>
              <br/>
              in one API call.
            </h1>

            <p className="text-lg text-white/40 leading-relaxed mb-8 max-w-lg">
              Production-ready eIDAS 2.0 verification for French banks and regulated entities.
              OpenID4VP, SD-JWT VC, and mDoc — RGPD-native, sub-200ms.
            </p>

            <div className="flex items-center gap-3 mb-10">
              <Link to="/signup"
                className="h-11 px-6 rounded-xl text-sm font-semibold text-white flex items-center gap-2 transition-all hover:scale-[1.02]"
                style={{ background: 'linear-gradient(135deg, #10b981, #059669)', boxShadow: '0 4px 24px rgba(16,185,129,0.3)' }}>
                Start free trial {Icon.arrow}
              </Link>
              <a href="/docs/developer-guide.html"
                className="h-11 px-6 rounded-xl text-sm font-semibold text-white/60 hover:text-white flex items-center gap-2 transition-colors"
                style={{ border: '1px solid rgba(255,255,255,0.08)' }}>
                Read the docs
              </a>
            </div>

            {/* Stats row */}
            <div className="flex items-center gap-6 pt-6" style={{ borderTop: '1px solid rgba(255,255,255,0.06)' }}>
              {[
                { value: '< 200ms', label: 'p95 latency' },
                { value: '99.9%', label: 'uptime SLA' },
                { value: '3 formats', label: 'VP, SD-JWT, mDoc' },
              ].map(s => (
                <div key={s.label}>
                  <div className="text-lg font-bold text-white/90">{s.value}</div>
                  <div className="text-xs text-white/30 mt-0.5">{s.label}</div>
                </div>
              ))}
            </div>
          </div>

          {/* Right — code card */}
          <div className="relative">
            {/* Glow behind card */}
            <div className="absolute inset-0 rounded-2xl pointer-events-none"
              style={{ background: 'radial-gradient(ellipse at 50% 50%, rgba(16,185,129,0.08) 0%, transparent 70%)' }}/>

            <div className="relative rounded-2xl overflow-hidden"
              style={{ background: 'rgba(255,255,255,0.03)', border: '1px solid rgba(255,255,255,0.08)', boxShadow: '0 24px 64px rgba(0,0,0,0.5)' }}>

              {/* Card header */}
              <div className="flex items-center justify-between px-5 py-3.5"
                style={{ borderBottom: '1px solid rgba(255,255,255,0.06)', background: 'rgba(255,255,255,0.02)' }}>
                <div className="flex items-center gap-1.5">
                  <span className="w-3 h-3 rounded-full" style={{ background: 'rgba(255,255,255,0.1)' }}/>
                  <span className="w-3 h-3 rounded-full" style={{ background: 'rgba(255,255,255,0.1)' }}/>
                  <span className="w-3 h-3 rounded-full" style={{ background: 'rgba(255,255,255,0.1)' }}/>
                </div>
                <span className="text-xs text-white/25 font-mono">POST /v1/verify/sessions</span>
                <div className="w-16"/>
              </div>

              {/* Code */}
              <div className="p-5 font-mono text-sm leading-7">
                <div className="text-white/25">{`// 1. Start a verification session`}</div>
                <div>
                  <span className="text-emerald-400">const </span>
                  <span className="text-white/70">session </span>
                  <span className="text-white/40">= await </span>
                  <span className="text-sky-400">eudi</span>
                  <span className="text-white/40">.</span>
                  <span className="text-white/80">verify</span>
                  <span className="text-white/40">{'({'}</span>
                </div>
                <div className="pl-4">
                  <span className="text-amber-300">type</span>
                  <span className="text-white/40">: </span>
                  <span className="text-emerald-300">'sd_jwt_vc'</span>
                  <span className="text-white/40">,</span>
                </div>
                <div className="pl-4">
                  <span className="text-amber-300">webhook</span>
                  <span className="text-white/40">: </span>
                  <span className="text-emerald-300">'https://app.co/webhook'</span>
                </div>
                <div><span className="text-white/40">{'});'}</span></div>
                <div className="mt-4 text-white/25">{`// 2. Redirect user to wallet`}</div>
                <div>
                  <span className="text-emerald-400">redirect</span>
                  <span className="text-white/40">(session.</span>
                  <span className="text-sky-300">request_uri</span>
                  <span className="text-white/40">);</span>
                </div>
                <div className="mt-4 text-white/25">{`// 3. Receive verified result on webhook`}</div>
                <div>
                  <span className="text-white/40">{'{'} </span>
                  <span className="text-amber-300">status</span>
                  <span className="text-white/40">: </span>
                  <span className="text-emerald-300">'verified'</span>
                  <span className="text-white/40">, </span>
                  <span className="text-amber-300">claims</span>
                  <span className="text-white/40">: </span>
                  <span className="text-sky-300">{'{…}'}</span>
                  <span className="text-white/40"> {'}'}</span>
                </div>
              </div>

              {/* Result pill */}
              <div className="px-5 pb-5">
                <div className="flex items-center gap-2.5 px-3.5 py-2.5 rounded-xl"
                  style={{ background: 'rgba(16,185,129,0.08)', border: '1px solid rgba(16,185,129,0.2)' }}>
                  <div className="w-2 h-2 rounded-full bg-emerald-400" style={{ boxShadow: '0 0 6px #10b981' }}/>
                  <span className="text-xs font-medium text-emerald-400">Identity verified · 143ms</span>
                  <span className="ml-auto text-xs text-white/25 font-mono">eIDAS LoA: High</span>
                </div>
              </div>
            </div>

            {/* Floating compliance badge */}
            <div className="absolute -bottom-4 -right-4 flex items-center gap-2 px-3 py-2 rounded-xl text-xs font-medium"
              style={{ background: '#0a0e1a', border: '1px solid rgba(255,255,255,0.1)', boxShadow: '0 8px 24px rgba(0,0,0,0.4)' }}>
              <span className="text-emerald-400">🇪🇺</span>
              <span className="text-white/60">RGPD · SecNumCloud</span>
            </div>
          </div>
        </div>
      </section>

      {/* ── Trusted by bar ──────────────────────────────────────────────── */}
      <div className="py-10 px-6" style={{ borderTop: '1px solid rgba(255,255,255,0.05)', borderBottom: '1px solid rgba(255,255,255,0.05)' }}>
        <div className="max-w-7xl mx-auto flex flex-col sm:flex-row items-center justify-between gap-4">
          <p className="text-xs text-white/25 uppercase tracking-widest">Designed for</p>
          <div className="flex items-center gap-8">
            {['French Banks', 'Fintechs', 'Insurance', 'Public Services', 'Regulated Entities'].map(name => (
              <span key={name} className="text-sm text-white/30 font-medium">{name}</span>
            ))}
          </div>
        </div>
      </div>

      {/* ── How it works ────────────────────────────────────────────────── */}
      <section id="how-it-works" className="py-28 px-6 scroll-mt-14">
        <div className="max-w-7xl mx-auto">
          <div className="mb-16">
            <p className="text-xs font-semibold text-emerald-400 uppercase tracking-widest mb-3">How it works</p>
            <h2 className="text-4xl font-bold tracking-tight">Three steps to production</h2>
          </div>

          <div className="grid lg:grid-cols-3 gap-6">
            {[
              { n: '01', title: 'Create an account', body: 'Sign up in 30 seconds. Get your API key immediately — no waiting, no sales call.' },
              { n: '02', title: 'Start a session', body: 'POST to /v1/verify/sessions with credential type and your webhook URL. We return a QR code or deep link.' },
              { n: '03', title: 'Receive the result', body: 'The user scans with their EUDI wallet. We cryptographically verify and POST the result to your webhook.' },
            ].map((step, i) => (
              <div key={step.n} className="relative p-6 rounded-2xl group"
                style={{ background: 'rgba(255,255,255,0.02)', border: '1px solid rgba(255,255,255,0.06)' }}>
                <div className="flex items-start justify-between mb-5">
                  <span className="text-4xl font-bold text-white/[0.06] font-mono">{step.n}</span>
                  {i < 2 && (
                    <svg className="hidden lg:block absolute -right-3.5 top-1/2 -translate-y-1/2 text-white/10 z-10" width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.5">
                      <polyline points="9 18 15 12 9 6"/>
                    </svg>
                  )}
                </div>
                <h3 className="text-base font-semibold text-white mb-2">{step.title}</h3>
                <p className="text-sm text-white/40 leading-relaxed">{step.body}</p>
              </div>
            ))}
          </div>
        </div>
      </section>

      {/* ── Features bento ──────────────────────────────────────────────── */}
      <section id="features" className="py-28 px-6 scroll-mt-14" style={{ borderTop: '1px solid rgba(255,255,255,0.05)' }}>
        <div className="max-w-7xl mx-auto">
          <div className="mb-16">
            <p className="text-xs font-semibold text-emerald-400 uppercase tracking-widest mb-3">Features</p>
            <h2 className="text-4xl font-bold tracking-tight">Built for regulated sectors</h2>
            <p className="mt-3 text-white/40 max-w-lg">Not a generic identity library. Every decision made for the compliance, latency, and audit requirements of French regulated entities.</p>
          </div>

          {/* Bento grid */}
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">

            {/* Large card: protocol support */}
            <div className="lg:col-span-2 p-7 rounded-2xl relative overflow-hidden"
              style={{ background: 'rgba(255,255,255,0.02)', border: '1px solid rgba(255,255,255,0.07)' }}>
              <div className="absolute top-0 right-0 w-48 h-48 rounded-full pointer-events-none"
                style={{ background: 'radial-gradient(circle, rgba(16,185,129,0.06) 0%, transparent 70%)' }}/>
              <div className="w-9 h-9 rounded-xl flex items-center justify-center text-emerald-400 mb-5"
                style={{ background: 'rgba(16,185,129,0.1)', border: '1px solid rgba(16,185,129,0.2)' }}>
                {Icon.layers}
              </div>
              <h3 className="text-lg font-semibold text-white mb-2">All three EU credential formats</h3>
              <p className="text-sm text-white/40 leading-relaxed mb-6">Support for every format required by the EU ARF. No need to maintain separate libraries.</p>
              <div className="grid grid-cols-3 gap-3">
                {[
                  { tag: 'OpenID4VP', desc: 'Presentation protocol', color: 'rgba(16,185,129,0.1)', border: 'rgba(16,185,129,0.2)', text: '#10b981' },
                  { tag: 'SD-JWT VC', desc: 'Selective disclosure', color: 'rgba(99,102,241,0.1)', border: 'rgba(99,102,241,0.2)', text: '#818cf8' },
                  { tag: 'ISO 18013-5', desc: 'mDoc / mDL', color: 'rgba(245,158,11,0.1)', border: 'rgba(245,158,11,0.2)', text: '#fbbf24' },
                ].map(c => (
                  <div key={c.tag} className="p-3 rounded-xl" style={{ background: c.color, border: `1px solid ${c.border}` }}>
                    <div className="text-xs font-semibold mb-1" style={{ color: c.text }}>{c.tag}</div>
                    <div className="text-xs text-white/35">{c.desc}</div>
                  </div>
                ))}
              </div>
            </div>

            {/* Latency card */}
            <div className="p-7 rounded-2xl relative overflow-hidden"
              style={{ background: 'rgba(255,255,255,0.02)', border: '1px solid rgba(255,255,255,0.07)' }}>
              <div className="w-9 h-9 rounded-xl flex items-center justify-center text-emerald-400 mb-5"
                style={{ background: 'rgba(16,185,129,0.1)', border: '1px solid rgba(16,185,129,0.2)' }}>
                {Icon.zap}
              </div>
              <h3 className="text-base font-semibold text-white mb-2">Sub-200ms verification</h3>
              <p className="text-sm text-white/40 leading-relaxed">Trust list cached in memory with Caffeine. Cryptographic ops on modern hardware. p95 stays under 200ms even at load.</p>
              <div className="mt-5 flex items-end gap-1">
                {[40, 65, 45, 80, 55, 70, 48, 90, 60, 75, 50, 85].map((h, i) => (
                  <div key={i} className="flex-1 rounded-sm" style={{ height: `${h * 0.4}px`, background: i === 11 ? '#10b981' : 'rgba(16,185,129,0.2)' }}/>
                ))}
              </div>
              <div className="mt-2 flex justify-between text-xs text-white/20">
                <span>143ms</span><span className="text-emerald-400">p95</span>
              </div>
            </div>

            {/* Tenant isolation */}
            <div className="p-7 rounded-2xl"
              style={{ background: 'rgba(255,255,255,0.02)', border: '1px solid rgba(255,255,255,0.07)' }}>
              <div className="w-9 h-9 rounded-xl flex items-center justify-center text-emerald-400 mb-5"
                style={{ background: 'rgba(16,185,129,0.1)', border: '1px solid rgba(16,185,129,0.2)' }}>
                {Icon.lock}
              </div>
              <h3 className="text-base font-semibold text-white mb-2">Row-level tenant isolation</h3>
              <p className="text-sm text-white/40 leading-relaxed">PostgreSQL RLS enforced at the DB layer. Not just filtered — physically isolated. Tenant ID set per request via PgBouncer.</p>
            </div>

            {/* RGPD */}
            <div className="p-7 rounded-2xl"
              style={{ background: 'rgba(255,255,255,0.02)', border: '1px solid rgba(255,255,255,0.07)' }}>
              <div className="w-9 h-9 rounded-xl flex items-center justify-center text-emerald-400 mb-5"
                style={{ background: 'rgba(16,185,129,0.1)', border: '1px solid rgba(16,185,129,0.2)' }}>
                {Icon.shield}
              </div>
              <h3 className="text-base font-semibold text-white mb-2">RGPD-native by design</h3>
              <p className="text-sm text-white/40 leading-relaxed">VP tokens never stored. Claims tied to TTL. Right to erasure via API. EU LOTL trust list validated hourly.</p>
            </div>

            {/* Sovereign */}
            <div className="p-7 rounded-2xl"
              style={{ background: 'rgba(255,255,255,0.02)', border: '1px solid rgba(255,255,255,0.07)' }}>
              <div className="w-9 h-9 rounded-xl flex items-center justify-center text-emerald-400 mb-5"
                style={{ background: 'rgba(16,185,129,0.1)', border: '1px solid rgba(16,185,129,0.2)' }}>
                {Icon.globe}
              </div>
              <h3 className="text-base font-semibold text-white mb-2">Sovereign infrastructure</h3>
              <p className="text-sm text-white/40 leading-relaxed">Hosted in France on OVHcloud SecNumCloud. Data never leaves EU territory. Required for ACPR and ANSSI-regulated workloads.</p>
            </div>
          </div>
        </div>
      </section>

      {/* ── Pricing ─────────────────────────────────────────────────────── */}
      <section id="pricing" className="py-28 px-6 scroll-mt-14" style={{ borderTop: '1px solid rgba(255,255,255,0.05)' }}>
        <div className="max-w-7xl mx-auto">
          <div className="mb-16">
            <p className="text-xs font-semibold text-emerald-400 uppercase tracking-widest mb-3">Pricing</p>
            <h2 className="text-4xl font-bold tracking-tight">Pay for what you verify</h2>
            <p className="mt-3 text-white/40">No per-seat pricing. No hidden fees. Overage billed at a fixed rate.</p>
          </div>

          <div className="grid md:grid-cols-3 gap-5">
            {PLANS.map(plan => (
              <div key={plan.name} className="relative flex flex-col p-6 rounded-2xl transition-all"
                style={{
                  background: plan.highlight ? 'rgba(16,185,129,0.06)' : 'rgba(255,255,255,0.02)',
                  border: plan.highlight ? '1px solid rgba(16,185,129,0.3)' : '1px solid rgba(255,255,255,0.07)',
                  boxShadow: plan.highlight ? '0 0 40px rgba(16,185,129,0.08)' : 'none',
                }}>
                {plan.highlight && (
                  <div className="absolute -top-3.5 left-1/2 -translate-x-1/2 px-3 py-1 rounded-full text-[11px] font-semibold text-white"
                    style={{ background: 'linear-gradient(135deg, #10b981, #059669)' }}>
                    Most popular
                  </div>
                )}
                <div className="mb-6">
                  <p className="text-sm font-medium text-white/50 mb-3">{plan.name}</p>
                  <div className="flex items-end gap-1">
                    <span className="text-4xl font-bold text-white">€{plan.price}</span>
                    <span className="text-sm text-white/30 pb-1.5">/mo</span>
                  </div>
                  <p className="text-xs text-white/30 mt-1">{plan.quota} verifications · €{plan.overage}/extra</p>
                </div>

                <ul className="space-y-2.5 flex-1 mb-6">
                  {plan.features.map(f => (
                    <li key={f} className="flex items-start gap-2 text-sm text-white/50">
                      <span className="mt-0.5 text-emerald-400 flex-shrink-0">{Icon.check}</span>
                      {f}
                    </li>
                  ))}
                </ul>

                <Link to="/signup"
                  className="h-10 rounded-xl text-sm font-semibold flex items-center justify-center transition-all"
                  style={plan.highlight
                    ? { background: 'linear-gradient(135deg, #10b981, #059669)', color: '#fff', boxShadow: '0 4px 16px rgba(16,185,129,0.25)' }
                    : { border: '1px solid rgba(255,255,255,0.1)', color: 'rgba(255,255,255,0.6)' }}>
                  Get started
                </Link>
              </div>
            ))}
          </div>

          <p className="mt-8 text-center text-sm text-white/30">
            Need 100k+ verifications or OVHcloud sovereign hosting?{' '}
            <a href="mailto:contact@eudi-verifier.eu" className="text-emerald-400 hover:text-emerald-300 transition-colors">Talk to us →</a>
          </p>
        </div>
      </section>

      {/* ── Final CTA ───────────────────────────────────────────────────── */}
      <section className="py-28 px-6" style={{ borderTop: '1px solid rgba(255,255,255,0.05)' }}>
        <div className="max-w-3xl mx-auto text-center relative">
          <div className="absolute inset-0 rounded-3xl pointer-events-none"
            style={{ background: 'radial-gradient(ellipse at 50% 0%, rgba(16,185,129,0.08) 0%, transparent 70%)' }}/>
          <p className="text-xs font-semibold text-emerald-400 uppercase tracking-widest mb-4">Get started today</p>
          <h2 className="text-4xl font-bold tracking-tight mb-5">
            Your first 100 verifications<br/>are on us.
          </h2>
          <p className="text-white/40 mb-8">No credit card. No sales call. API key in 30 seconds.</p>
          <Link to="/signup"
            className="inline-flex h-12 px-8 rounded-xl text-sm font-semibold text-white items-center gap-2 transition-all hover:scale-[1.02]"
            style={{ background: 'linear-gradient(135deg, #10b981, #059669)', boxShadow: '0 8px 32px rgba(16,185,129,0.3)' }}>
            Create free account {Icon.arrow}
          </Link>
        </div>
      </section>

      {/* ── Footer ──────────────────────────────────────────────────────── */}
      <footer className="py-8 px-6" style={{ borderTop: '1px solid rgba(255,255,255,0.05)' }}>
        <div className="max-w-7xl mx-auto flex flex-col sm:flex-row items-center justify-between gap-4">
          <div className="flex items-center gap-2">
            <span className="text-xs text-white/25">EUDI Verifier — Hosted in France · © 2026</span>
          </div>
          <div className="flex items-center gap-6 text-xs text-white/25">
            <a href="/docs/developer-guide.html" className="hover:text-white/50 transition-colors">Docs</a>
            <a href="mailto:contact@eudi-verifier.eu" className="hover:text-white/50 transition-colors">Contact</a>
            <Link to="/login" className="hover:text-white/50 transition-colors">Sign in</Link>
          </div>
        </div>
      </footer>
    </div>
  )
}
