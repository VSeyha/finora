<template>
  <div class="max-w-2xl space-y-6">
    <div>
      <h1 class="text-2xl font-bold text-slate-900">{{ t.settings.title }}</h1>
      <p class="text-sm text-slate-500 mt-1">
        {{ t.settings.subtitle }}
      </p>
    </div>

    <PageSkeleton v-if="loading" variant="settings" />

    <template v-else>
      <!-- Personal Profile Card -->
      <div class="bg-white border border-slate-200 rounded-xl p-6 space-y-5">
        <div class="flex flex-wrap items-center justify-between gap-3">
          <div class="flex items-center gap-3.5 min-w-0">
            <img
              v-if="profileForm.profileImageUrl && !avatarFailed"
              :src="profileForm.profileImageUrl"
              :alt="profileForm.fullName"
              class="w-12 h-12 rounded-full object-cover border border-slate-200 shrink-0"
              @error="avatarFailed = true"
            >
            <div
              v-else
              class="w-12 h-12 rounded-full bg-emerald-600 text-white font-bold text-base flex items-center justify-center shrink-0"
            >
              {{ initials }}
            </div>
            <div class="min-w-0">
              <div class="flex flex-wrap items-center gap-2">
                <h2 class="font-semibold text-slate-900">{{ t.settings.profileTitle }}</h2>
                <UBadge
                  v-if="isDefaultAdmin"
                  size="xs"
                  color="warning"
                  variant="subtle"
                >
                  {{ t.settings.defaultAdminBadge }}
                </UBadge>
                <UBadge
                  v-else-if="auth.profile?.role"
                  size="xs"
                  :color="auth.profile.role === 'ADMIN' ? 'primary' : 'neutral'"
                  variant="subtle"
                >
                  {{ auth.profile.role }}
                </UBadge>
              </div>
              <p class="text-xs text-slate-500 mt-0.5">{{ t.settings.profileSub }}</p>
            </div>
          </div>
        </div>

        <!-- Protected Default Admin Notice -->
        <div
          v-if="isDefaultAdmin"
          class="p-3.5 rounded-lg bg-amber-50 border border-amber-200 text-amber-800 text-xs leading-relaxed"
        >
          {{ t.settings.defaultAdminLockedNotice }}
        </div>

        <form class="grid grid-cols-1 sm:grid-cols-2 gap-4" @submit.prevent="saveProfile">
          <UFormField :label="t.settings.profileFullName" required>
            <UInput
              v-model="profileForm.fullName"
              class="w-full"
              :disabled="isDefaultAdmin"
              required
            />
          </UFormField>

          <UFormField :label="t.settings.profileEmail" required>
            <UInput
              v-model="profileForm.email"
              type="text"
              autocomplete="username"
              minlength="2"
              maxlength="255"
              class="w-full"
              :disabled="isDefaultAdmin"
              required
            />
          </UFormField>

          <UFormField :label="t.settings.profileImageUrl" class="sm:col-span-2">
            <UInput
              v-model="profileForm.profileImageUrl"
              type="url"
              :placeholder="t.settings.profileImagePlaceholder"
              class="w-full"
              :disabled="isDefaultAdmin"
            />
          </UFormField>

          <div v-if="!isDefaultAdmin" class="sm:col-span-2 flex justify-end pt-1">
            <UButton type="submit" color="primary" :loading="savingProfile">
              {{ t.settings.saveProfileBtn }}
            </UButton>
          </div>
        </form>
      </div>

      <!-- Change Password Card (Hidden for Protected Default Finora Admin) -->
      <div v-if="!isDefaultAdmin" class="bg-white border border-slate-200 rounded-xl p-6 space-y-4">
        <div>
          <h2 class="font-semibold text-slate-900">{{ t.settings.securityTitle }}</h2>
          <p class="text-xs text-slate-500 mt-0.5">{{ t.settings.securitySub }}</p>
        </div>

        <form class="grid grid-cols-1 sm:grid-cols-2 gap-4" @submit.prevent="submitPasswordChange">
          <UFormField :label="t.settings.currentPassword" class="sm:col-span-2" required>
            <UInput
              v-model="passwordForm.currentPassword"
              type="password"
              autocomplete="current-password"
              placeholder="••••••••"
              class="w-full"
              required
            />
          </UFormField>

          <UFormField :label="t.settings.newPassword" required>
            <UInput
              v-model="passwordForm.newPassword"
              type="password"
              autocomplete="new-password"
              placeholder="••••••••"
              class="w-full"
              required
            />
          </UFormField>

          <UFormField :label="t.settings.confirmNewPassword" required>
            <UInput
              v-model="passwordForm.passwordConfirmation"
              type="password"
              autocomplete="new-password"
              placeholder="••••••••"
              class="w-full"
              required
            />
          </UFormField>

          <div class="sm:col-span-2 flex justify-end pt-1">
            <UButton type="submit" color="neutral" variant="outline" :loading="savingPassword">
              {{ t.settings.changePasswordBtn }}
            </UButton>
          </div>
        </form>
      </div>

      <!-- Financial & Language Preferences Card -->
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

      <!-- Export Personal Data -->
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

      <!-- Deactivate Account (Hidden for Protected Default Finora Admin) -->
      <div v-if="!isDefaultAdmin" class="bg-white border border-rose-200 rounded-xl p-6 flex flex-wrap items-center justify-between gap-4">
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
const savingProfile = ref(false)
const savingPassword = ref(false)
const saving = ref(false)
const exporting = ref(false)
const deactivating = ref(false)
const avatarFailed = ref(false)

