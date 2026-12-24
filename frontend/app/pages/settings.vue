<template>
  <div class="max-w-2xl space-y-6">
    <div>
      <h1 class="text-2xl font-bold text-slate-900">Profile & Financial Preferences</h1>
      <p class="text-sm text-slate-500 mt-1">
        Changing your base reporting currency does not modify existing historical transactions.
      </p>
    </div>

    <div v-if="savedMsg" class="p-3 rounded-lg bg-emerald-50 border border-emerald-200 text-emerald-800 text-sm">
      {{ savedMsg }}
    </div>

    <div class="bg-white border border-slate-200 rounded-xl p-6 space-y-4">
      <h2 class="font-semibold text-slate-900">Financial Preferences</h2>
      <form class="grid grid-cols-1 sm:grid-cols-2 gap-4" @submit.prevent="savePreferences">
        <UFormField label="Base Reporting Currency">
          <USelect v-model="prefs.baseCurrencyCode" :items="['USD', 'KHR', 'THB', 'EUR', 'JPY']" class="w-full" />
        </UFormField>

        <UFormField label="Timezone">
          <USelect
            v-model="prefs.timezone"
            :items="['UTC', 'Asia/Phnom_Penh', 'Asia/Bangkok', 'Europe/London', 'America/New_York']"
            class="w-full"
          />
        </UFormField>

        <UFormField label="Date Format">
          <USelect v-model="prefs.dateFormat" :items="['YYYY-MM-DD', 'DD/MM/YYYY', 'MM/DD/YYYY']" class="w-full" />
        </UFormField>

        <UFormField label="Number Format">
          <USelect v-model="prefs.numberFormat" :items="['1,234.56', '1.234,56']" class="w-full" />
        </UFormField>

        <div class="sm:col-span-2 flex justify-end pt-2">
          <UButton type="submit" color="primary" :loading="saving">
            Save Preferences
          </UButton>
        </div>
      </form>
    </div>
  </div>
</template>

<script setup lang="ts">
definePageMeta({ middleware: 'auth' })

const auth = useAuthStore()
const saving = ref(false)
const savedMsg = ref('')

const prefs = reactive({
  baseCurrencyCode: auth.user?.baseCurrencyCode || 'USD',
  timezone: auth.user?.timezone || 'UTC',
  dateFormat: 'YYYY-MM-DD',
  numberFormat: '1,234.56',
})

onMounted(async () => {
  try {
    const profile = await auth.fetchProfile()
    prefs.baseCurrencyCode = profile.baseCurrencyCode
    prefs.timezone = profile.timezone
    prefs.dateFormat = profile.dateFormat
    prefs.numberFormat = profile.numberFormat
  } catch {
    // handled by auth middleware
  }
})

async function savePreferences() {
  saving.value = true
  savedMsg.value = ''
  try {
    await auth.updatePreferences({ ...prefs })
    savedMsg.value = 'Financial preferences updated.'
  } finally {
    saving.value = false
  }
}
</script>
