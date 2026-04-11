import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom'
import Sidebar from './components/layout/Sidebar'
import TopBar from './components/layout/TopBar'
import ApiKeysScreen from './screens/ApiKeysScreen'
import VerificationLogScreen from './screens/VerificationLogScreen'
import WebhookScreen from './screens/WebhookScreen'

export default function App() {
  return (
    <BrowserRouter>
      <div className="flex h-full bg-bg-primary">
        <Sidebar />
        <div className="flex flex-col flex-1 min-w-0 overflow-hidden">
          <TopBar />
          <main className="flex-1 overflow-y-auto p-6 lg:p-8">
            <Routes>
              <Route path="/" element={<Navigate to="/api-keys" replace />} />
              <Route path="/api-keys" element={<ApiKeysScreen />} />
              <Route path="/verification-log" element={<VerificationLogScreen />} />
              <Route path="/webhook" element={<WebhookScreen />} />
            </Routes>
          </main>
        </div>
      </div>
    </BrowserRouter>
  )
}