const isDefaultAdmin = computed(() => Boolean(auth.profile?.defaultAdmin))

const profileForm = reactive({
  fullName: auth.user?.fullName || '',
  email: auth.user?.email || '',
  profileImageUrl: '',
})

const passwordForm = reactive({
  currentPassword: '',
  newPassword: '',
  passwordConfirmation: '',
})

const prefs = reactive({
  baseCurrencyCode: auth.user?.baseCurrencyCode || 'USD',
  timezone: auth.user?.timezone || 'UTC',
  dateFormat: 'YYYY-MM-DD',
  numberFormat: '1,234.56',
})

const initials = computed(() => {
  const parts = (profileForm.fullName || 'F').trim().split(/\s+/)
  return parts.slice(0, 2).map(p => p[0]?.toUpperCase() || '').join('') || 'F'
})

watch(() => profileForm.profileImageUrl, () => {
  avatarFailed.value = false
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
    profileForm.fullName = profile.fullName
    profileForm.email = profile.email
    profileForm.profileImageUrl = profile.profileImageUrl || ''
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

async function saveProfile() {
  if (isDefaultAdmin.value) return
  savingProfile.value = true
  try {
    const updated = await auth.updateProfile({
      fullName: profileForm.fullName.trim(),
      email: profileForm.email.trim(),
      profileImageUrl: profileForm.profileImageUrl.trim(),
    })
    profileForm.fullName = updated.fullName
    profileForm.email = updated.email
    profileForm.profileImageUrl = updated.profileImageUrl || ''
    snackbar.success(t.value.settings.profileSavedSuccess)
  } catch (err: any) {
    const fieldErrors = err?.data?.errors
    const msg = fieldErrors && typeof fieldErrors === 'object'
      ? Object.values(fieldErrors).join(' · ')
      : (err?.data?.detail || 'Failed to update profile.')
    snackbar.error(msg)
  } finally {
    savingProfile.value = false
  }
}

async function submitPasswordChange() {
  if (isDefaultAdmin.value) return
  if (passwordForm.newPassword !== passwordForm.passwordConfirmation) {
    snackbar.error(t.value.auth.passwordMismatchError)
    return
  }
  savingPassword.value = true
  try {
    await auth.changePassword({ ...passwordForm })
    passwordForm.currentPassword = ''
    passwordForm.newPassword = ''
    passwordForm.passwordConfirmation = ''
    snackbar.success(t.value.settings.passwordChangedSuccess)
  } catch (err: any) {
    const fieldErrors = err?.data?.errors
    const msg = fieldErrors && typeof fieldErrors === 'object'
      ? Object.values(fieldErrors).join(' · ')
      : (err?.data?.detail || 'Failed to update password.')
    snackbar.error(msg)
  } finally {
    savingPassword.value = false
  }
}

async function savePreferences() {
  saving.value = true
  try {
    await setLocale(selectedLang.value, false)
    await auth.updatePreferences({ ...prefs, preferredLanguage: selectedLang.value })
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
    const blob = await auth.authedFetch<Blob>(`${config.public.apiBase}/users/me/export`, {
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
  if (isDefaultAdmin.value) return
  const ok = await confirm({
    title: t.value.feedback.confirmSelfDeactivateTitle,
    message: t.value.feedback.confirmSelfDeactivateMsg,
    confirmLabel: t.value.feedback.deactivateBtn,
    tone: 'danger',
  })
  if (!ok) return
  deactivating.value = true
  try {
    await auth.authedFetch(`${config.public.apiBase}/users/me/deactivate`, {
      method: 'POST',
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
