import { createContext, useContext, useState, useCallback, type ReactNode } from 'react'

interface AdminAuthContextValue {
  adminToken: string | null
  isAuthenticated: boolean
  login: (key: string) => Promise<boolean>
  logout: () => void
}

const AdminAuthContext = createContext<AdminAuthContextValue | null>(null)

const SESSION_STORAGE_KEY = 'admin_token'

async function hashKey(key: string): Promise<string> {
  const encoder = new TextEncoder()
  const data = encoder.encode(key)
  const hashBuffer = await crypto.subtle.digest('SHA-256', data)
  const hashArray = Array.from(new Uint8Array(hashBuffer))
  return hashArray.map((b) => b.toString(16).padStart(2, '0')).join('')
}

export function AdminAuthProvider({ children }: { children: ReactNode }) {
  const [adminToken, setAdminToken] = useState<string | null>(() => {
    return sessionStorage.getItem(SESSION_STORAGE_KEY)
  })

  const login = useCallback(async (key: string): Promise<boolean> => {
    const hashed = await hashKey(key)
    setAdminToken(hashed)
    sessionStorage.setItem(SESSION_STORAGE_KEY, hashed)
    return true
  }, [])

  const logout = useCallback(() => {
    setAdminToken(null)
    sessionStorage.removeItem(SESSION_STORAGE_KEY)
  }, [])

  return (
    <AdminAuthContext.Provider
      value={{
        adminToken,
        isAuthenticated: adminToken !== null,
        login,
        logout,
      }}
    >
      {children}
    </AdminAuthContext.Provider>
  )
}

export function useAdminAuth(): AdminAuthContextValue {
  const ctx = useContext(AdminAuthContext)
  if (!ctx) {
    throw new Error('useAdminAuth must be used within AdminAuthProvider')
  }
  return ctx
}
