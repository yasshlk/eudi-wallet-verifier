import { useState } from 'react'
import { NavLink, useLocation } from 'react-router-dom'

interface NavItem {
  path: string
  label: string
  icon: React.ReactNode
}

function KeyIcon() {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.75" strokeLinecap="round" strokeLinejoin="round">
      <circle cx="7.5" cy="15.5" r="5.5" />
      <path d="M21 2l-9.6 9.6" />
      <path d="M15.5 7.5l3 3" />
      <path d="M18 5l3 3" />
    </svg>
  )
}

function LogIcon() {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.75" strokeLinecap="round" strokeLinejoin="round">
      <path d="M9 12h6M9 8h6M9 16h4" />
      <path d="M5 3H19a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z" />
    </svg>
  )
}

function WebhookIcon() {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.75" strokeLinecap="round" strokeLinejoin="round">
      <path d="M18 16.98h-5.99c-1.1 0-1.95.68-2.49 1.66C9 19.96 7.69 21 6 21c-2.21 0-4-1.79-4-4a4 4 0 0 1 4-4h1" />
      <path d="M6 7.02h5.99c1.1 0 1.95-.68 2.49-1.66C15 4.04 16.31 3 18 3c2.21 0 4 1.79 4 4a4 4 0 0 1-4 4h-1" />
    </svg>
  )
}

function ChevronIcon({ collapsed }: { collapsed: boolean }) {
  return (
    <svg
      width="16"
      height="16"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="2"
      strokeLinecap="round"
      strokeLinejoin="round"
      style={{ transform: collapsed ? 'rotate(180deg)' : 'rotate(0deg)', transition: 'transform 0.2s ease' }}
    >
      <path d="M15 18l-6-6 6-6" />
    </svg>
  )
}

const navItems: NavItem[] = [
  { path: '/api-keys', label: 'API Keys', icon: <KeyIcon /> },
  { path: '/verification-log', label: 'Verification Log', icon: <LogIcon /> },
  { path: '/webhook', label: 'Webhook Config', icon: <WebhookIcon /> },
]

export default function Sidebar() {
  const [collapsed, setCollapsed] = useState(false)
  const location = useLocation()

  return (
    <>
      {/* Mobile overlay */}
      <div
        className={`fixed inset-0 bg-black/60 z-20 lg:hidden transition-opacity duration-200 ${
          collapsed ? 'opacity-0 pointer-events-none' : 'opacity-100'
        }`}
        onClick={() => setCollapsed(true)}
        aria-hidden="true"
      />

      <aside
        className={`
          flex flex-col bg-bg-surface border-r border-border-subtle
          transition-all duration-300 ease-out
          ${collapsed ? 'w-16' : 'w-60'}
          fixed lg:relative z-30 h-full lg:h-auto
          ${collapsed ? '-translate-x-full lg:translate-x-0' : 'translate-x-0'}
        `}
        aria-label="Main navigation"
      >
        {/* Logo area */}
        <div className={`flex items-center h-16 border-b border-border-subtle px-4 ${collapsed ? 'justify-center' : 'justify-between'}`}>
          {!collapsed && (
            <div className="flex items-center gap-2.5 min-w-0">
              <div className="w-7 h-7 rounded-md bg-accent-dim border border-accent/30 flex items-center justify-center flex-shrink-0">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#10b981" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
                  <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" />
                </svg>
              </div>
              <span className="font-semibold text-sm text-text-primary tracking-wide truncate">
                EUDI Verifier
              </span>
            </div>
          )}
          {collapsed && (
            <div className="w-7 h-7 rounded-md bg-accent-dim border border-accent/30 flex items-center justify-center">
              <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#10b981" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
                <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" />
              </svg>
            </div>
          )}
          {!collapsed && (
            <button
              onClick={() => setCollapsed(true)}
              className="text-text-muted hover:text-text-primary transition-colors p-1 rounded"
              aria-label="Collapse sidebar"
            >
              <ChevronIcon collapsed={false} />
            </button>
          )}
        </div>

        {/* Nav items */}
        <nav className="flex-1 py-4 px-2 space-y-1" aria-label="Primary">
          {navItems.map((item) => {
            const isActive = location.pathname === item.path
            return (
              <NavLink
                key={item.path}
                to={item.path}
                title={collapsed ? item.label : undefined}
                className={`
                  flex items-center gap-3 px-3 py-2.5 rounded-md text-sm font-medium
                  transition-all duration-150 group relative
                  ${isActive
                    ? 'bg-accent-dim text-accent border border-accent/20'
                    : 'text-text-muted hover:text-text-primary hover:bg-bg-hover'
                  }
                  ${collapsed ? 'justify-center' : ''}
                `}
              >
                <span className={`flex-shrink-0 ${isActive ? 'text-accent' : ''}`}>
                  {item.icon}
                </span>
                {!collapsed && (
                  <span className="truncate">{item.label}</span>
                )}
                {isActive && !collapsed && (
                  <span className="ml-auto w-1.5 h-1.5 rounded-full bg-accent flex-shrink-0" />
                )}
                {/* Tooltip when collapsed */}
                {collapsed && (
                  <span className="absolute left-full ml-2 px-2 py-1 bg-bg-hover text-text-primary text-xs rounded whitespace-nowrap opacity-0 group-hover:opacity-100 transition-opacity pointer-events-none z-50 border border-border-subtle">
                    {item.label}
                  </span>
                )}
              </NavLink>
            )
          })}
        </nav>

        {/* Expand button when collapsed */}
        {collapsed && (
          <div className="py-4 px-2 border-t border-border-subtle">
            <button
              onClick={() => setCollapsed(false)}
              className="w-full flex items-center justify-center p-2 rounded-md text-text-muted hover:text-text-primary hover:bg-bg-hover transition-colors"
              aria-label="Expand sidebar"
            >
              <ChevronIcon collapsed={true} />
            </button>
          </div>
        )}
      </aside>

      {/* Mobile toggle button */}
      <button
        className="lg:hidden fixed bottom-4 left-4 z-40 w-10 h-10 rounded-full bg-accent flex items-center justify-center shadow-lg"
        onClick={() => setCollapsed(false)}
        aria-label="Open navigation"
      >
        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="white" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
          <line x1="3" y1="12" x2="21" y2="12" />
          <line x1="3" y1="6" x2="21" y2="6" />
          <line x1="3" y1="18" x2="21" y2="18" />
        </svg>
      </button>
    </>
  )
}
