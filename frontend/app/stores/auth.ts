import { defineStore } from 'pinia'
import type { AuthResponse, AuthUser, RegisterResponse, UserProfile } from '~/types/auth'

export const useAuthStore = defineStore('auth', () => {
  const accessToken = ref<string | null>(null)
  const user = ref<AuthUser | null>(null)
  const profile = ref<UserProfile | null>(null)
  const loading = ref(false)

  const isAuthenticated = computed(() => Boolean(accessToken.value && user.value))

  function apiBase() {
    const config = useRuntimeConfig()
    return config.public.apiBase as string
  }

  function authHeaders(): Record<string, string> {
    return accessToken.value ? { Authorization: `Bearer ${accessToken.value}` } : {}
  }

  async function authedFetch<T>(url: string, options: Record<string, any> = {}): Promise<T> {
    const merged = {
      ...options,
      credentials: 'include' as const,
      headers: {
        ...(options.headers || {}),
        ...authHeaders(),
      },
    }
    try {
      return await $fetch<T>(url, merged)
    } catch (err: any) {
      const status = err?.statusCode ?? err?.response?.status
      if (status === 401) {
        const refreshed = await refreshSession()
        if (refreshed) {
          return await $fetch<T>(url, {
            ...options,
            credentials: 'include' as const,
            headers: {
              ...(options.headers || {}),
              ...authHeaders(),
            },
          })
        }
      }
      throw err
    }
  }

  async function register(payload: {
    fullName: string
    email: string
    password: string
    passwordConfirmation: string
    baseCurrencyCode: string
    inviteToken?: string | null
    requestNote?: string | null
  }): Promise<RegisterResponse> {
    loading.value = true
    try {
      const res = await $fetch<RegisterResponse>(`${apiBase()}/auth/register`, {
        method: 'POST',
        body: payload,
        credentials: 'include',
      })
      if (res.status === 'ACTIVE' && res.auth) {
        accessToken.value = res.auth.accessToken
        user.value = res.auth.user
      }
      return res
    } finally {
      loading.value = false
    }
  }

  async function login(payload: { email: string; password: string }) {
    loading.value = true
    try {
      const res = await $fetch<AuthResponse>(`${apiBase()}/auth/login`, {
        method: 'POST',
        body: payload,
        credentials: 'include',
      })
      accessToken.value = res.accessToken
      user.value = res.user
      return res
    } finally {
      loading.value = false
    }
  }

  async function refreshSession(): Promise<boolean> {
    try {
      const res = await $fetch<AuthResponse>(`${apiBase()}/auth/refresh`, {
        method: 'POST',
        credentials: 'include',
      })
      accessToken.value = res.accessToken
      user.value = res.user
      return true
    } catch {
      accessToken.value = null
      user.value = null
      profile.value = null
      return false
    }
  }

  async function logout() {
    try {
      await $fetch(`${apiBase()}/auth/logout`, {
        method: 'POST',
        credentials: 'include',
      })
    } finally {
      accessToken.value = null
      user.value = null
      profile.value = null
    }
  }

  async function fetchProfile() {
    const res = await $fetch<UserProfile>(`${apiBase()}/users/me`, {
      headers: authHeaders(),
      credentials: 'include',
    })
    profile.value = res
    user.value = {
      id: res.id,
      fullName: res.fullName,
      email: res.email,
      role: res.role,
      baseCurrencyCode: res.baseCurrencyCode,
      timezone: res.timezone,
      preferredLanguage: res.preferredLanguage,
    }
    return res
  }

  async function updatePreferences(payload: {
    baseCurrencyCode?: string
    dateFormat?: string
    numberFormat?: string
    timezone?: string
  }) {
    const res = await $fetch<UserProfile>(`${apiBase()}/users/me/preferences`, {
      method: 'PATCH',
      headers: authHeaders(),
      body: payload,
      credentials: 'include',
    })
    profile.value = res
    if (user.value) {
      user.value.baseCurrencyCode = res.baseCurrencyCode
      user.value.timezone = res.timezone
    }
    return res
  }

  return {
    accessToken,
    user,
    profile,
    loading,
    isAuthenticated,
    authHeaders,
    authedFetch,
    register,
    login,
    refreshSession,
    logout,
    fetchProfile,
    updatePreferences,
  }
})
