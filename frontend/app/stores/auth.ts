import { defineStore } from 'pinia'
import type { AuthResponse, AuthUser, RegisterResponse, UserProfile } from '~/types/auth'
import { clearApiCache } from '~/composables/useApiCache'

let refreshInFlight: Promise<boolean> | null = null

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
    if (refreshInFlight) {
      return refreshInFlight
    }
    refreshInFlight = (async () => {
      try {
        const res = await $fetch<AuthResponse>(`${apiBase()}/auth/refresh`, {
          method: 'POST',
          credentials: 'include',
        })
        if (user.value?.id && user.value.id !== res.user.id) {
          clearApiCache()
        }
        accessToken.value = res.accessToken
        user.value = res.user
        return true
      } catch {
        accessToken.value = null
        user.value = null
        profile.value = null
        clearApiCache()
        return false
      } finally {
        refreshInFlight = null
      }
    })()
    return refreshInFlight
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
      clearApiCache()
    }
  }

  async function fetchProfile() {
    const res = await authedFetch<UserProfile>(`${apiBase()}/users/me`)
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

  async function updateProfile(payload: {
    fullName?: string
    email?: string
    profileImageUrl?: string
  }) {
    const res = await authedFetch<UserProfile>(`${apiBase()}/users/me`, {
      method: 'PATCH',
      body: payload,
    })
    profile.value = res
    if (user.value) {
      user.value.fullName = res.fullName
      user.value.email = res.email
    }
    return res
  }

  async function changePassword(payload: {
    currentPassword: string
    newPassword: string
    passwordConfirmation: string
  }) {
    return await authedFetch<{ message: string }>(`${apiBase()}/users/me/change-password`, {
      method: 'POST',
      body: payload,
    })
  }

  async function updatePreferences(payload: {
    baseCurrencyCode?: string
    dateFormat?: string
    numberFormat?: string
    timezone?: string
    preferredLanguage?: string
  }) {
    const res = await authedFetch<UserProfile>(`${apiBase()}/users/me/preferences`, {
      method: 'PATCH',
      body: payload,
    })
    profile.value = res
    if (user.value) {
      user.value.baseCurrencyCode = res.baseCurrencyCode
      user.value.timezone = res.timezone
      user.value.preferredLanguage = res.preferredLanguage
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
    updateProfile,
    changePassword,
    updatePreferences,
  }
})
