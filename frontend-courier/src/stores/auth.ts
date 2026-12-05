import { reactive } from 'vue'

export type Role = 'user' | 'rider' | 'courier'

export interface AuthState {
  token: string
  role: Role | ''
  accountId: number | null
  phone: string
}

const STORAGE_KEY = 'sdsc5003-auth'

function readStorage(): AuthState {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    if (raw) {
      const parsed = JSON.parse(raw) as Partial<AuthState>
      return {
        token: parsed.token ?? '',
        role: (parsed.role as Role) ?? '',
        accountId: parsed.accountId ?? null,
        phone: parsed.phone ?? '',
      }
    }
  } catch {
    // corrupted storage should never block the app
  }
  return { token: '', role: '', accountId: null, phone: '' }
}

export const auth = reactive<AuthState>(readStorage())

function persist() {
  localStorage.setItem(STORAGE_KEY, JSON.stringify(auth))
}

export function setAuth(patch: Partial<AuthState>) {
  Object.assign(auth, patch)
  persist()
}

export function clearAuth() {
  auth.token = ''
  auth.role = ''
  auth.accountId = null
  auth.phone = ''
  localStorage.removeItem(STORAGE_KEY)
}

export function isLoggedIn(): boolean {
  return Boolean(auth.token)
}

/** A session is usable when we know the account id and the role. */
export function hasSession(): boolean {
  return Boolean(auth.token) && auth.accountId !== null && auth.role !== ''
}

export function hasCourierSession(): boolean {
  return auth.role === 'courier' && auth.accountId !== null
}

export function hasRiderSession(): boolean {
  return auth.role === 'rider' && auth.accountId !== null
}
