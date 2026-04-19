import { useState } from 'react'
import { NavLink, useLocation, useNavigate } from 'react-router-dom'
import { useAdminAuth } from '../../contexts/AdminAuthContext'
import AdminLoginModal from '../admin/AdminLoginModal'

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

function AuditExportIcon() {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.75" strokeLinecap="round" strokeLinejoin="round">
      <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z" />
      <polyline points="14 2 14 8 20 8" />
      <path d="M12 18v-6" />
      <polyline points="9 15 12 18 15 15" />
    </svg>
  )
}

function SandboxIcon() {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.75" strokeLinecap="round" strokeLinejoin="round">
      <path d="M9 3H5a2 2 0 0 0-2 2v4m6-6h10a2 2 0 0 1 2 2v4M9 3v18m0 0h10a2 2 0 0 0 2-2v-4M9 21H5a2 2 0 0 1-2-2v-4m0 0h18" />
    </svg>
  )
}

function BillingIcon() {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.75" strokeLinecap="round" strokeLinejoin="round">
      <rect x="1" y="4" width="22" height="16" rx="2" ry="2" />
      <line x1="1" y1="10" x2="23" y2="10" />
    </svg>
  )
}

function TenantsIcon() {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.75" strokeLinecap="round" strokeLinejoin="round">
      <path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2" />
      <circle cx="9" cy="7" r="4" />
      <path d="M23 21v-2a4 4 0 0 0-3-3.87" />
      <path d="M16 3.13a4 4 0 0 1 0 7.75" />
    </svg>
  )
}

function UsageOverviewIcon() {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.75" strokeLinecap="round" strokeLinejoin="round">
      <line x1="18" y1="20" x2="18" y2="10" />
      <line x1="12" y1="20" x2="12" y2="4" />
      <line x1="6" y1="20" x2="6" y2="14" />
    </svg>
  )
}

function LockIcon() {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.75" strokeLinecap="round" strokeLinejoin="round">
      <rect x="3" y="11" width="18" height="11" rx="2" ry="2" />
      <path d="M7 11V7a5 5 0 0 1 10 0v4" />
    </svg>
  )
}

function OverviewIcon() {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.75" strokeLinecap="round" strokeLinejoin="round">
      <rect x="3" y="3" width="7" height="7" rx="1" />
      <rect x="14" y="3" width="7" height="7" rx="1" />
      <rect x="3" y="14" width="7" height="7" rx="1" />
      <rect x="14" y="14" width="7" height="7" rx="1" />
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
  { path: '/', label: 'Overview', icon: <OverviewIcon /> },
  { path: '/api-keys', label: 'API Keys', icon: <KeyIcon /> },
  { path: '/verification-log', label: 'Verification Log', icon: <LogIcon /> },
  { path: '/audit-export', label: 'Audit Export', icon: <AuditExportIcon /> },
  { path: '/webhook', label: 'Webhook Config', icon: <WebhookIcon /> },
  { path: '/billing', label: 'Billing', icon: <BillingIcon /> },
  { path: '/sandbox', label: 'Sandbox', icon: <SandboxIcon /> },
]

const adminNavItems: NavItem[] = [
  { path: '/admin/tenants', label: 'Tenants', icon: <TenantsIcon /> },
  { path: '/admin/usage', label: 'Usage Overview', icon: <UsageOverviewIcon /> },
]

