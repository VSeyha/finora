<template>
  <div class="max-w-3xl space-y-6">
    <div class="flex flex-wrap items-center justify-between gap-4">
      <div>
        <h1 class="text-2xl font-bold text-slate-900">{{ t.notifications.title }}</h1>
        <p class="text-sm text-slate-500">
          {{ t.notifications.subtitle }}
        </p>
      </div>
      <div class="flex items-center gap-2">
        <UBadge v-if="pageData.unreadCount > 0" color="primary" variant="subtle">
          {{ pageData.unreadCount }} {{ t.notifications.unread }}
        </UBadge>
        <UButton size="sm" color="neutral" variant="outline" :disabled="pageData.unreadCount === 0" @click="markAllRead">
          {{ t.notifications.markAllRead }}
        </UButton>
      </div>
    </div>

    <!-- Preferences Card -->
    <div v-if="prefs" class="bg-white border border-slate-200 rounded-xl p-5 shadow-xs space-y-3">
      <h2 class="text-sm font-semibold text-slate-900">{{ t.notifications.alertPrefs }}</h2>
      <div class="grid grid-cols-1 sm:grid-cols-3 gap-3 text-sm text-slate-700">
        <label class="flex items-center gap-2 cursor-pointer">
          <input v-model="prefs.budgetAlertsEnabled" type="checkbox" class="rounded border-slate-300" @change="savePrefs">
          {{ t.notifications.budgetAlerts }}
        </label>
        <label class="flex items-center gap-2 cursor-pointer">
          <input v-model="prefs.savingsAlertsEnabled" type="checkbox" class="rounded border-slate-300" @change="savePrefs">
          {{ t.notifications.savingsAlerts }}
        </label>
        <label class="flex items-center gap-2 cursor-pointer">
          <input v-model="prefs.recurringRemindersEnabled" type="checkbox" class="rounded border-slate-300" @change="savePrefs">
          {{ t.notifications.recurringAlerts }}
        </label>
      </div>
    </div>

    <!-- Notifications List -->
    <PageSkeleton v-if="loading" variant="list" />

    <div v-else class="bg-white border border-slate-200 rounded-xl divide-y divide-slate-100 shadow-xs">
      <div v-if="pageData.content.length === 0" class="p-10 text-center text-sm text-slate-500">
        {{ t.notifications.empty }}
      </div>
      <div
        v-for="n in pageData.content"
        :key="n.id"
        class="p-4 flex flex-col sm:flex-row sm:items-start justify-between gap-3 sm:gap-4"
        :class="{ 'bg-emerald-50/40': !n.read }"
      >
        <div class="space-y-1">
          <div class="flex items-center gap-2">
            <span v-if="!n.read" class="w-2 h-2 rounded-full bg-emerald-600" />
            <span class="font-semibold text-sm text-slate-900">{{ n.title }}</span>
          </div>
          <p class="text-sm text-slate-600">{{ n.message }}</p>
          <p class="text-xs text-slate-400">{{ new Date(n.createdAt).toLocaleString() }}</p>
        </div>
        <UButton v-if="!n.read" size="xs" color="neutral" variant="ghost" @click="markRead(n.id)">
          {{ t.notifications.markRead }}
        </UButton>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import type { NotificationPreferences, NotificationsPage } from '~/types/finance'

definePageMeta({ middleware: 'auth' })

const auth = useAuthStore()
const config = useRuntimeConfig()
const { t } = useI18n()
const snackbar = useSnackbar()

const pageData = ref<NotificationsPage>({
  content: [], unreadCount: 0, page: 0, size: 20, totalElements: 0, totalPages: 0,
})
const prefs = ref<NotificationPreferences | null>(null)
const loading = ref(true)

async function loadData() {
  loading.value = true
  try {
    const [notifs, p] = await Promise.all([
      $fetch<NotificationsPage>(`${config.public.apiBase}/notifications`, { headers: auth.authHeaders(), credentials: 'include' }),
      $fetch<NotificationPreferences>(`${config.public.apiBase}/notifications/preferences`, { headers: auth.authHeaders(), credentials: 'include' }),
    ])
    pageData.value = notifs
    prefs.value = p
  } finally {
    loading.value = false
  }
}

async function markRead(id: string) {
  await $fetch(`${config.public.apiBase}/notifications/${id}/read`, {
    method: 'PATCH',
    headers: auth.authHeaders(),
    credentials: 'include',
  })
  snackbar.info(t.value.feedback.notifRead)
  await loadData()
}

async function markAllRead() {
  await $fetch(`${config.public.apiBase}/notifications/read-all`, {
    method: 'POST',
    headers: auth.authHeaders(),
    credentials: 'include',
  })
  snackbar.success(t.value.feedback.notifAllRead)
  await loadData()
}

async function savePrefs() {
  if (!prefs.value) return
  prefs.value = await $fetch<NotificationPreferences>(`${config.public.apiBase}/notifications/preferences`, {
    method: 'PATCH',
    headers: auth.authHeaders(),
    credentials: 'include',
    body: prefs.value,
  })
  snackbar.success(t.value.feedback.notifPrefsSaved)
}

onMounted(loadData)
</script>
