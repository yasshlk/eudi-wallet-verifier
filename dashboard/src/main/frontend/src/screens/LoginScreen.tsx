import { useState } from 'react'
import { useNavigate, Link } from 'react-router-dom'

export default function LoginScreen() {
  const navigate = useNavigate()
  const [apiKey, setApiKey] = useState('')
  const [error, setError] = useState<string | null>(null)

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
    <div className="min-h-screen bg-[#0a0e1a] flex items-center justify-center px-4">
      <div className="w-full max-w-sm">
        {/* Logo mark */}
        <div className="flex flex-col items-center mb-8">
          <div className="w-12 h-12 rounded-xl bg-emerald-900/40 border border-emerald-700/40 flex items-center justify-center mb-4">
            <svg
              width="22"
              height="22"
              viewBox="0 0 24 24"
              fill="none"
              stroke="#10b981"
              strokeWidth="2"
              strokeLinecap="round"
              strokeLinejoin="round"
              aria-hidden="true"
            >
              <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" />
            </svg>
          </div>
          <h1 className="text-lg font-semibold text-white tracking-tight">EUDI Verifier</h1>
          <p className="text-sm text-white/40 mt-1">Connect with your API key</p>
        </div>

        {/* Card */}
        <div className="bg-white/[0.04] border border-white/10 rounded-2xl p-6 backdrop-blur-sm">
          <div className="mb-4">
            <label
              htmlFor="api-key-input"
              className="block text-xs font-medium text-white/50 uppercase tracking-widest mb-2"
            >
              API Key
            </label>
            <input
              id="api-key-input"
              type="password"
              value={apiKey}
              onChange={(e) => {
                setApiKey(e.target.value)
                if (error) setError(null)
              }}
              onKeyDown={handleKeyDown}
              placeholder="sk_live_… or sk_test_…"
              autoComplete="off"
              autoFocus
              className={`w-full h-10 px-3.5 rounded-lg bg-white/[0.06] border text-white text-sm placeholder:text-white/20 focus:outline-none focus:ring-1 transition-colors ${
                error
                  ? 'border-red-500/50 focus:border-red-400 focus:ring-red-400/20'
                  : 'border-white/10 focus:border-emerald-500/60 focus:ring-emerald-500/20'
              }`}
            />
            {error && (
              <p className="mt-1.5 text-xs text-red-400">{error}</p>
            )}
          </div>

          <button
            onClick={handleConnect}
            className="w-full h-10 rounded-lg bg-emerald-600 hover:bg-emerald-500 active:bg-emerald-700 text-white text-sm font-semibold transition-colors"
          >
            Connect
          </button>
        </div>

        {/* Privacy note */}
        <p className="text-center text-xs text-white/25 mt-4 leading-relaxed">
          Your key is stored locally and never sent to our servers
        </p>

        {/* Sign up link */}
        <p className="text-center text-xs text-white/30 mt-3">
          No account yet?{' '}
          <Link to="/signup" className="text-emerald-400 hover:text-emerald-300 transition-colors">
            Create one free
          </Link>
        </p>
      </div>
    </div>
  )
}