export default function Sidebar() {
  const [collapsed, setCollapsed] = useState(false)
  const [loginOpen, setLoginOpen] = useState(false)
  const location = useLocation()
  const navigate = useNavigate()
  const { isAuthenticated, logout } = useAdminAuth()
  const isAdminRoute = location.pathname.startsWith('/admin')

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
        <nav className="flex-1 py-4 px-2 space-y-1 overflow-y-auto" aria-label="Primary">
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
                {collapsed && (
                  <span className="absolute left-full ml-2 px-2 py-1 bg-bg-hover text-text-primary text-xs rounded whitespace-nowrap opacity-0 group-hover:opacity-100 transition-opacity pointer-events-none z-50 border border-border-subtle">
                    {item.label}
                  </span>
                )}
              </NavLink>
            )
          })}

          {/* Admin section */}
          <div className="pt-4 mt-2 border-t border-white/[0.06]">
            {!collapsed && (
              <p className="px-3 mb-2 text-[10px] font-semibold text-text-muted/50 uppercase tracking-widest select-none">
                Admin
              </p>
            )}

            {isAuthenticated ? (
              <>
                {adminNavItems.map((item) => {
                  const isActive = location.pathname.startsWith(item.path)
                  return (
                    <NavLink
                      key={item.path}
                      to={item.path}
                      title={collapsed ? item.label : undefined}
                      className={`
                        flex items-center gap-3 px-3 py-2.5 rounded-md text-sm font-medium
                        transition-all duration-150 group relative
                        ${isActive
                          ? 'bg-accent-dim/60 text-accent/90 border border-accent/15'
                          : 'text-text-muted hover:text-text-primary hover:bg-bg-hover'
                        }
                        ${collapsed ? 'justify-center' : ''}
                      `}
                    >
                      <span className={`flex-shrink-0 ${isActive ? 'text-accent/80' : ''}`}>
                        {item.icon}
                      </span>
                      {!collapsed && <span className="truncate">{item.label}</span>}
                      {isActive && !collapsed && (
                        <span className="ml-auto w-1.5 h-1.5 rounded-full bg-accent/70 flex-shrink-0" />
                      )}
                      {collapsed && (
                        <span className="absolute left-full ml-2 px-2 py-1 bg-bg-hover text-text-primary text-xs rounded whitespace-nowrap opacity-0 group-hover:opacity-100 transition-opacity pointer-events-none z-50 border border-border-subtle">
                          {item.label}
                        </span>
                      )}
                    </NavLink>
                  )
                })}
                {/* Logout */}
                {!collapsed && (
                  <button
                    onClick={() => { logout(); if (isAdminRoute) navigate('/api-keys') }}
                    className="w-full flex items-center gap-3 px-3 py-2.5 rounded-md text-sm font-medium text-text-muted/60 hover:text-red-400 hover:bg-red-500/[0.06] transition-colors mt-0.5"
                  >
                    <LockIcon />
                    <span className="truncate">Sign out admin</span>
                  </button>
                )}
              </>
            ) : (
              <button
                onClick={() => setLoginOpen(true)}
                title={collapsed ? 'Admin login' : undefined}
                className={`
                  w-full flex items-center gap-3 px-3 py-2.5 rounded-md text-sm font-medium
                  text-text-muted/50 hover:text-text-muted hover:bg-bg-hover transition-colors
                  ${collapsed ? 'justify-center' : ''}
                `}
              >
                <LockIcon />
                {!collapsed && <span className="truncate">Admin</span>}
                {collapsed && (
                  <span className="absolute left-full ml-2 px-2 py-1 bg-bg-hover text-text-primary text-xs rounded whitespace-nowrap opacity-0 group-hover:opacity-100 transition-opacity pointer-events-none z-50 border border-border-subtle">
                    Admin login
                  </span>
                )}
              </button>
            )}
          </div>
        </nav>

        {/* Sign out — clears API key and redirects to /login */}
        <div className="px-2 pb-2 border-t border-border-subtle pt-2">
          <button
            onClick={() => {
              localStorage.removeItem('eudi_api_key')
              window.location.href = '/login'
            }}
            title={collapsed ? 'Sign out' : undefined}
            className={`
              w-full flex items-center gap-3 px-3 py-2.5 rounded-md text-sm font-medium
              text-text-muted/50 hover:text-red-400 hover:bg-red-500/[0.06] transition-colors
              ${collapsed ? 'justify-center' : ''}
            `}
          >
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.75" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
              <path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4" />
              <polyline points="16 17 21 12 16 7" />
              <line x1="21" y1="12" x2="9" y2="12" />
            </svg>
            {!collapsed && <span className="truncate">Sign out</span>}
          </button>
        </div>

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

      {/* Admin login modal */}
      <AdminLoginModal open={loginOpen} onClose={() => setLoginOpen(false)} />
    </>
  )
}
