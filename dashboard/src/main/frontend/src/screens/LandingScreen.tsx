import { Link } from 'react-router-dom'

const NAV_ANCHOR_LINKS: [string, string][] = [
  ['Features', '#features'],
  ['How it works', '#how-it-works'],
  ['Pricing', '#pricing'],
  ['Docs', '/docs/developer-guide.html'],
]

// ─────────────────────────────────────────────────────────────────────────────
// Bold editorial direction — visible gradients, large type, real depth
// bg:       #05010f  deep near-black purple
// hero bg:  radial violet mesh — VISIBLE, not subtle
// primary:  #9333ea vivid violet
// accent:   #c084fc light violet
// electric: #a78bfa
// gold:     #fbbf24
// border:   rgba(255,255,255,0.10)
// ─────────────────────────────────────────────────────────────────────────────

const PLANS = [
  {
    name: 'Starter', price: '149', quota: '1,000',
    features: ['OpenID4VP + SD-JWT VC', 'Dashboard access', 'Webhook delivery', 'Email support'],
    highlight: false,
  },
  {
    name: 'Growth', price: '499', quota: '10,000',
    features: ['Everything in Starter', 'mDoc / ISO 18013-5', 'Sandbox environment', 'Priority support'],
    highlight: true,
  },
  {
    name: 'Scale', price: '1,499', quota: '100,000',
    features: ['Everything in Growth', 'ACPR audit export', 'SLA 99.9%', 'Sovereign add-on'],
    highlight: false,
  },
]

