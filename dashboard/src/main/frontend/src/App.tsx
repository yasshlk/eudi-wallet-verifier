import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom'
import { AdminAuthProvider } from './contexts/AdminAuthContext'
import Sidebar from './components/layout/Sidebar'
import TopBar from './components/layout/TopBar'
import LandingScreen from './screens/LandingScreen'
import LoginScreen from './screens/LoginScreen'
import SignupScreen from './screens/SignupScreen'
import OverviewScreen from './screens/OverviewScreen'
import ApiKeysScreen from './screens/ApiKeysScreen'
import VerificationLogScreen from './screens/VerificationLogScreen'
import WebhookScreen from './screens/WebhookScreen'
import AuditExportScreen from './screens/AuditExportScreen'
import BillingScreen from './screens/BillingScreen'
import SandboxScreen from './screens/SandboxScreen'
import AdminTenantsScreen from './screens/admin/AdminTenantsScreen'
import AdminTenantDetailScreen from './screens/admin/AdminTenantDetailScreen'
import AdminUsageOverviewScreen from './screens/admin/AdminUsageOverviewScreen'
import ConformanceCheckerScreen from './screens/ConformanceCheckerScreen'

// ── Auth guard ─────────────────────────────────────────────────────────────────

function ProtectedRoute({ children }: { children: React.ReactNode }) {
  const key = localStorage.getItem('eudi_api_key')
  if (!key) return <Navigate to="/login" replace />
  return <>{children}</>
}

// ── App ────────────────────────────────────────────────────────────────────────

export default function App() {
  return (
    <BrowserRouter>
      <AdminAuthProvider>
        <Routes>

          {/* ── Public routes ──────────────────────────────────────────── */}
          <Route path="/" element={<LandingScreen />} />
          <Route path="/login" element={<LoginScreen />} />
          <Route path="/signup" element={<SignupScreen />} />
          <Route path="/tools/conformance" element={<ConformanceCheckerScreen />} />

          {/* ── Dashboard — requires API key ───────────────────────────── */}
          <Route
            path="/dashboard/*"
            element={
              <ProtectedRoute>
                <div className="flex h-full bg-bg-primary">
                  <Sidebar />
                  <div className="flex flex-col flex-1 min-w-0 overflow-hidden">
                    <TopBar />
                    <main className="flex-1 overflow-y-auto p-6 lg:p-8">
                      <Routes>
                        <Route path="/" element={<OverviewScreen />} />
                        <Route path="/api-keys" element={<ApiKeysScreen />} />
                        <Route path="/verification-log" element={<VerificationLogScreen />} />
                        <Route path="/webhook" element={<WebhookScreen />} />
                        <Route path="/audit-export" element={<AuditExportScreen />} />
                        <Route path="/billing" element={<BillingScreen />} />
                        <Route path="/sandbox" element={<SandboxScreen />} />
                        {/* Admin */}
                        <Route path="/admin" element={<Navigate to="/dashboard/admin/tenants" replace />} />
                        <Route path="/admin/tenants" element={<AdminTenantsScreen />} />
                        <Route path="/admin/tenants/:id" element={<AdminTenantDetailScreen />} />
                        <Route path="/admin/usage" element={<AdminUsageOverviewScreen />} />
                      </Routes>
                    </main>
                  </div>
                </div>
              </ProtectedRoute>
            }
          />

          {/* Legacy redirects — old routes still work */}
          <Route path="/api-keys" element={<Navigate to="/dashboard/api-keys" replace />} />
          <Route path="/verification-log" element={<Navigate to="/dashboard/verification-log" replace />} />
          <Route path="/webhook" element={<Navigate to="/dashboard/webhook" replace />} />
          <Route path="/audit-export" element={<Navigate to="/dashboard/audit-export" replace />} />
          <Route path="/billing" element={<Navigate to="/dashboard/billing" replace />} />
          <Route path="/sandbox" element={<Navigate to="/dashboard/sandbox" replace />} />
          <Route path="/admin/*" element={<Navigate to="/dashboard/admin/tenants" replace />} />

        </Routes>
      </AdminAuthProvider>
    </BrowserRouter>
  )
}
