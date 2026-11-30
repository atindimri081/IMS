export interface HealthStatus {
  status: "healthy" | "degraded" | "offline"
  app_name: string
  app_version: string
  timestamp: string
  database_connected: boolean
  database_path: string
  foreign_keys_enabled: boolean
  journal_mode: string
  data_root: string
  session_auth_enabled: boolean
}

let sessionToken: string | null = null

export function setSessionToken(token: string) {
  sessionToken = token
  try {
    sessionStorage.setItem("ims_session_token", token)
  } catch {
    // Ignore storage errors in sandboxed contexts
  }
}

export function getSessionToken(): string | null {
  if (sessionToken) return sessionToken
  try {
    sessionToken = sessionStorage.getItem("ims_session_token")
  } catch {
    sessionToken = null
  }
  return sessionToken
}

export async function fetchApi<T>(endpoint: string, options: RequestInit = {}): Promise<T> {
  const headers = new Headers(options.headers || {})
  headers.set("Content-Type", "application/json")
  
  const token = getSessionToken()
  if (token) {
    headers.set("X-IMS-Token", token)
  }

  const url = endpoint.startsWith("http") ? endpoint : `/api/v1${endpoint.startsWith("/") ? endpoint : `/${endpoint}`}`

  const response = await fetch(url, {
    ...options,
    headers,
  })

  if (!response.ok) {
    let errorDetail = `HTTP ${response.status} ${response.statusText}`
    try {
      const errJson = await response.json()
      if (errJson.detail) {
        errorDetail = errJson.detail
      }
    } catch {
      // Ignore JSON parse errors on non-200 responses
    }
    throw new Error(errorDetail)
  }

  return response.json() as Promise<T>
}

export async function checkBackendHealth(): Promise<HealthStatus> {
  return fetchApi<HealthStatus>("/health")
}