export default function LandingScreen() {
  return (
    <div style={{ background: '#05010f', color: '#fff', minHeight: '100vh', overflowX: 'hidden', fontFamily: "'Inter', system-ui, sans-serif" }}>

      {/* ── Mesh background ───────────────────────────────────────────── */}
      <div style={{ position: 'fixed', inset: 0, pointerEvents: 'none', zIndex: 0, overflow: 'hidden' }}>
        {/* Main violet orb — strong and visible */}
        <div style={{
          position: 'absolute', top: '-15%', left: '50%', transform: 'translateX(-50%)',
          width: 900, height: 700,
          background: 'radial-gradient(ellipse at 50% 40%, rgba(147,51,234,0.45) 0%, rgba(109,40,217,0.25) 30%, transparent 70%)',
          filter: 'blur(60px)',
        }}/>
        {/* Blue accent right */}
        <div style={{
          position: 'absolute', top: '30%', right: '-15%',
          width: 600, height: 600,
          background: 'radial-gradient(ellipse, rgba(59,130,246,0.20) 0%, transparent 65%)',
          filter: 'blur(50px)',
        }}/>
        {/* Pink accent left */}
        <div style={{
          position: 'absolute', top: '40%', left: '-10%',
          width: 500, height: 500,
          background: 'radial-gradient(ellipse, rgba(192,38,211,0.18) 0%, transparent 65%)',
          filter: 'blur(50px)',
        }}/>
        {/* Bottom glow */}
        <div style={{
          position: 'absolute', bottom: '0', left: '50%', transform: 'translateX(-50%)',
          width: 1200, height: 400,
          background: 'radial-gradient(ellipse at 50% 100%, rgba(109,40,217,0.15) 0%, transparent 70%)',
          filter: 'blur(40px)',
        }}/>
        {/* Fine grid */}
        <div style={{
          position: 'absolute', inset: 0,
          backgroundImage: 'linear-gradient(rgba(255,255,255,0.025) 1px, transparent 1px), linear-gradient(90deg, rgba(255,255,255,0.025) 1px, transparent 1px)',
          backgroundSize: '64px 64px',
        }}/>
        {/* Vignette top */}
        <div style={{
          position: 'absolute', top: 0, left: 0, right: 0, height: 300,
          background: 'linear-gradient(to bottom, rgba(5,1,15,0.6) 0%, transparent 100%)',
        }}/>
      </div>

      {/* ── Nav ───────────────────────────────────────────────────────── */}
      <nav style={{
        position: 'fixed', top: 0, left: 0, right: 0, zIndex: 50,
        height: 60,
        background: 'rgba(5,1,15,0.75)',
        backdropFilter: 'blur(20px)',
        borderBottom: '1px solid rgba(255,255,255,0.06)',
        display: 'flex', alignItems: 'center',
      }}>
        <div style={{ maxWidth: 1200, margin: '0 auto', width: '100%', padding: '0 24px', display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
          {/* Logo */}
          <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
            <div style={{
              width: 32, height: 32, borderRadius: 8,
              background: 'linear-gradient(135deg, #9333ea, #6d28d9)',
              display: 'flex', alignItems: 'center', justifyContent: 'center',
              boxShadow: '0 0 20px rgba(147,51,234,0.5)',
            }}>
              <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="white" strokeWidth="2" strokeLinecap="round">
                <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/>
              </svg>
            </div>
            <span style={{ fontWeight: 700, fontSize: 15, letterSpacing: '-0.02em' }}>EUDI Verifier</span>
          </div>

          {/* Links */}
          <div style={{ display: 'flex', gap: 32, alignItems: 'center' }}>
            {NAV_ANCHOR_LINKS.map(([label, href]) => (
              <a key={label} href={href}
                style={{ fontSize: 14, color: 'rgba(255,255,255,0.45)', textDecoration: 'none' }}
                onMouseEnter={e => (e.currentTarget.style.color = '#fff')}
                onMouseLeave={e => (e.currentTarget.style.color = 'rgba(255,255,255,0.45)')}>
                {label}
              </a>
            ))}
            <Link
              to="/tools/conformance"
              style={{ fontSize: 14, color: 'rgba(192,132,252,0.75)', textDecoration: 'none', fontWeight: 500 }}
              onMouseEnter={e => (e.currentTarget.style.color = '#c084fc')}
              onMouseLeave={e => (e.currentTarget.style.color = 'rgba(192,132,252,0.75)')}>
              ARF Checker
            </Link>
          </div>

          <div style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
            <Link to="/login" style={{ fontSize: 14, color: 'rgba(255,255,255,0.4)', textDecoration: 'none' }}>Sign in</Link>
            <Link to="/signup" style={{
              height: 34, padding: '0 18px', borderRadius: 8,
              background: 'linear-gradient(135deg, #9333ea, #7c3aed)',
              color: '#fff', fontSize: 13, fontWeight: 600,
              textDecoration: 'none', display: 'flex', alignItems: 'center',
              boxShadow: '0 4px 20px rgba(147,51,234,0.45)',
            }}>Get started</Link>
          </div>
        </div>
      </nav>

      {/* ── Hero ──────────────────────────────────────────────────────── */}
      <section style={{
        position: 'relative', zIndex: 1,
        paddingTop: 160, paddingBottom: 100,
        paddingLeft: 24, paddingRight: 24,
        textAlign: 'center',
        scrollMarginTop: 60,
      }}>
        <div style={{ maxWidth: 860, margin: '0 auto' }}>

          {/* Compliance badge */}
          <div style={{
            display: 'inline-flex', alignItems: 'center', gap: 8,
            padding: '7px 16px', borderRadius: 100, marginBottom: 36,
            background: 'rgba(147,51,234,0.15)',
            border: '1px solid rgba(147,51,234,0.4)',
            boxShadow: '0 0 30px rgba(147,51,234,0.2)',
          }}>
            <span style={{ fontSize: 11 }}>🇪🇺</span>
            <span style={{ fontSize: 12, fontWeight: 600, color: '#c084fc', letterSpacing: '0.04em' }}>eIDAS 2.0 · ARF 1.4 · Hosted in France</span>
            <span style={{
              fontSize: 10, fontWeight: 700, padding: '2px 7px', borderRadius: 100,
              background: 'rgba(251,191,36,0.15)', color: '#fbbf24', border: '1px solid rgba(251,191,36,0.3)',
            }}>CERTIFIED</span>
          </div>

          {/* Headline */}
          <h1 style={{
            fontSize: 'clamp(48px, 7vw, 88px)',
            fontWeight: 900,
            letterSpacing: '-0.04em',
            lineHeight: 1.0,
            marginBottom: 28,
          }}>
            eIDAS 2.0 compliance
            <br/>
            <span style={{
              background: 'linear-gradient(135deg, #c084fc 0%, #a78bfa 40%, #818cf8 70%, #60a5fa 100%)',
              WebkitBackgroundClip: 'text', WebkitTextFillColor: 'transparent',
              display: 'inline-block',
            }}>for regulated entities.</span>
          </h1>

          {/* Subheadline */}
          <p style={{
            fontSize: 19, color: 'rgba(255,255,255,0.45)', lineHeight: 1.65,
            maxWidth: 600, margin: '0 auto 44px',
          }}>
            Verify EU digital identity credentials in one API call. Built for French banks and regulated entities. RGPD-native, OVHcloud SecNumCloud.
          </p>

          {/* CTAs */}
          <div style={{ display: 'flex', alignItems: 'center', gap: 14, justifyContent: 'center', marginBottom: 60 }}>
            <Link to="/signup" style={{
              height: 52, padding: '0 32px', borderRadius: 12,
              background: 'linear-gradient(135deg, #9333ea 0%, #7c3aed 100%)',
              color: '#fff', fontSize: 15, fontWeight: 700,
              textDecoration: 'none', display: 'flex', alignItems: 'center', gap: 8,
              boxShadow: '0 8px 40px rgba(147,51,234,0.5), 0 0 0 1px rgba(147,51,234,0.3)',
              letterSpacing: '-0.01em',
            }}>
              Start free — no card needed
              <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round"><line x1="5" y1="12" x2="19" y2="12"/><polyline points="12 5 19 12 12 19"/></svg>
            </Link>
            <a href="/docs/developer-guide.html" style={{
              height: 52, padding: '0 28px', borderRadius: 12,
              background: 'rgba(255,255,255,0.05)',
              border: '1px solid rgba(255,255,255,0.10)',
              color: 'rgba(255,255,255,0.65)', fontSize: 15, fontWeight: 600,
              textDecoration: 'none', display: 'flex', alignItems: 'center', gap: 8,
            }}>
              <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>
              Read the docs
            </a>
          </div>

          {/* Metrics strip */}
          <div style={{
            display: 'flex', justifyContent: 'center', gap: 0,
            background: 'rgba(255,255,255,0.03)',
            border: '1px solid rgba(255,255,255,0.08)',
            borderRadius: 16,
            overflow: 'hidden',
            maxWidth: 640, margin: '0 auto',
          }}>
            {[
              { value: '< 200ms', label: 'p95 latency' },
              { value: '99.9%', label: 'uptime SLA' },
              { value: '3', label: 'credential formats' },
              { value: '100%', label: 'EU-hosted' },
            ].map(({ value, label }, i) => (
              <div key={label} style={{
                flex: 1, padding: '24px 16px', textAlign: 'center',
                borderLeft: i > 0 ? '1px solid rgba(255,255,255,0.06)' : 'none',
              }}>
                <div style={{ fontSize: 22, fontWeight: 800, letterSpacing: '-0.04em', color: '#fff' }}>{value}</div>
                <div style={{ fontSize: 12, color: 'rgba(255,255,255,0.3)', marginTop: 4, fontWeight: 500 }}>{label}</div>
              </div>
            ))}
          </div>
        </div>

        {/* Code preview card */}
        <div style={{ maxWidth: 780, margin: '64px auto 0', position: 'relative' }}>
          {/* Glow behind card */}
          <div style={{
            position: 'absolute', inset: -30, borderRadius: 32,
            background: 'radial-gradient(ellipse at 50% 50%, rgba(147,51,234,0.25) 0%, transparent 70%)',
            filter: 'blur(20px)',
            pointerEvents: 'none',
          }}/>

          <div style={{
            position: 'relative',
            background: 'rgba(255,255,255,0.03)',
            border: '1px solid rgba(255,255,255,0.10)',
            borderRadius: 20,
            overflow: 'hidden',
            boxShadow: '0 40px 100px rgba(0,0,0,0.7), inset 0 1px 0 rgba(255,255,255,0.07)',
          }}>
            {/* Titlebar */}
            <div style={{
              display: 'flex', alignItems: 'center', justifyContent: 'space-between',
              padding: '14px 20px',
              background: 'rgba(255,255,255,0.025)',
              borderBottom: '1px solid rgba(255,255,255,0.06)',
            }}>
              <div style={{ display: 'flex', gap: 7 }}>
                {['rgba(255,95,86,0.5)','rgba(255,189,46,0.5)','rgba(39,201,63,0.5)'].map((c,i) => (
                  <div key={i} style={{ width: 12, height: 12, borderRadius: '50%', background: c }}/>
                ))}
              </div>
              <span style={{ fontSize: 12, color: 'rgba(255,255,255,0.2)', fontFamily: 'monospace' }}>POST /v1/verify/sessions</span>
              <span style={{ fontSize: 11, color: 'rgba(255,255,255,0.15)', fontFamily: 'monospace' }}>api.eudi-verifier.eu</span>
            </div>

            {/* Two-pane code */}
            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr' }}>
              {/* Request */}
              <div style={{ padding: '28px 28px', borderRight: '1px solid rgba(255,255,255,0.06)', fontFamily: 'monospace', fontSize: 13, lineHeight: 2 }}>
                <div style={{ color: 'rgba(255,255,255,0.2)', fontSize: 11, marginBottom: 8, letterSpacing: '0.08em', textTransform: 'uppercase' }}>Request</div>
                <div style={{ color: 'rgba(255,255,255,0.25)' }}>// Start verification session</div>
                <div>
                  <span style={{ color: '#c084fc' }}>const </span>
                  <span style={{ color: 'rgba(255,255,255,0.7)' }}>session </span>
                  <span style={{ color: 'rgba(255,255,255,0.25)' }}>= await </span>
                  <span style={{ color: '#67e8f9' }}>eudi</span>
                  <span style={{ color: 'rgba(255,255,255,0.25)' }}>.</span>
                  <span style={{ color: '#a78bfa' }}>verify</span>
                  <span style={{ color: 'rgba(255,255,255,0.25)' }}>{'({'}</span>
                </div>
                <div style={{ paddingLeft: 16 }}>
                  <span style={{ color: '#f0abfc' }}>type</span>
                  <span style={{ color: 'rgba(255,255,255,0.25)' }}>: </span>
                  <span style={{ color: '#86efac' }}>'sd_jwt_vc'</span>
                  <span style={{ color: 'rgba(255,255,255,0.25)' }}>,</span>
                </div>
                <div style={{ paddingLeft: 16 }}>
                  <span style={{ color: '#f0abfc' }}>webhook</span>
                  <span style={{ color: 'rgba(255,255,255,0.25)' }}>: </span>
                  <span style={{ color: '#86efac' }}>'https://app.co/hook'</span>
                </div>
                <div><span style={{ color: 'rgba(255,255,255,0.25)' }}>{'});'}</span></div>
              </div>

              {/* Response */}
              <div style={{ padding: '28px 28px', fontFamily: 'monospace', fontSize: 13, lineHeight: 2 }}>
                <div style={{ color: 'rgba(255,255,255,0.2)', fontSize: 11, marginBottom: 8, letterSpacing: '0.08em', textTransform: 'uppercase' }}>Webhook response</div>
                <div style={{ color: 'rgba(255,255,255,0.25)' }}>{`// Fires when user scans`}</div>
                <div><span style={{ color: 'rgba(255,255,255,0.25)' }}>{'{ '}</span></div>
                <div style={{ paddingLeft: 16 }}>
                  <span style={{ color: '#f0abfc' }}>status</span>
                  <span style={{ color: 'rgba(255,255,255,0.25)' }}>: </span>
                  <span style={{ color: '#86efac' }}>'verified'</span>
                  <span style={{ color: 'rgba(255,255,255,0.25)' }}>,</span>
                </div>
                <div style={{ paddingLeft: 16 }}>
                  <span style={{ color: '#f0abfc' }}>loa</span>
                  <span style={{ color: 'rgba(255,255,255,0.25)' }}>: </span>
                  <span style={{ color: '#86efac' }}>'high'</span>
                  <span style={{ color: 'rgba(255,255,255,0.25)' }}>,</span>
                </div>
                <div style={{ paddingLeft: 16 }}>
                  <span style={{ color: '#f0abfc' }}>claims</span>
                  <span style={{ color: 'rgba(255,255,255,0.25)' }}>: </span>
                  <span style={{ color: '#67e8f9' }}>{'{…}'}</span>
                </div>
                <div><span style={{ color: 'rgba(255,255,255,0.25)' }}>{'}'}</span></div>
              </div>
            </div>

            {/* Result bar */}
            <div style={{
              padding: '14px 24px',
              background: 'rgba(147,51,234,0.08)',
              borderTop: '1px solid rgba(147,51,234,0.2)',
              display: 'flex', alignItems: 'center', gap: 12,
            }}>
              <div style={{ width: 8, height: 8, borderRadius: '50%', background: '#a78bfa', boxShadow: '0 0 10px #9333ea', flexShrink: 0 }}/>
              <span style={{ fontSize: 13, fontWeight: 600, color: '#c4b5fd' }}>Identity verified · 138ms · eIDAS LoA: High</span>
              <span style={{ marginLeft: 'auto', fontSize: 12, color: 'rgba(255,255,255,0.2)', fontFamily: 'monospace' }}>200 OK</span>
              <span style={{ fontSize: 12, color: 'rgba(255,255,255,0.2)', fontFamily: 'monospace' }}>🇫🇷 OVHcloud</span>
            </div>
          </div>
        </div>
      </section>

      {/* ── Sector strip ──────────────────────────────────────────────── */}
      <div style={{
        position: 'relative', zIndex: 1,
        borderTop: '1px solid rgba(255,255,255,0.06)',
        borderBottom: '1px solid rgba(255,255,255,0.06)',
        padding: '20px 24px',
        background: 'rgba(255,255,255,0.02)',
      }}>
        <div style={{ maxWidth: 1200, margin: '0 auto', display: 'flex', alignItems: 'center', gap: 40, justifyContent: 'center' }}>
          <span style={{ fontSize: 11, color: 'rgba(255,255,255,0.2)', letterSpacing: '0.12em', textTransform: 'uppercase', flexShrink: 0 }}>Trusted by</span>
          {['French Banks','Fintechs','Insurers','Public Services','Regulated Entities'].map(n => (
            <span key={n} style={{ fontSize: 13, color: 'rgba(255,255,255,0.2)', fontWeight: 600, letterSpacing: '-0.01em' }}>{n}</span>
          ))}
        </div>
      </div>

      {/* ── How it works ──────────────────────────────────────────────── */}
      <section id="how-it-works" style={{ position: 'relative', zIndex: 1, padding: '120px 24px', scrollMarginTop: 60 }}>
        <div style={{ maxWidth: 1100, margin: '0 auto' }}>
          <div style={{ textAlign: 'center', marginBottom: 72 }}>
            <span style={{ fontSize: 11, fontWeight: 700, color: '#a78bfa', letterSpacing: '0.14em', textTransform: 'uppercase' }}>How it works</span>
            <h2 style={{ fontSize: 44, fontWeight: 800, letterSpacing: '-0.04em', marginTop: 14, marginBottom: 16 }}>Three steps to production</h2>
            <p style={{ fontSize: 16, color: 'rgba(255,255,255,0.38)', maxWidth: 420, margin: '0 auto', lineHeight: 1.65 }}>No SDK to install. No sales call. Just an API key and a webhook.</p>
          </div>

          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr 1fr', gap: 20 }}>
            {[
              {
                n: '01', title: 'Get your API key',
                body: 'Create an account in 30 seconds. API key appears immediately in your dashboard.',
                icon: (
                  <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.5" strokeLinecap="round">
                    <path d="M21 2l-2 2m-7.61 7.61a5.5 5.5 0 1 1-7.778 7.778 5.5 5.5 0 0 1 7.777-7.777zm0 0L15.5 7.5m0 0l3 3L22 7l-3-3m-3.5 3.5L19 4"/>
                  </svg>
                ),
              },
              {
                n: '02', title: 'Start a verification',
                body: 'POST to /v1/verify/sessions with the credential type and your webhook URL. Get a QR or deep link back.',
                icon: (
                  <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.5" strokeLinecap="round">
                    <polyline points="22 12 18 12 15 21 9 3 6 12 2 12"/>
                  </svg>
                ),
              },
              {
                n: '03', title: 'Receive the result',
                body: 'User scans with their EUDI wallet. We verify cryptographically and POST the result to your webhook.',
                icon: (
                  <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.5" strokeLinecap="round">
                    <path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/>
                  </svg>
                ),
              },
            ].map((s, i) => (
              <div key={s.n} style={{
                padding: '36px 32px',
                background: i === 1
                  ? 'linear-gradient(145deg, rgba(147,51,234,0.15) 0%, rgba(109,40,217,0.08) 100%)'
                  : 'rgba(255,255,255,0.025)',
                border: i === 1
                  ? '1px solid rgba(147,51,234,0.5)'
                  : '1px solid rgba(255,255,255,0.07)',
                borderRadius: 18,
                position: 'relative',
                boxShadow: i === 1 ? '0 0 60px rgba(147,51,234,0.15), inset 0 1px 0 rgba(192,132,252,0.15)' : 'none',
              }}>
                {/* Icon */}
                <div style={{
                  width: 44, height: 44, borderRadius: 12, marginBottom: 28,
                  background: i === 1 ? 'rgba(147,51,234,0.25)' : 'rgba(255,255,255,0.05)',
                  border: i === 1 ? '1px solid rgba(147,51,234,0.4)' : '1px solid rgba(255,255,255,0.08)',
                  display: 'flex', alignItems: 'center', justifyContent: 'center',
                  color: i === 1 ? '#c084fc' : 'rgba(255,255,255,0.35)',
                }}>
                  {s.icon}
                </div>

                {/* Step label */}
                <div style={{ fontSize: 11, fontWeight: 700, letterSpacing: '0.1em', color: i === 1 ? '#a78bfa' : 'rgba(255,255,255,0.2)', marginBottom: 10 }}>STEP {s.n}</div>

                <div style={{ fontSize: 18, fontWeight: 700, color: '#fff', marginBottom: 12, letterSpacing: '-0.02em', lineHeight: 1.3 }}>{s.title}</div>
                <div style={{ fontSize: 14, color: i === 1 ? 'rgba(255,255,255,0.5)' : 'rgba(255,255,255,0.3)', lineHeight: 1.65 }}>{s.body}</div>
              </div>
            ))}
          </div>
        </div>
      </section>

      {/* ── Features ──────────────────────────────────────────────────── */}
      <section id="features" style={{
        position: 'relative', zIndex: 1, padding: '120px 24px',
        borderTop: '1px solid rgba(255,255,255,0.06)',
        scrollMarginTop: 60,
        background: 'rgba(255,255,255,0.015)',
      }}>
        <div style={{ maxWidth: 1100, margin: '0 auto' }}>
          <div style={{ textAlign: 'center', marginBottom: 72 }}>
            <span style={{ fontSize: 11, fontWeight: 700, color: '#a78bfa', letterSpacing: '0.14em', textTransform: 'uppercase' }}>Features</span>
            <h2 style={{ fontSize: 44, fontWeight: 800, letterSpacing: '-0.04em', marginTop: 14, marginBottom: 16 }}>Built for regulated sectors</h2>
            <p style={{ fontSize: 16, color: 'rgba(255,255,255,0.38)', maxWidth: 480, margin: '0 auto', lineHeight: 1.65 }}>Not a generic identity library. Every decision made for French banks, insurers, and regulated entities.</p>
          </div>

          {/* Bento grid */}
          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 16 }}>

            {/* Credential formats — wide */}
            <div style={{
              padding: '40px', borderRadius: 20,
              background: 'rgba(255,255,255,0.03)',
              border: '1px solid rgba(255,255,255,0.08)',
              position: 'relative', overflow: 'hidden',
            }}>
              <div style={{ position: 'absolute', top: -80, right: -80, width: 280, height: 280, borderRadius: '50%', background: 'radial-gradient(circle, rgba(147,51,234,0.12), transparent 70%)', pointerEvents: 'none' }}/>
              <div style={{
                width: 44, height: 44, borderRadius: 12, marginBottom: 24,
                background: 'rgba(147,51,234,0.15)', border: '1px solid rgba(147,51,234,0.3)',
                display: 'flex', alignItems: 'center', justifyContent: 'center',
              }}>
                <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="#c084fc" strokeWidth="1.5" strokeLinecap="round"><polygon points="12 2 2 7 12 12 22 7 12 2"/><polyline points="2 17 12 22 22 17"/><polyline points="2 12 12 17 22 12"/></svg>
              </div>
              <div style={{ fontSize: 18, fontWeight: 700, color: '#fff', marginBottom: 8, letterSpacing: '-0.02em' }}>All three EU credential formats</div>
              <div style={{ fontSize: 14, color: 'rgba(255,255,255,0.35)', lineHeight: 1.6, marginBottom: 28 }}>Every format required by the EU ARF. One API, one contract, no separate libraries to maintain.</div>
              <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap' }}>
                {[
                  { label: 'OpenID4VP', color: '#9333ea', bg: 'rgba(147,51,234,0.15)', border: 'rgba(147,51,234,0.3)' },
                  { label: 'SD-JWT VC', color: '#3b82f6', bg: 'rgba(59,130,246,0.15)', border: 'rgba(59,130,246,0.3)' },
                  { label: 'ISO 18013-5', color: '#f59e0b', bg: 'rgba(245,158,11,0.12)', border: 'rgba(245,158,11,0.3)' },
                ].map(({ label, color, bg, border }) => (
                  <div key={label} style={{
                    padding: '10px 18px', borderRadius: 10,
                    background: bg, border: `1px solid ${border}`,
                    fontSize: 13, fontWeight: 700, color,
                  }}>{label}</div>
                ))}
              </div>
            </div>

            {/* Performance */}
            <div style={{
              padding: '40px', borderRadius: 20,
              background: 'rgba(255,255,255,0.03)',
              border: '1px solid rgba(255,255,255,0.08)',
              position: 'relative', overflow: 'hidden',
            }}>
              <div style={{ position: 'absolute', top: -80, left: -80, width: 280, height: 280, borderRadius: '50%', background: 'radial-gradient(circle, rgba(59,130,246,0.10), transparent 70%)', pointerEvents: 'none' }}/>
              <div style={{
                width: 44, height: 44, borderRadius: 12, marginBottom: 24,
                background: 'rgba(59,130,246,0.12)', border: '1px solid rgba(59,130,246,0.25)',
                display: 'flex', alignItems: 'center', justifyContent: 'center',
              }}>
                <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="#60a5fa" strokeWidth="1.5" strokeLinecap="round"><polyline points="22 12 18 12 15 21 9 3 6 12 2 12"/></svg>
              </div>
              <div style={{ fontSize: 18, fontWeight: 700, color: '#fff', marginBottom: 8, letterSpacing: '-0.02em' }}>Sub-200ms, every time</div>
              <div style={{ fontSize: 14, color: 'rgba(255,255,255,0.35)', lineHeight: 1.6, marginBottom: 28 }}>Caffeine trust cache, PgBouncer connection pooling. Real latency, not marketing copy.</div>
              {/* Mini chart */}
              <div style={{ display: 'flex', alignItems: 'flex-end', gap: 5, height: 48 }}>
                {[40, 60, 35, 70, 55, 80, 45, 90, 65, 75, 55, 138].map((h, i) => (
                  <div key={i} style={{
                    flex: 1, borderRadius: 4,
                    height: `${(h / 138) * 100}%`,
                    background: i === 11
                      ? 'rgba(192,132,252,0.9)'
                      : 'rgba(255,255,255,0.08)',
                  }}/>
                ))}
              </div>
              <div style={{ fontSize: 11, color: 'rgba(255,255,255,0.2)', marginTop: 8 }}>avg 138ms · p95 &lt;200ms</div>
            </div>

            {/* Tenant isolation */}
            <div style={{
              padding: '36px 40px', borderRadius: 20,
              background: 'rgba(255,255,255,0.025)',
              border: '1px solid rgba(255,255,255,0.07)',
            }}>
              <div style={{
                width: 44, height: 44, borderRadius: 12, marginBottom: 20,
                background: 'rgba(236,72,153,0.12)', border: '1px solid rgba(236,72,153,0.25)',
                display: 'flex', alignItems: 'center', justifyContent: 'center',
              }}>
                <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="#f9a8d4" strokeWidth="1.5" strokeLinecap="round"><rect x="3" y="11" width="18" height="11" rx="2" ry="2"/><path d="M7 11V7a5 5 0 0 1 10 0v4"/></svg>
              </div>
              <div style={{ fontSize: 16, fontWeight: 700, color: '#fff', marginBottom: 8 }}>Row-level tenant isolation</div>
              <div style={{ fontSize: 14, color: 'rgba(255,255,255,0.3)', lineHeight: 1.6 }}>PostgreSQL RLS at the DB layer. Not just filtered — physically isolated per request via PgBouncer.</div>
            </div>

            {/* RGPD */}
            <div style={{
              padding: '36px 40px', borderRadius: 20,
              background: 'rgba(255,255,255,0.025)',
              border: '1px solid rgba(255,255,255,0.07)',
            }}>
              <div style={{
                width: 44, height: 44, borderRadius: 12, marginBottom: 20,
                background: 'rgba(16,185,129,0.12)', border: '1px solid rgba(16,185,129,0.25)',
                display: 'flex', alignItems: 'center', justifyContent: 'center',
              }}>
                <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="#6ee7b7" strokeWidth="1.5" strokeLinecap="round"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>
              </div>
              <div style={{ fontSize: 16, fontWeight: 700, color: '#fff', marginBottom: 8 }}>RGPD-native by design</div>
              <div style={{ fontSize: 14, color: 'rgba(255,255,255,0.3)', lineHeight: 1.6 }}>VP tokens never stored. Claims tied to TTL. Right to erasure via API. EU LOTL validated hourly.</div>
            </div>

          </div>
        </div>
      </section>

      {/* ── Pricing ───────────────────────────────────────────────────── */}
      <section id="pricing" style={{
        position: 'relative', zIndex: 1, padding: '120px 24px',
        borderTop: '1px solid rgba(255,255,255,0.06)',
        scrollMarginTop: 60,
      }}>
        <div style={{ maxWidth: 1100, margin: '0 auto' }}>
          <div style={{ textAlign: 'center', marginBottom: 72 }}>
            <span style={{ fontSize: 11, fontWeight: 700, color: '#a78bfa', letterSpacing: '0.14em', textTransform: 'uppercase' }}>Pricing</span>
            <h2 style={{ fontSize: 44, fontWeight: 800, letterSpacing: '-0.04em', marginTop: 14, marginBottom: 16 }}>Pay for what you verify</h2>
            <p style={{ fontSize: 16, color: 'rgba(255,255,255,0.38)', maxWidth: 380, margin: '0 auto' }}>No per-seat pricing. No hidden fees. Overage billed at a fixed rate.</p>
          </div>

          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr 1fr', gap: 20 }}>
            {PLANS.map((plan) => (
              <div key={plan.name} style={{
                borderRadius: 20, overflow: 'hidden',
                background: plan.highlight
                  ? 'linear-gradient(160deg, rgba(147,51,234,0.20) 0%, rgba(79,70,229,0.12) 100%)'
                  : 'rgba(255,255,255,0.03)',
                border: plan.highlight ? '1px solid rgba(147,51,234,0.5)' : '1px solid rgba(255,255,255,0.08)',
                boxShadow: plan.highlight ? '0 0 60px rgba(147,51,234,0.15)' : 'none',
                position: 'relative',
              }}>
                {plan.highlight && (
                  <div style={{
                    position: 'absolute', top: -1, left: '50%', transform: 'translateX(-50%)',
                    padding: '5px 16px', borderRadius: '0 0 12px 12px',
                    background: 'linear-gradient(135deg, #9333ea, #7c3aed)',
                    fontSize: 11, fontWeight: 700, color: '#fff', letterSpacing: '0.06em',
                    boxShadow: '0 4px 16px rgba(147,51,234,0.4)',
                  }}>MOST POPULAR</div>
                )}
                <div style={{ padding: '40px 32px' }}>
                  <div style={{ fontSize: 14, fontWeight: 600, color: 'rgba(255,255,255,0.4)', marginBottom: 20 }}>{plan.name}</div>
                  <div style={{ marginBottom: 6 }}>
                    <span style={{ fontSize: 52, fontWeight: 900, letterSpacing: '-0.04em', color: '#fff' }}>€{plan.price}</span>
                    <span style={{ fontSize: 14, color: 'rgba(255,255,255,0.3)', marginLeft: 4 }}>/mo</span>
                  </div>
                  <div style={{ fontSize: 13, color: 'rgba(255,255,255,0.28)', marginBottom: 32 }}>{plan.quota} verifications included</div>

                  <div style={{ display: 'flex', flexDirection: 'column', gap: 12, marginBottom: 36 }}>
                    {plan.features.map(f => (
                      <div key={f} style={{ display: 'flex', alignItems: 'center', gap: 10, fontSize: 14, color: 'rgba(255,255,255,0.6)' }}>
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke={plan.highlight ? '#c084fc' : 'rgba(255,255,255,0.3)'} strokeWidth="2.5" strokeLinecap="round"><polyline points="20 6 9 17 4 12"/></svg>
                        {f}
                      </div>
                    ))}
                  </div>

                  <Link to="/signup" style={{
                    display: 'flex', alignItems: 'center', justifyContent: 'center',
                    height: 46, borderRadius: 10,
                    background: plan.highlight ? 'linear-gradient(135deg, #9333ea, #7c3aed)' : 'rgba(255,255,255,0.06)',
                    border: plan.highlight ? 'none' : '1px solid rgba(255,255,255,0.1)',
                    color: '#fff', fontSize: 14, fontWeight: 600,
                    textDecoration: 'none',
                    boxShadow: plan.highlight ? '0 8px 24px rgba(147,51,234,0.4)' : 'none',
                  }}>Get started</Link>
                </div>
              </div>
            ))}
          </div>

          <p style={{ textAlign: 'center', marginTop: 40, fontSize: 14, color: 'rgba(255,255,255,0.25)' }}>
            Need 100k+ verifications or OVHcloud sovereign hosting?{' '}
            <a href="mailto:hello@eudi-verifier.eu" style={{ color: '#a78bfa', textDecoration: 'none' }}>Talk to us →</a>
          </p>
        </div>
      </section>

      {/* ── CTA ───────────────────────────────────────────────────────── */}
      <section style={{
        position: 'relative', zIndex: 1,
        padding: '120px 24px',
        borderTop: '1px solid rgba(255,255,255,0.06)',
        textAlign: 'center',
      }}>
        {/* Orb glow */}
        <div style={{
          position: 'absolute', top: '50%', left: '50%', transform: 'translate(-50%,-50%)',
          width: 700, height: 400,
          background: 'radial-gradient(ellipse at 50% 50%, rgba(147,51,234,0.20) 0%, transparent 65%)',
          filter: 'blur(40px)', pointerEvents: 'none',
        }}/>
        <div style={{ position: 'relative', maxWidth: 600, margin: '0 auto' }}>
          <h2 style={{ fontSize: 48, fontWeight: 900, letterSpacing: '-0.04em', marginBottom: 20, lineHeight: 1.05 }}>
            Your first 100 verifications
            <br/>
            <span style={{
              background: 'linear-gradient(135deg, #c084fc 0%, #a78bfa 50%, #818cf8 100%)',
              WebkitBackgroundClip: 'text', WebkitTextFillColor: 'transparent',
            }}>are on us.</span>
          </h2>
          <p style={{ fontSize: 16, color: 'rgba(255,255,255,0.35)', marginBottom: 40, lineHeight: 1.6 }}>
            No credit card. API key in 30 seconds.
          </p>
          <Link to="/signup" style={{
            display: 'inline-flex', alignItems: 'center', gap: 8,
            height: 56, padding: '0 36px', borderRadius: 14,
            background: 'linear-gradient(135deg, #9333ea 0%, #7c3aed 100%)',
            color: '#fff', fontSize: 16, fontWeight: 700,
            textDecoration: 'none', letterSpacing: '-0.01em',
            boxShadow: '0 12px 48px rgba(147,51,234,0.5), 0 0 0 1px rgba(147,51,234,0.4)',
          }}>
            Create free account
            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round"><line x1="5" y1="12" x2="19" y2="12"/><polyline points="12 5 19 12 12 19"/></svg>
          </Link>
        </div>
      </section>

      {/* ── Footer ────────────────────────────────────────────────────── */}
      <footer style={{
        position: 'relative', zIndex: 1,
        borderTop: '1px solid rgba(255,255,255,0.06)',
        padding: '28px 24px',
        background: 'rgba(0,0,0,0.2)',
      }}>
        <div style={{ maxWidth: 1100, margin: '0 auto', display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
            <div style={{ width: 20, height: 20, borderRadius: 5, background: 'linear-gradient(135deg, #9333ea, #6d28d9)', display: 'flex', alignItems: 'center', justifyContent: 'center' }}>
              <svg width="10" height="10" viewBox="0 0 24 24" fill="none" stroke="white" strokeWidth="2" strokeLinecap="round"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>
            </div>
            <span style={{ fontSize: 13, color: 'rgba(255,255,255,0.3)' }}>EUDI Verifier — Hosted in France · © 2026</span>
          </div>
          <div style={{ display: 'flex', gap: 24 }}>
            {['Privacy','Terms','Docs'].map(l => (
              <a key={l} href="#" style={{ fontSize: 13, color: 'rgba(255,255,255,0.2)', textDecoration: 'none' }}>{l}</a>
            ))}
          </div>
        </div>
      </footer>

    </div>
  )
}
