export type ThemeMode = 'light' | 'dark'
export type ThemePreference = ThemeMode | 'system'

const THEME_KEY = 'finora_theme'

export function useTheme() {
  const themeCookie = useCookie<ThemePreference | null>(THEME_KEY, {
    default: () => null,
    sameSite: 'lax',
    maxAge: 60 * 60 * 24 * 365,
    watch: true,
  })

  const preference = useState<ThemePreference>('finora_theme_pref', () => {
    const val = themeCookie.value
    if (val === 'dark' || val === 'light' || val === 'system') return val
    return 'system'
  })

  const resolvedTheme = useState<ThemeMode>('finora_theme_resolved', () =>
    preference.value === 'dark' ? 'dark' : 'light',
  )

  const isDark = computed(() => resolvedTheme.value === 'dark')

  function resolvePreference(pref: ThemePreference): ThemeMode {
    if (pref === 'dark' || pref === 'light') return pref
    if (import.meta.client && window.matchMedia?.('(prefers-color-scheme: dark)').matches) {
      return 'dark'
    }
    return 'light'
  }

  function syncNuxtUiColorMode(next: ThemeMode) {
    try {
      const colorMode = useColorMode()
      if (colorMode && colorMode.preference !== next) {
        colorMode.preference = next
      }
    } catch {
      // fallback if colorMode composable is unavailable
    }
  }

  function applyDomTheme(next: ThemeMode) {
    if (!import.meta.client) return
    document.documentElement.classList.toggle('dark', next === 'dark')
    document.documentElement.style.colorScheme = next
  }

  function setTheme(next: ThemePreference) {
    preference.value = next
    themeCookie.value = next
    const resolved = resolvePreference(next)
    resolvedTheme.value = resolved
    if (import.meta.client) {
      window.localStorage.setItem(THEME_KEY, next)
      applyDomTheme(resolved)
    }
    syncNuxtUiColorMode(resolved)
  }

  function toggleTheme() {
    setTheme(resolvedTheme.value === 'dark' ? 'light' : 'dark')
  }

  function initThemeRoot() {
    // Sync <html class="dark"> on both SSR and client with zero flicker
    useHead(() => ({
      htmlAttrs: {
        class: resolvedTheme.value === 'dark' ? 'dark' : '',
      },
    }))

    if (import.meta.client) {
      onMounted(() => {
        const initialized = useState<boolean>('finora_theme_init', () => false)
        if (initialized.value) return
        initialized.value = true

        const cookieVal = themeCookie.value
        const saved = window.localStorage.getItem(THEME_KEY)
        if (cookieVal === 'dark' || cookieVal === 'light' || cookieVal === 'system') {
          preference.value = cookieVal
        } else if (saved === 'dark' || saved === 'light' || saved === 'system') {
          preference.value = saved
          themeCookie.value = saved
        } else {
          preference.value = 'system'
        }

        const resolved = resolvePreference(preference.value)
        resolvedTheme.value = resolved
        applyDomTheme(resolved)
        syncNuxtUiColorMode(resolved)

        const mq = window.matchMedia?.('(prefers-color-scheme: dark)')
        if (mq) {
          const handleSystemChange = () => {
            if (preference.value !== 'system') return
            const nextResolved = mq.matches ? 'dark' : 'light'
            resolvedTheme.value = nextResolved
            applyDomTheme(nextResolved)
            syncNuxtUiColorMode(nextResolved)
          }
          mq.addEventListener?.('change', handleSystemChange)
        }
      })
    }
  }

  return {
    theme: resolvedTheme,
    preference,
    isDark,
    setTheme,
    toggleTheme,
    initThemeRoot,
  }
}
