import { useState, useEffect, useRef } from 'react'
import { createPortal } from 'react-dom'
import { useNavigate } from 'react-router-dom'
import { useAdminAuth } from '../../contexts/AdminAuthContext'
import Button from '../ui/Button'

interface AdminLoginModalProps {
  open: boolean
  onClose: () => void
}

function LockIcon() {
  return (
    <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.75" strokeLinecap="round" strokeLinejoin="round">
      <rect x="3" y="11" width="18" height="11" rx="2" ry="2" />
      <path d="M7 11V7a5 5 0 0 1 10 0v4" />
    </svg>
  )
}

export default function AdminLoginModal({ open, onClose }: AdminLoginModalProps) {
  const [key, setKey] = useState('')
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)
  const { login } = useAdminAuth()
  const navigate = useNavigate()
  const inputRef = useRef<HTMLInputElement>(null)
  const overlayRef = useRef<HTMLDivElement>(null)

  useEffect(() => {
    if (!open) return

    const handleKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        onClose()
        navigate(-1)
      }
    }
    document.addEventListener('keydown', handleKey)
    document.body.style.overflow = 'hidden'
    const t = setTimeout(() => inputRef.current?.focus(), 50)

    return () => {
      document.removeEventListener('keydown', handleKey)
      document.body.style.overflow = ''
      clearTimeout(t)
    }
  }, [open, onClose, navigate])

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault()
    if (!key.trim()) {
      setError('Admin API Key is required.')
      return
    }
    setLoading(true)
    setError('')
    try {
      await login(key.trim())
      setKey('')
      onClose()
      navigate('/admin/tenants')
    } catch {
      setError('Authentication failed. Please try again.')
    } finally {
      setLoading(false)
    }
  }

  if (!open) return null

  return createPortal(
    <div
      ref={overlayRef}
      className="fixed inset-0 z-50 flex items-center justify-center p-4 animate-fade-in"
      role="dialog"
      aria-modal="true"
      aria-labelledby="admin-login-title"
      onClick={(e) => {
        if (e.target === overlayRef.current) {
          onClose()
          navigate(-1)
        }
      }}
    >
      {/* Backdrop */}
      <div className="absolute inset-0 bg-black/80 backdrop-blur-sm" />

      {/* Card */}
      <div className="relative w-full max-w-sm bg-bg-surface border border-white/5 rounded-xl shadow-2xl animate-fade-in">
        {/* Header */}
        <div className="flex flex-col items-center gap-3 px-6 pt-8 pb-5">
          <div className="w-11 h-11 rounded-full bg-accent/10 border border-accent/20 flex items-center justify-center text-accent">
            <LockIcon />
          </div>
          <div className="text-center">
            <h2 id="admin-login-title" className="text-base font-semibold text-text-primary tracking-tight">
              Admin Access
            </h2>
            <p className="text-xs text-text-muted mt-1">
              Enter your admin API key to continue. Press ESC to cancel.
            </p>
          </div>
        </div>

        {/* Form */}
        <form onSubmit={handleSubmit} className="px-6 pb-7 space-y-4">
          <div>
            <label htmlFor="admin-api-key" className="block text-xs font-medium text-text-muted uppercase tracking-widest mb-2">
              Admin API Key
            </label>
            <input
              ref={inputRef}
              id="admin-api-key"
              type="password"
              value={key}
              onChange={(e) => {
                setKey(e.target.value)
                if (error) setError('')
              }}
              placeholder="••••••••••••••••••••••"
              autoComplete="current-password"
              className="w-full h-9 px-3 rounded-md bg-bg-primary border border-border-subtle text-text-primary text-sm placeholder:text-text-muted/40 focus:outline-none focus:border-accent/60 focus:ring-1 focus:ring-accent/30 transition-colors font-mono"
            />
            {error && (
              <p className="mt-1.5 text-xs text-danger">{error}</p>
            )}
          </div>

          <Button
            type="submit"
            variant="primary"
            className="w-full justify-center"
            loading={loading}
            disabled={!key.trim()}
          >
            Sign In
          </Button>
        </form>
      </div>
    </div>,
    document.body,
  )
}
