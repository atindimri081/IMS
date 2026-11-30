import React, { useState } from "react"
import { Shield, Lock, User, AlertCircle, ArrowRight, CheckCircle2 } from "lucide-react"
import { useAuth } from "./AuthContext"

export const LoginScreen: React.FC = () => {
  const { login } = useAuth()
  const [username, setUsername] = useState("")
  const [password, setPassword] = useState("")
  const [error, setError] = useState<string | null>(null)
  const [isSubmitting, setIsSubmitting] = useState(false)

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault()
    if (!username.trim() || !password) {
      setError("Please enter both username and password")
      return
    }

    setError(null)
    setIsSubmitting(true)

    try {
      await login({ username: username.trim(), password })
    } catch (err: any) {
      setError(err.message || "Failed to log in. Please check credentials.")
    } finally {
      setIsSubmitting(false)
    }
  }

  const fillCredentials = (u: string, p: string) => {
    setUsername(u)
    setPassword(p)
    setError(null)
  }

  return (
    <div className="min-h-screen w-screen flex flex-col justify-center items-center bg-[#151916] text-[#E5E2DA] p-4 relative overflow-hidden select-none">
      {/* Background Accent Gradients */}
      <div className="absolute -top-40 -left-40 w-96 h-96 bg-emerald-950/40 rounded-full blur-3xl pointer-events-none" />
      <div className="absolute -bottom-40 -right-40 w-96 h-96 bg-[#2D5A43]/20 rounded-full blur-3xl pointer-events-none" />

      {/* Main Container */}
      <div className="w-full max-w-md bg-[#1F2421] border border-[#35332E] rounded-2xl shadow-2xl p-8 relative z-10">
        {/* Brand Header */}
        <div className="text-center mb-8">
          <div className="w-14 h-14 mx-auto rounded-xl bg-gradient-to-br from-[#2D5A43] to-[#1C3B2C] border border-[#4A7C62] flex items-center justify-center text-white shadow-lg mb-4">
            <Shield className="w-7 h-7 text-emerald-300" />
          </div>
          <h1 className="text-xl font-bold text-white tracking-tight">
            IMS Enterprise Portal
          </h1>
          <p className="text-xs text-[#A39E93] mt-1.5 font-normal">
            Industrial Mould Supplies &bull; Masters & User Administration
          </p>
        </div>

        {/* Error Alert */}
        {error && (
          <div className="mb-6 p-3.5 rounded-lg bg-red-950/40 border border-red-800/60 text-red-200 text-xs flex items-start gap-2.5">
            <AlertCircle className="w-4 h-4 text-red-400 shrink-0 mt-0.5" />
            <span className="leading-relaxed">{error}</span>
          </div>
        )}

        {/* Login Form */}
        <form onSubmit={handleSubmit} className="space-y-4">
          <div>
            <label className="block text-xs font-medium text-[#C6C0B2] mb-1.5">
              Username or Email
            </label>
            <div className="relative">
              <User className="w-4 h-4 absolute left-3.5 top-1/2 -translate-y-1/2 text-[#7E7A71]" />
              <input
                type="text"
                value={username}
                onChange={(e) => setUsername(e.target.value)}
                placeholder="superadmin"
                className="w-full bg-[#171A18] border border-[#3D3B35] rounded-lg pl-10 pr-3.5 py-2.5 text-xs text-white placeholder-[#5E5B53] focus:outline-none focus:border-[#4A7C62] focus:ring-1 focus:ring-[#4A7C62] transition-colors"
                autoFocus
              />
            </div>
          </div>

          <div>
            <label className="block text-xs font-medium text-[#C6C0B2] mb-1.5">
              Password
            </label>
            <div className="relative">
              <Lock className="w-4 h-4 absolute left-3.5 top-1/2 -translate-y-1/2 text-[#7E7A71]" />
              <input
                type="password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                placeholder="&bull;&bull;&bull;&bull;&bull;&bull;&bull;&bull;"
                className="w-full bg-[#171A18] border border-[#3D3B35] rounded-lg pl-10 pr-3.5 py-2.5 text-xs text-white placeholder-[#5E5B53] focus:outline-none focus:border-[#4A7C62] focus:ring-1 focus:ring-[#4A7C62] transition-colors"
              />
            </div>
          </div>

          <button
            type="submit"
            disabled={isSubmitting}
            className="w-full mt-2 py-3 px-4 rounded-lg bg-[#2D5A43] hover:bg-[#386F53] active:bg-[#254C37] text-white font-semibold text-xs tracking-wide shadow-md transition-all flex items-center justify-center gap-2 disabled:opacity-50 cursor-pointer"
          >
            {isSubmitting ? (
              <span>Authenticating...</span>
            ) : (
              <>
                <span>Sign In to Workspace</span>
                <ArrowRight className="w-4 h-4" />
              </>
            )}
          </button>
        </form>

        {/* Quick Demo Access Credentials */}
        <div className="mt-8 pt-6 border-t border-[#35332E]">
          <p className="text-[11px] font-medium text-[#A39E93] text-center mb-3">
            Quick Fill Demo Accounts:
          </p>
          <div className="grid grid-cols-2 gap-2.5">
            <button
              type="button"
              onClick={() => fillCredentials("superadmin", "SuperAdmin@2026")}
              className="p-2.5 rounded-lg bg-[#242825] border border-[#3D443F] hover:border-amber-500/50 text-left transition-colors cursor-pointer group"
            >
              <div className="flex items-center justify-between">
                <span className="text-[11px] font-semibold text-amber-300">
                  Superadmin
                </span>
                <CheckCircle2 className="w-3.5 h-3.5 text-amber-400 opacity-0 group-hover:opacity-100 transition-opacity" />
              </div>
              <p className="text-[10px] text-[#8C887E] mt-0.5 truncate">
                Full Masters & User Control
              </p>
            </button>

            <button
              type="button"
              onClick={() => fillCredentials("operator", "Operator@2026")}
              className="p-2.5 rounded-lg bg-[#242825] border border-[#3D443F] hover:border-emerald-500/50 text-left transition-colors cursor-pointer group"
            >
              <div className="flex items-center justify-between">
                <span className="text-[11px] font-semibold text-emerald-300">
                  Staff Operator
                </span>
                <CheckCircle2 className="w-3.5 h-3.5 text-emerald-400 opacity-0 group-hover:opacity-100 transition-opacity" />
              </div>
              <p className="text-[10px] text-[#8C887E] mt-0.5 truncate">
                Billing & Store Operations
              </p>
            </button>
          </div>
        </div>
      </div>

      {/* Security Footer */}
      <div className="mt-6 text-center text-[11px] text-[#6E6B63] flex items-center gap-1.5 z-10">
        <Lock className="w-3.5 h-3.5 text-[#5A5852]" />
        <span>PostgreSQL Secured Session &bull; RBAC Protected &bull; IMS 2026</span>
      </div>
    </div>
  )
}
