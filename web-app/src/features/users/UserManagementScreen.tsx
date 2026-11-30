import React, { useState } from "react"
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query"
import {
  Users,
  UserPlus,
  ShieldCheck,
  Key,
  Search,
  CheckCircle2,
  XCircle,
  X,
  Lock,
  Edit2,
  AlertTriangle,
} from "lucide-react"
import { api, type User } from "../../lib/api"
import { useAuth } from "../auth/AuthContext"
import { cn } from "../../lib/utils"

export const UserManagementScreen: React.FC = () => {
  const queryClient = useQueryClient()
  const { user: currentUser } = useAuth()
  const [search, setSearch] = useState("")

  // Modals state
  const [isAddModalOpen, setIsAddModalOpen] = useState(false)
  const [editingUser, setEditingUser] = useState<User | null>(null)
  const [resetPasswordUser, setResetPasswordUser] = useState<User | null>(null)
  const [newPasswordInput, setNewPasswordInput] = useState("")

  // New user form state
  const [newUser, setNewUser] = useState({
    username: "",
    name: "",
    email: "",
    phone: "",
    password: "",
    role: "USER",
  })
  const [formError, setFormError] = useState<string | null>(null)

  // Fetch Users
  const { data: users = [], isLoading } = useQuery<User[]>({
    queryKey: ["users"],
    queryFn: api.getUsers,
  })

  // Mutations
  const createUserMutation = useMutation({
    mutationFn: (data: typeof newUser) => api.createUser(data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["users"] })
      setIsAddModalOpen(false)
      setNewUser({ username: "", name: "", email: "", phone: "", password: "", role: "USER" })
      setFormError(null)
    },
    onError: (err: any) => {
      setFormError(err.message || "Failed to create user")
    },
  })

  const updateUserMutation = useMutation({
    mutationFn: ({ id, data }: { id: number; data: Partial<User> }) => api.updateUser(id, data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["users"] })
      setEditingUser(null)
    },
  })

  const resetPasswordMutation = useMutation({
    mutationFn: ({ id, newPassword }: { id: number; newPassword: string }) =>
      api.resetUserPassword(id, newPassword),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["users"] })
      setResetPasswordUser(null)
      setNewPasswordInput("")
    },
    onError: (err: any) => {
      alert(err.message || "Failed to reset password")
    },
  })

  const filteredUsers = users.filter((u) => {
    if (!search.trim()) return true
    const q = search.toLowerCase()
    return (
      u.name.toLowerCase().includes(q) ||
      u.username.toLowerCase().includes(q) ||
      (u.email && u.email.toLowerCase().includes(q)) ||
      (u.phone && u.phone.includes(q)) ||
      u.role.toLowerCase().includes(q)
    )
  })

  const handleCreateSubmit = (e: React.FormEvent) => {
    e.preventDefault()
    if (!newUser.username.trim() || !newUser.name.trim() || !newUser.password) {
      setFormError("Username, Full Name, and Password are required")
      return
    }
    if (newUser.password.length < 6) {
      setFormError("Password must be at least 6 characters")
      return
    }
    createUserMutation.mutate(newUser)
  }

  const handleEditSubmit = (e: React.FormEvent) => {
    e.preventDefault()
    if (!editingUser) return
    updateUserMutation.mutate({
      id: editingUser.id,
      data: {
        name: editingUser.name,
        email: editingUser.email,
        phone: editingUser.phone,
        role: editingUser.role,
        is_active: editingUser.is_active,
      },
    })
  }

  const handleResetPasswordSubmit = (e: React.FormEvent) => {
    e.preventDefault()
    if (!resetPasswordUser || newPasswordInput.length < 6) {
      alert("Password must be at least 6 characters")
      return
    }
    resetPasswordMutation.mutate({ id: resetPasswordUser.id, newPassword: newPasswordInput })
  }

  const totalUsers = users.length
  const totalSuperAdmins = users.filter((u) => u.role === "SUPERADMIN").length
  const totalActive = users.filter((u) => u.is_active).length

  return (
    <div className="space-y-6 max-w-7xl mx-auto">
      {/* Header and Add Action */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h2 className="text-xl font-bold text-[#1F2421] tracking-tight flex items-center gap-2">
            <Users className="w-5 h-5 text-[#2D5A43]" />
            <span>User Management & Role Permissions</span>
          </h2>
          <p className="text-xs text-[#66706B] mt-0.5">
            Superadmin administration: create user credentials, configure permissions, and manage mobile app access.
          </p>
        </div>

        <button
          onClick={() => {
            setFormError(null)
            setIsAddModalOpen(true)
          }}
          className="inline-flex items-center gap-2 px-4 py-2.5 rounded-lg bg-[#2D5A43] hover:bg-[#234735] text-white text-xs font-semibold shadow-sm transition-all cursor-pointer shrink-0"
        >
          <UserPlus className="w-4 h-4" />
          <span>Add New User</span>
        </button>
      </div>

      {/* KPI Cards */}
      <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
        <div className="p-4 rounded-xl bg-white border border-[#E5E2DA] shadow-xs">
          <p className="text-xs font-medium text-[#66706B]">Total Accounts</p>
          <p className="text-2xl font-bold text-[#1F2421] mt-1">{totalUsers}</p>
          <p className="text-[11px] text-[#A39E93] mt-0.5">Configured in PostgreSQL</p>
        </div>

        <div className="p-4 rounded-xl bg-white border border-[#E5E2DA] shadow-xs">
          <p className="text-xs font-medium text-[#66706B]">Superadmin Controllers</p>
          <p className="text-2xl font-bold text-amber-700 mt-1">{totalSuperAdmins}</p>
          <p className="text-[11px] text-[#A39E93] mt-0.5">Full Masters & User Permissions</p>
        </div>

        <div className="p-4 rounded-xl bg-white border border-[#E5E2DA] shadow-xs">
          <p className="text-xs font-medium text-[#66706B]">Active Operational Staff</p>
          <p className="text-2xl font-bold text-emerald-700 mt-1">{totalActive}</p>
          <p className="text-[11px] text-[#A39E93] mt-0.5">Able to authenticate on Mobile & Web</p>
        </div>
      </div>

      {/* Search Bar */}
      <div className="bg-white p-3 rounded-xl border border-[#E5E2DA] shadow-xs flex items-center gap-3">
        <Search className="w-4 h-4 text-[#A39E93] shrink-0" />
        <input
          type="text"
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          placeholder="Search by name, username, email, phone or role..."
          className="w-full text-xs bg-transparent focus:outline-none text-[#1F2421] placeholder-[#A39E93]"
        />
        {search && (
          <button onClick={() => setSearch("")} className="text-[#A39E93] hover:text-[#1F2421] text-xs">
            Clear
          </button>
        )}
      </div>

      {/* Users Table */}
      <div className="bg-white rounded-xl border border-[#E5E2DA] shadow-xs overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs border-collapse">
            <thead>
              <tr className="bg-[#FAF9F5] border-b border-[#E5E2DA] text-[#66706B] font-medium uppercase tracking-wider text-[11px]">
                <th className="py-3 px-4">User Details</th>
                <th className="py-3 px-4">Username</th>
                <th className="py-3 px-4">Role Permission</th>
                <th className="py-3 px-4">Contact Info</th>
                <th className="py-3 px-4">Status</th>
                <th className="py-3 px-4 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#E5E2DA]">
              {isLoading ? (
                <tr>
                  <td colSpan={6} className="py-8 text-center text-[#A39E93]">
                    Loading accounts...
                  </td>
                </tr>
              ) : filteredUsers.length === 0 ? (
                <tr>
                  <td colSpan={6} className="py-8 text-center text-[#A39E93]">
                    No users matching criteria.
                  </td>
                </tr>
              ) : (
                filteredUsers.map((u) => {
                  const isCurrent = currentUser?.id === u.id
                  return (
                    <tr key={u.id} className="hover:bg-[#FAF9F5]/60 transition-colors">
                      {/* Name */}
                      <td className="py-3 px-4">
                        <div className="flex items-center gap-2.5">
                          <div className="w-7 h-7 rounded-full bg-[#EAE8E3] text-[#2D5A43] font-bold text-xs flex items-center justify-center shrink-0 border border-[#D5D2C9]">
                            {u.name.charAt(0).toUpperCase()}
                          </div>
                          <div>
                            <div className="font-semibold text-[#1F2421] flex items-center gap-1.5">
                              <span>{u.name}</span>
                              {isCurrent && (
                                <span className="text-[10px] px-1.5 py-0.2 rounded bg-emerald-50 text-emerald-700 border border-emerald-200">
                                  You
                                </span>
                              )}
                            </div>
                            <span className="text-[11px] text-[#A39E93]">ID #{u.id}</span>
                          </div>
                        </div>
                      </td>

                      {/* Username */}
                      <td className="py-3 px-4 font-mono text-[#4A4742]">{u.username}</td>

                      {/* Role */}
                      <td className="py-3 px-4">
                        <span
                          className={cn(
                            "px-2.5 py-1 rounded-full text-[10px] font-semibold border inline-flex items-center gap-1",
                            u.role === "SUPERADMIN"
                              ? "bg-amber-50 text-amber-800 border-amber-300"
                              : u.role === "ADMIN"
                              ? "bg-emerald-50 text-emerald-800 border-emerald-300"
                              : "bg-sky-50 text-sky-800 border-sky-300"
                          )}
                        >
                          <ShieldCheck className="w-3 h-3" />
                          <span>{u.role}</span>
                        </span>
                      </td>

                      {/* Contact */}
                      <td className="py-3 px-4 text-[11px] text-[#66706B]">
                        <div>{u.email || <span className="text-[#A39E93] italic">No email</span>}</div>
                        <div className="text-[10px] text-[#8C887E]">{u.phone || "—"}</div>
                      </td>

                      {/* Status */}
                      <td className="py-3 px-4">
                        <span
                          className={cn(
                            "inline-flex items-center gap-1 text-[11px] font-medium",
                            u.is_active ? "text-emerald-700" : "text-rose-600"
                          )}
                        >
                          {u.is_active ? (
                            <>
                              <CheckCircle2 className="w-3.5 h-3.5 text-emerald-600" />
                              <span>Active</span>
                            </>
                          ) : (
                            <>
                              <XCircle className="w-3.5 h-3.5 text-rose-500" />
                              <span>Suspended</span>
                            </>
                          )}
                        </span>
                      </td>

                      {/* Actions */}
                      <td className="py-3 px-4 text-right">
                        <div className="inline-flex items-center gap-1.5">
                          <button
                            onClick={() => setEditingUser(u)}
                            title="Edit User Profile"
                            className="p-1.5 rounded hover:bg-[#EAE8E3] text-[#66706B] hover:text-[#1F2421] transition-colors cursor-pointer"
                          >
                            <Edit2 className="w-3.5 h-3.5" />
                          </button>

                          <button
                            onClick={() => {
                              setResetPasswordUser(u)
                              setNewPasswordInput("")
                            }}
                            title="Reset User Password"
                            className="p-1.5 rounded hover:bg-[#EAE8E3] text-amber-700 hover:text-amber-900 transition-colors cursor-pointer"
                          >
                            <Key className="w-3.5 h-3.5" />
                          </button>

                          {u.username !== "superadmin" && (
                            <button
                              onClick={() => {
                                const confirmMsg = u.is_active
                                  ? `Are you sure you want to suspend '${u.username}'? They will not be able to log in.`
                                  : `Reactivate account for '${u.username}'?`
                                if (window.confirm(confirmMsg)) {
                                  updateUserMutation.mutate({
                                    id: u.id,
                                    data: { is_active: !u.is_active },
                                  })
                                }
                              }}
                              title={u.is_active ? "Suspend User" : "Activate User"}
                              className={cn(
                                "px-2 py-1 rounded text-[10px] font-medium transition-colors cursor-pointer",
                                u.is_active
                                  ? "bg-rose-50 hover:bg-rose-100 text-rose-700 border border-rose-200"
                                  : "bg-emerald-50 hover:bg-emerald-100 text-emerald-700 border border-emerald-200"
                              )}
                            >
                              {u.is_active ? "Suspend" : "Activate"}
                            </button>
                          )}
                        </div>
                      </td>
                    </tr>
                  )
                })
              )}
            </tbody>
          </table>
        </div>
      </div>

      {/* MODAL: ADD NEW USER */}
      {isAddModalOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4 backdrop-blur-xs">
          <div className="bg-white rounded-2xl border border-[#E5E2DA] shadow-xl w-full max-w-md p-6">
            <div className="flex items-center justify-between pb-3 border-b border-[#E5E2DA]">
              <h3 className="font-bold text-sm text-[#1F2421] flex items-center gap-2">
                <UserPlus className="w-4 h-4 text-[#2D5A43]" />
                <span>Create New User Account</span>
              </h3>
              <button
                onClick={() => setIsAddModalOpen(false)}
                className="text-[#A39E93] hover:text-[#1F2421] cursor-pointer"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            {formError && (
              <div className="mt-4 p-2.5 rounded bg-red-50 border border-red-200 text-red-700 text-xs flex items-center gap-2">
                <AlertTriangle className="w-4 h-4 shrink-0" />
                <span>{formError}</span>
              </div>
            )}

            <form onSubmit={handleCreateSubmit} className="space-y-3.5 mt-4 text-xs">
              <div>
                <label className="block font-medium text-[#4A4742] mb-1">
                  Username <span className="text-red-500">*</span>
                </label>
                <input
                  type="text"
                  required
                  value={newUser.username}
                  onChange={(e) => setNewUser({ ...newUser, username: e.target.value })}
                  placeholder="e.g. amit_sales"
                  className="w-full p-2.5 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43]"
                />
              </div>

              <div>
                <label className="block font-medium text-[#4A4742] mb-1">
                  Full Name <span className="text-red-500">*</span>
                </label>
                <input
                  type="text"
                  required
                  value={newUser.name}
                  onChange={(e) => setNewUser({ ...newUser, name: e.target.value })}
                  placeholder="e.g. Amit Verma"
                  className="w-full p-2.5 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43]"
                />
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block font-medium text-[#4A4742] mb-1">Email Address</label>
                  <input
                    type="email"
                    value={newUser.email}
                    onChange={(e) => setNewUser({ ...newUser, email: e.target.value })}
                    placeholder="amit@ims.local"
                    className="w-full p-2.5 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43]"
                  />
                </div>
                <div>
                  <label className="block font-medium text-[#4A4742] mb-1">Phone Number</label>
                  <input
                    type="tel"
                    value={newUser.phone}
                    onChange={(e) => setNewUser({ ...newUser, phone: e.target.value })}
                    placeholder="+91 98110 00000"
                    className="w-full p-2.5 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43]"
                  />
                </div>
              </div>

              <div>
                <label className="block font-medium text-[#4A4742] mb-1">
                  Role Assignment <span className="text-red-500">*</span>
                </label>
                <select
                  value={newUser.role}
                  onChange={(e) => setNewUser({ ...newUser, role: e.target.value })}
                  className="w-full p-2.5 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43] bg-white font-medium"
                >
                  <option value="USER">USER (Sales & Mobile Billing Operator)</option>
                  <option value="ADMIN">ADMIN (Store Operations & Invoicing Master)</option>
                  <option value="SUPERADMIN">SUPERADMIN (Full Master & User Control)</option>
                </select>
                <p className="text-[10px] text-[#A39E93] mt-1">
                  USERS can log in on Android Mobile & Web to bill and collect payments.
                </p>
              </div>

              <div>
                <label className="block font-medium text-[#4A4742] mb-1">
                  Initial Password <span className="text-red-500">*</span>
                </label>
                <input
                  type="password"
                  required
                  value={newUser.password}
                  onChange={(e) => setNewUser({ ...newUser, password: e.target.value })}
                  placeholder="Minimum 6 characters"
                  className="w-full p-2.5 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43]"
                />
              </div>

              <div className="flex items-center justify-end gap-2.5 pt-3 border-t border-[#E5E2DA] mt-4">
                <button
                  type="button"
                  onClick={() => setIsAddModalOpen(false)}
                  className="px-3.5 py-2 rounded-lg border border-[#D5D2C9] hover:bg-[#FAF9F5] text-[#4A4742] cursor-pointer"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={createUserMutation.isPending}
                  className="px-4 py-2 rounded-lg bg-[#2D5A43] hover:bg-[#234735] text-white font-semibold cursor-pointer disabled:opacity-50"
                >
                  {createUserMutation.isPending ? "Creating..." : "Save User"}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* MODAL: EDIT USER */}
      {editingUser && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4 backdrop-blur-xs">
          <div className="bg-white rounded-2xl border border-[#E5E2DA] shadow-xl w-full max-w-md p-6">
            <div className="flex items-center justify-between pb-3 border-b border-[#E5E2DA]">
              <h3 className="font-bold text-sm text-[#1F2421] flex items-center gap-2">
                <Edit2 className="w-4 h-4 text-[#2D5A43]" />
                <span>Edit User: {editingUser.username}</span>
              </h3>
              <button
                onClick={() => setEditingUser(null)}
                className="text-[#A39E93] hover:text-[#1F2421] cursor-pointer"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <form onSubmit={handleEditSubmit} className="space-y-3.5 mt-4 text-xs">
              <div>
                <label className="block font-medium text-[#4A4742] mb-1">Full Name</label>
                <input
                  type="text"
                  required
                  value={editingUser.name}
                  onChange={(e) => setEditingUser({ ...editingUser, name: e.target.value })}
                  className="w-full p-2.5 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43]"
                />
              </div>

              <div>
                <label className="block font-medium text-[#4A4742] mb-1">Email</label>
                <input
                  type="email"
                  value={editingUser.email || ""}
                  onChange={(e) => setEditingUser({ ...editingUser, email: e.target.value })}
                  className="w-full p-2.5 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43]"
                />
              </div>

              <div>
                <label className="block font-medium text-[#4A4742] mb-1">Phone</label>
                <input
                  type="tel"
                  value={editingUser.phone || ""}
                  onChange={(e) => setEditingUser({ ...editingUser, phone: e.target.value })}
                  className="w-full p-2.5 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43]"
                />
              </div>

              <div>
                <label className="block font-medium text-[#4A4742] mb-1">Role</label>
                <select
                  disabled={editingUser.username === "superadmin"}
                  value={editingUser.role}
                  onChange={(e) => setEditingUser({ ...editingUser, role: e.target.value as any })}
                  className="w-full p-2.5 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43] bg-white font-medium disabled:opacity-50"
                >
                  <option value="USER">USER</option>
                  <option value="ADMIN">ADMIN</option>
                  <option value="SUPERADMIN">SUPERADMIN</option>
                </select>
              </div>

              <div>
                <label className="flex items-center gap-2 cursor-pointer pt-1">
                  <input
                    type="checkbox"
                    disabled={editingUser.username === "superadmin"}
                    checked={editingUser.is_active}
                    onChange={(e) => setEditingUser({ ...editingUser, is_active: e.target.checked })}
                    className="w-4 h-4 rounded text-[#2D5A43] focus:ring-[#2D5A43]"
                  />
                  <span className="font-medium text-[#1F2421]">Account is Active &amp; Allowed to Log In</span>
                </label>
              </div>

              <div className="flex items-center justify-end gap-2.5 pt-3 border-t border-[#E5E2DA] mt-4">
                <button
                  type="button"
                  onClick={() => setEditingUser(null)}
                  className="px-3.5 py-2 rounded-lg border border-[#D5D2C9] hover:bg-[#FAF9F5] text-[#4A4742] cursor-pointer"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={updateUserMutation.isPending}
                  className="px-4 py-2 rounded-lg bg-[#2D5A43] hover:bg-[#234735] text-white font-semibold cursor-pointer disabled:opacity-50"
                >
                  {updateUserMutation.isPending ? "Saving..." : "Update User"}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* MODAL: RESET PASSWORD */}
      {resetPasswordUser && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4 backdrop-blur-xs">
          <div className="bg-white rounded-2xl border border-[#E5E2DA] shadow-xl w-full max-w-sm p-6">
            <div className="flex items-center justify-between pb-3 border-b border-[#E5E2DA]">
              <h3 className="font-bold text-sm text-[#1F2421] flex items-center gap-2">
                <Key className="w-4 h-4 text-amber-600" />
                <span>Reset User Password</span>
              </h3>
              <button
                onClick={() => setResetPasswordUser(null)}
                className="text-[#A39E93] hover:text-[#1F2421] cursor-pointer"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <p className="text-xs text-[#66706B] mt-3">
              Set a new password for <span className="font-semibold text-[#1F2421]">{resetPasswordUser.name}</span> (@{resetPasswordUser.username}).
            </p>

            <form onSubmit={handleResetPasswordSubmit} className="space-y-3.5 mt-4 text-xs">
              <div>
                <label className="block font-medium text-[#4A4742] mb-1">New Password</label>
                <div className="relative">
                  <Lock className="w-3.5 h-3.5 absolute left-3 top-1/2 -translate-y-1/2 text-[#A39E93]" />
                  <input
                    type="password"
                    required
                    value={newPasswordInput}
                    onChange={(e) => setNewPasswordInput(e.target.value)}
                    placeholder="Minimum 6 characters"
                    className="w-full pl-9 pr-3 py-2 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43]"
                    autoFocus
                  />
                </div>
              </div>

              <div className="flex items-center justify-end gap-2.5 pt-3 border-t border-[#E5E2DA] mt-4">
                <button
                  type="button"
                  onClick={() => setResetPasswordUser(null)}
                  className="px-3.5 py-2 rounded-lg border border-[#D5D2C9] hover:bg-[#FAF9F5] text-[#4A4742] cursor-pointer"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={resetPasswordMutation.isPending || newPasswordInput.length < 6}
                  className="px-4 py-2 rounded-lg bg-amber-700 hover:bg-amber-800 text-white font-semibold cursor-pointer disabled:opacity-50"
                >
                  {resetPasswordMutation.isPending ? "Resetting..." : "Save New Password"}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  )
}
