<template>
  <div class="max-w-2xl space-y-6">
    <div>
      <h1 class="text-2xl font-bold text-slate-900">{{ t.settings.title }}</h1>
      <p class="text-sm text-slate-500 mt-1">
        {{ t.settings.subtitle }}
      </p>
    </div>

    <div v-if="savedMsg" class="p-3 rounded-lg bg-emerald-50 border border-emerald-200 text-emerald-800 text-sm">
      {{ savedMsg }}
    </div>

    <PageSkeleton v-if="loading" variant="settings" />

    <template v-else>
    <div class="bg-white border border-slate-200 rounded-xl p-6 space-y-4">
      <h2 class="font-semibold text-slate-900">{{ t.settings.preferencesTitle }}</h2>
      <form class="grid grid-cols-1 sm:grid-cols-2 gap-4" @submit.prevent="savePreferences">
        <UFormField :label="t.settings.language">
          <select
            v-model="selectedLang"
            class="w-full h-9 rounded-md border border-slate-300 bg-white px-3 text-sm"
            @change="onLanguageChange"
          >
            <option value="en">English (EN)</option>
            <option value="km">ភាសាខ្មែរ (Khmer)</option>
          </select>
        </UFormField>

        <UFormField :label="t.theme.label">
          <select
            v-model="selectedTheme"
            class="w-full h-9 rounded-md border border-slate-300 bg-white px-3 text-sm"
            @change="onThemeChange"
          >
            <option value="system">{{ t.theme.system }}</option>
            <option value="light">{{ t.theme.light }}</option>
            <option value="dark">{{ t.theme.dark }}</option>
          </select>
        </UFormField>

        <UFormField :label="t.settings.baseCurrency">
          <USelect v-model="prefs.baseCurrencyCode" :items="['USD', 'KHR']" class="w-full" />
        </UFormField>

        <UFormField :label="t.settings.timezone">
          <USelect
            v-model="prefs.timezone"
            :items="['UTC', 'Asia/Phnom_Penh', 'Asia/Bangkok', 'Europe/London', 'America/New_York']"
            class="w-full"
          />
        </UFormField>

        <UFormField :label="t.settings.dateFormat">
          <USelect v-model="prefs.dateFormat" :items="['YYYY-MM-DD', 'DD/MM/YYYY', 'MM/DD/YYYY']" class="w-full" />
        </UFormField>

        <UFormField :label="t.settings.numberFormat">
          <USelect v-model="prefs.numberFormat" :items="['1,234.56', '1.234,56']" class="w-full" />
        </UFormField>

        <div class="sm:col-span-2 flex justify-end pt-2">
          <UButton type="submit" color="primary" :loading="saving">
            {{ t.settings.saveBtn }}
          </UButton>
        </div>
      </form>
    </div>

    <div class="bg-white border border-slate-200 rounded-xl p-6 flex flex-wrap items-center justify-between gap-4">
      <div>
        <h2 class="font-semibold text-slate-900">{{ t.settings.exportTitle }}</h2>
        <p class="text-xs text-slate-500 mt-0.5">
          {{ t.settings.exportSub }}
        </p>
      </div>
      <UButton color="neutral" variant="outline" :loading="exporting" @click="exportPersonalData">
        {{ t.settings.downloadJson }}
      </UButton>
    </div>

    <div class="bg-white border border-rose-200 rounded-xl p-6 flex flex-wrap items-center justify-between gap-4">
      <div>
        <h2 class="font-semibold text-rose-700">{{ t.settings.dangerTitle }}</h2>
        <p class="text-xs text-slate-500 mt-0.5">
          {{ t.settings.dangerSub }}
        </p>
      </div>
      <UButton color="error" variant="soft" :loading="deactivating" @click="deactivateMyAccount">
        {{ t.settings.deactivateMyAccountBtn }}
      </UButton>
    </div>
    </template>
  </div>
</template>

<script setup lang="ts">
import type { LocaleCode } from '~/composables/useI18n'
import type { ThemePreference } from '~/composables/useTheme'

definePageMeta({ middleware: 'auth' })

const auth = useAuthStore()
const config = useRuntimeConfig()
const { locale, t, setLocale } = useI18n()
const { preference, setTheme } = useTheme()
const { confirm } = useConfirm()
const snackbar = useSnackbar()

const selectedLang = ref<LocaleCode>(locale.value)
const selectedTheme = ref<ThemePreference>(preference.value)
const loading = ref(true)
const saving = ref(false)
const exporting = ref(false)
const deactivating = ref(false)
const savedMsg = ref('')

const prefs = reactive({
  baseCurrencyCode: auth.user?.baseCurrencyCode || 'USD',
  timezone: auth.user?.timezone || 'UTC',
  dateFormat: 'YYYY-MM-DD',
  numberFormat: '1,234.56',
})

watch(locale, (val) => {
  selectedLang.value = val
})

watch(preference, (val) => {
  selectedTheme.value = val
})

async function onLanguageChange() {
  await setLocale(selectedLang.value, true)
}

function onThemeChange() {
  setTheme(selectedTheme.value)
}

onMounted(async () => {
  loading.value = true
  try {
    const profile = await auth.fetchProfile()
    prefs.baseCurrencyCode = profile.baseCurrencyCode
    prefs.timezone = profile.timezone
    prefs.dateFormat = profile.dateFormat
    prefs.numberFormat = profile.numberFormat
    if (profile.preferredLanguage === 'km' || profile.preferredLanguage === 'en') {
      selectedLang.value = profile.preferredLanguage
      await setLocale(profile.preferredLanguage, false)
    }
  } catch {
    // handled by auth middleware
  } finally {
    loading.value = false
  }
})

async function savePreferences() {
  saving.value = true
  savedMsg.value = ''
  try {
    await setLocale(selectedLang.value, true)
    await auth.updatePreferences({ ...prefs })
    snackbar.success(t.value.settings.savedSuccess)
  } catch (err: any) {
    snackbar.error(err?.data?.detail || 'Failed to save preferences.')
  } finally {
    saving.value = false
  }
}

async function exportPersonalData() {
  exporting.value = true
  try {
    const blob = await $fetch<Blob>(`${config.public.apiBase}/users/me/export`, {
      headers: auth.authHeaders(),
      credentials: 'include',
      responseType: 'blob',
    })
    const href = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = href
    a.download = 'finora-personal-data-export.json'
    a.click()
    URL.revokeObjectURL(href)
    snackbar.success(t.value.feedback.dataExported)
  } catch (err: any) {
    snackbar.error(err?.data?.detail || 'Failed to export personal data.')
  } finally {
    exporting.value = false
  }
}

async function deactivateMyAccount() {
  const ok = await confirm({
    title: t.value.feedback.confirmSelfDeactivateTitle,
    message: t.value.feedback.confirmSelfDeactivateMsg,
    confirmLabel: t.value.feedback.deactivateBtn,
    tone: 'danger',
  })
  if (!ok) return
  deactivating.value = true
  try {
    await $fetch(`${config.public.apiBase}/users/me/deactivate`, {
      method: 'POST',
      headers: auth.authHeaders(),
      credentials: 'include',
    })
    snackbar.success(t.value.feedback.selfDeactivated)
    await auth.logout()
    await navigateTo('/auth/login')
  } catch (err: any) {
    snackbar.error(err?.data?.detail || 'Failed to deactivate account.')
  } finally {
    deactivating.value = false
  }
}
</script>
