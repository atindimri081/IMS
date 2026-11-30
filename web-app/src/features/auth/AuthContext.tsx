import React, { createContext, useContext, useState, useEffect } from "react"
import { api, type User } from "../../lib/api"

interface AuthContextType {
  user: User | null
  token: string | null
  isAuthenticated: boolean
  isSuperAdmin: boolean
  isAdmin: boolean
  isLoading: boolean
  login: (credentials: { username: string; password: string }) => Promise<void>
  logout: () => void
  refreshUser: () => Promise<void>
}

const AuthContext = createContext<AuthContextType | undefined>(undefined)

const TOKEN_KEY = "ims_auth_token"
const USER_KEY = "ims_auth_user"

export const AuthProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [token, setToken] = useState<string | null>(() => localStorage.getItem(TOKEN_KEY))
  const [user, setUser] = useState<User | null>(() => {
    const saved = localStorage.getItem(USER_KEY)
    if (saved) {
      try {
        return JSON.parse(saved)
      } catch {
        return null
      }
    }
    return null
  })
  const [isLoading, setIsLoading] = useState<boolean>(true)

  // Validate token on mount
  useEffect(() => {
    async function verifyAuth() {
      const storedToken = localStorage.getItem(TOKEN_KEY)
      if (storedToken) {
        try {
          const res = await api.getMe()
          setUser(res.user)
          localStorage.setItem(USER_KEY, JSON.stringify(res.user))
        } catch {
          // Token invalid or expired
          logout()
        }
      }
      setIsLoading(false)
    }

    verifyAuth()

    const handleUnauthorized = () => {
      logout()
    }

    window.addEventListener("ims:unauthorized", handleUnauthorized)
    return () => window.removeEventListener("ims:unauthorized", handleUnauthorized)
  }, [])

  const login = async (credentials: { username: string; password: string }) => {
    const res = await api.login(credentials)
    setToken(res.token)
    setUser(res.user)
    localStorage.setItem(TOKEN_KEY, res.token)
    localStorage.setItem(USER_KEY, JSON.stringify(res.user))
  }

  const logout = () => {
    setToken(null)
    setUser(null)
    localStorage.removeItem(TOKEN_KEY)
    localStorage.removeItem(USER_KEY)
  }

  const refreshUser = async () => {
    if (token) {
      try {
        const res = await api.getMe()
        setUser(res.user)
        localStorage.setItem(USER_KEY, JSON.stringify(res.user))
      } catch {
        logout()
      }
    }
  }

  const isSuperAdmin = user?.role === "SUPERADMIN"
  const isAdmin = user?.role === "ADMIN" || isSuperAdmin
  const isAuthenticated = !!token && !!user

  return (
    <AuthContext.Provider
      value={{
        user,
        token,
        isAuthenticated,
        isSuperAdmin,
        isAdmin,
        isLoading,
        login,
        logout,
        refreshUser,
      }}
    >
      {children}
    </AuthContext.Provider>
  )
}

export function useAuth(): AuthContextType {
  const context = useContext(AuthContext)
  if (!context) {
    throw new Error("useAuth must be used within an AuthProvider")
  }
  return context
}
