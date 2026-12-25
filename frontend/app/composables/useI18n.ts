import { en, type TranslationSchema } from '~/locales/en'
import { km } from '~/locales/km'

export type LocaleCode = 'en' | 'km'

const dictionaries: Record<LocaleCode, TranslationSchema> = { en, km }
const STORAGE_KEY = 'finora_locale'

export function useI18n() {
  const localeCookie = useCookie<LocaleCode>(STORAGE_KEY, {
    default: () => 'en',
    sameSite: 'lax',
    maxAge: 60 * 60 * 24 * 365,
    watch: true,
  })

  const locale = useState<LocaleCode>('finora_locale', () =>
    localeCookie.value === 'km' ? 'km' : 'en',
  )

  // Keep localStorage migration strictly post-hydration to avoid SSR mismatches
  if (import.meta.client) {
    onMounted(() => {
      const initialized = useState<boolean>('finora_locale_init', () => false)
      if (!initialized.value) {
        initialized.value = true
        if (localeCookie.value === 'km' || localeCookie.value === 'en') {
          locale.value = localeCookie.value
        } else {
          const saved = window.localStorage.getItem(STORAGE_KEY)
          if (saved === 'km' || saved === 'en') {
            locale.value = saved
            localeCookie.value = saved
          }
        }
        document.documentElement.lang = locale.value
      }
    })
  }

  const t = computed<TranslationSchema>(() => dictionaries[locale.value] || en)

  async function setLocale(next: LocaleCode, syncBackend = true) {
    locale.value = next
    localeCookie.value = next
    if (import.meta.client) {
      window.localStorage.setItem(STORAGE_KEY, next)
      document.documentElement.lang = next
    }
    if (syncBackend) {
      const auth = useAuthStore()
      if (auth.isAuthenticated) {
        try {
          const config = useRuntimeConfig()
          await $fetch(`${config.public.apiBase}/users/me`, {
            method: 'PATCH',
            headers: auth.authHeaders(),
            credentials: 'include',
            body: { preferredLanguage: next },
          })
          if (auth.user) auth.user.preferredLanguage = next
        } catch {
          // non-blocking preference sync
        }
      }
    }
  }

  return {
    locale,
    t,
    setLocale,
  }
}
