<template>
  <div class="space-y-6">
    <!-- Guard for non-admin users -->
    <div v-if="auth.user && auth.user.role !== 'ADMIN'" class="bg-white border border-rose-200 rounded-xl p-8 text-center space-y-3">
      <h1 class="text-xl font-bold text-rose-700">{{ t.admin.title }}</h1>
      <p class="text-sm text-slate-600">{{ t.admin.accessDenied }}</p>
      <NuxtLink to="/">
        <UButton color="primary" size="sm">{{ t.nav.dashboard }}</UButton>
      </NuxtLink>
    </div>

    <template v-else>
      <div class="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 class="text-2xl font-bold text-slate-900">{{ t.admin.title }}</h1>
          <p class="text-sm text-slate-500 mt-0.5">{{ t.admin.subtitle }}</p>
        </div>
        <UButton color="primary" @click="showCreate = !showCreate">
          {{ showCreate ? t.admin.closeForm : t.admin.createUserBtn }}
        </UButton>
      </div>

      <div v-if="errorMsg" class="p-3 rounded-lg bg-rose-50 border border-rose-200 text-rose-700 text-sm">
        {{ errorMsg }}
      </div>
      <div v-if="successMsg" class="p-3 rounded-lg bg-emerald-50 border border-emerald-200 text-emerald-800 text-sm">
        {{ successMsg }}
      </div>

      <!-- KPI Summary Strip (2x2 mobile, 4-col desktop) -->
      <div v-if="loading && pageData.totalUsers === 0" class="grid grid-cols-2 lg:grid-cols-4 gap-3 sm:gap-4 animate-pulse">
        <div v-for="i in 4" :key="i" class="bg-white border border-slate-200 rounded-xl p-4 shadow-xs space-y-2">
          <div class="h-3 w-20 rounded bg-slate-200" />
          <div class="h-7 w-12 rounded bg-slate-200" />
        </div>
      </div>
      <div v-else class="grid grid-cols-2 lg:grid-cols-4 gap-3 sm:gap-4">
        <div class="bg-white border border-slate-200 rounded-xl p-4 shadow-xs space-y-1">
          <div class="text-xs font-medium text-slate-500">{{ t.admin.totalUsers }}</div>
          <div class="text-2xl font-bold text-slate-900">{{ pageData.totalUsers }}</div>
        </div>
        <div class="bg-white border border-slate-200 rounded-xl p-4 shadow-xs space-y-1">
          <div class="text-xs font-medium text-slate-500">{{ t.admin.activeUsers }}</div>
          <div class="text-2xl font-bold text-emerald-700">{{ pageData.activeUsers }}</div>
        </div>
        <div class="bg-white border border-slate-200 rounded-xl p-4 shadow-xs space-y-1">
          <div class="text-xs font-medium text-slate-500">{{ t.admin.deactivatedUsers }}</div>
          <div class="text-2xl font-bold text-rose-600">{{ pageData.deactivatedUsers }}</div>
        </div>
        <div class="bg-white border border-slate-200 rounded-xl p-4 shadow-xs space-y-1">
          <div class="text-xs font-medium text-slate-500">{{ t.admin.adminUsers }}</div>
          <div class="text-2xl font-bold text-sky-700">{{ pageData.adminUsers }}</div>
        </div>
      </div>

      <!-- Admin Create User Panel -->
      <div v-if="showCreate" class="bg-white border border-emerald-200 rounded-xl p-5 sm:p-6 shadow-xs space-y-4">
        <h2 class="font-semibold text-slate-900">{{ t.admin.createTitle }}</h2>
        <form class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4" @submit.prevent="createUser">
          <UFormField :label="t.auth.fullName" required>
            <UInput v-model="createForm.fullName" placeholder="Dara Sok" class="w-full" required />
          </UFormField>
          <UFormField :label="t.auth.email" required>
            <UInput v-model="createForm.email" type="email" placeholder="dara@finora.app" class="w-full" required />
          </UFormField>
          <UFormField :label="t.auth.password" :hint="t.auth.passwordHint" required>
            <UInput v-model="createForm.password" type="password" placeholder="••••••••" class="w-full" required />
          </UFormField>
          <UFormField :label="t.admin.role" required>
            <USelect v-model="createForm.role" :items="['USER', 'ADMIN']" class="w-full" />
          </UFormField>
          <UFormField :label="t.auth.baseCurrency">
            <USelect v-model="createForm.baseCurrencyCode" :items="['USD', 'KHR']" class="w-full" />
          </UFormField>
          <div class="sm:col-span-2 lg:col-span-3 flex justify-end gap-2">
            <UButton color="neutral" variant="ghost" type="button" @click="showCreate = false">{{ t.accounts.cancel }}</UButton>
            <UButton type="submit" color="primary" :loading="saving">{{ t.admin.createUserBtn }}</UButton>
          </div>
        </form>
      </div>

      <!-- Search & Filter Bar -->
      <div class="bg-white border border-slate-200 rounded-xl p-4 grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3">
        <UInput v-model="filters.q" :placeholder="t.admin.searchPlaceholder" @keyup.enter="loadUsers(0)" />
        <select v-model="filters.status" class="h-9 rounded-md border border-slate-300 bg-white px-3 text-sm" @change="loadUsers(0)">
          <option value="">{{ t.admin.allStatuses }}</option>
          <option value="ACTIVE">ACTIVE</option>
          <option value="DEACTIVATED">DEACTIVATED</option>
        </select>
        <select v-model="filters.role" class="h-9 rounded-md border border-slate-300 bg-white px-3 text-sm" @change="loadUsers(0)">
          <option value="">{{ t.admin.allRoles }}</option>
          <option value="USER">USER</option>
          <option value="ADMIN">ADMIN</option>
        </select>
        <UButton color="neutral" variant="outline" class="justify-center" @click="loadUsers(0)">{{ t.admin.filter }}</UButton>
      </div>

      <!-- Users List: Skeleton or Mobile Cards (< md) + Desktop Table (md+) -->
      <PageSkeleton v-if="loading" variant="table" />
      <div v-else class="bg-white border border-slate-200 rounded-xl overflow-hidden shadow-xs">
        <!-- Mobile Card List -->
        <div class="md:hidden divide-y divide-slate-100">
          <div v-if="pageData.content.length === 0" class="p-8 text-center text-sm text-slate-500">
            {{ t.admin.empty }}
          </div>
          <div v-for="u in pageData.content" :key="u.id" class="p-4 space-y-3">
            <div class="flex items-start justify-between gap-2">
              <div class="min-w-0">
                <div class="flex items-center gap-1.5">
                  <span class="font-semibold text-sm text-slate-900 truncate">{{ u.fullName }}</span>
                  <UBadge v-if="u.id === auth.user?.id" size="xs" color="info" variant="subtle">{{ t.admin.youBadge }}</UBadge>
                </div>
                <div class="text-xs text-slate-500 truncate">{{ u.email }}</div>
                <div class="text-[11px] text-slate-400 mt-0.5">
                  {{ u.baseCurrencyCode }} · {{ u.preferredLanguage.toUpperCase() }} · {{ formatDate(u.createdAt) }}
                </div>
              </div>
              <div class="flex flex-col items-end gap-1 shrink-0">
                <UBadge size="xs" :color="u.status === 'ACTIVE' ? 'success' : 'error'" variant="subtle">{{ u.status }}</UBadge>
                <UBadge size="xs" :color="u.role === 'ADMIN' ? 'info' : 'neutral'" variant="subtle">{{ u.role }}</UBadge>
              </div>
            </div>
            <div v-if="u.id !== auth.user?.id" class="flex flex-wrap gap-2 pt-1 border-t border-slate-100">
              <UButton
                size="xs"
                :color="u.status === 'ACTIVE' ? 'error' : 'primary'"
                variant="soft"
                @click="toggleStatus(u)"
              >
                {{ u.status === 'ACTIVE' ? t.admin.deactivate : t.admin.activate }}
              </UButton>
              <UButton size="xs" color="neutral" variant="outline" @click="toggleRole(u)">
                {{ u.role === 'ADMIN' ? t.admin.setUser : t.admin.makeAdmin }}
              </UButton>
            </div>
          </div>
        </div>

        <!-- Desktop Table -->
        <div class="hidden md:block overflow-x-auto">
          <table class="w-full text-sm">
            <thead class="bg-slate-50 border-b border-slate-200 text-xs font-semibold uppercase tracking-wider text-slate-500">
              <tr>
                <th class="text-left px-4 py-3">{{ t.admin.userCol }}</th>
                <th class="text-left px-4 py-3">{{ t.admin.role }}</th>
                <th class="text-left px-4 py-3">{{ t.admin.status }}</th>
                <th class="text-left px-4 py-3">{{ t.admin.prefsCol }}</th>
                <th class="text-left px-4 py-3">{{ t.admin.createdCol }}</th>
                <th class="text-right px-4 py-3">{{ t.admin.actionsCol }}</th>
              </tr>
            </thead>
            <tbody class="divide-y divide-slate-100">
              <tr v-if="pageData.content.length === 0">
                <td colspan="6" class="px-4 py-10 text-center text-slate-500">{{ t.admin.empty }}</td>
              </tr>
              <tr v-for="u in pageData.content" :key="u.id" class="hover:bg-slate-50/70">
                <td class="px-4 py-3">
                  <div class="flex items-center gap-2">
                    <span class="font-semibold text-slate-900">{{ u.fullName }}</span>
                    <UBadge v-if="u.id === auth.user?.id" size="xs" color="info" variant="subtle">{{ t.admin.youBadge }}</UBadge>
                  </div>
                  <div class="text-xs text-slate-500">{{ u.email }}</div>
                </td>
                <td class="px-4 py-3">
                  <UBadge size="xs" :color="u.role === 'ADMIN' ? 'info' : 'neutral'" variant="subtle">{{ u.role }}</UBadge>
                </td>
                <td class="px-4 py-3">
                  <UBadge size="xs" :color="u.status === 'ACTIVE' ? 'success' : 'error'" variant="subtle">{{ u.status }}</UBadge>
                </td>
                <td class="px-4 py-3 text-slate-600 text-xs">
                  {{ u.baseCurrencyCode }} · {{ u.preferredLanguage.toUpperCase() }}
                </td>
                <td class="px-4 py-3 text-slate-500 text-xs whitespace-nowrap">{{ formatDate(u.createdAt) }}</td>
                <td class="px-4 py-3 text-right whitespace-nowrap">
                  <div v-if="u.id !== auth.user?.id" class="inline-flex items-center gap-1.5">
                    <UButton size="xs" color="neutral" variant="outline" @click="toggleRole(u)">
                      {{ u.role === 'ADMIN' ? t.admin.setUser : t.admin.makeAdmin }}
                    </UButton>
                    <UButton
                      size="xs"
                      :color="u.status === 'ACTIVE' ? 'error' : 'primary'"
                      variant="soft"
                      @click="toggleStatus(u)"
                    >
                      {{ u.status === 'ACTIVE' ? t.admin.deactivate : t.admin.activate }}
                    </UButton>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>

        <!-- Pagination -->
        <div v-if="pageData.totalPages > 1" class="flex items-center justify-between px-4 py-3 border-t border-slate-100 text-xs text-slate-500">
          <span>Page {{ pageData.page + 1 }} / {{ pageData.totalPages }} ({{ pageData.totalElements }})</span>
          <div class="flex gap-2">
            <UButton size="xs" color="neutral" variant="outline" :disabled="pageData.page === 0" @click="loadUsers(pageData.page - 1)">
              Prev
            </UButton>
            <UButton size="xs" color="neutral" variant="outline" :disabled="pageData.page + 1 >= pageData.totalPages" @click="loadUsers(pageData.page + 1)">
              Next
            </UButton>
          </div>
        </div>
      </div>
    </template>
  </div>
</template>

<script setup lang="ts">
import type { AdminUserSummary, AdminUsersPage, UserRole } from '~/types/auth'

definePageMeta({ middleware: 'auth' })

const auth = useAuthStore()
const config = useRuntimeConfig()
const { t } = useI18n()
const { confirm } = useConfirm()
const snackbar = useSnackbar()

const pageData = ref<AdminUsersPage>({
  totalUsers: 0,
  activeUsers: 0,
  deactivatedUsers: 0,
  adminUsers: 0,
  content: [],
  page: 0,
  size: 20,
  totalElements: 0,
  totalPages: 0,
})

const filters = reactive({ q: '', status: '', role: '' })
const loading = ref(true)
const showCreate = ref(false)
const saving = ref(false)
const errorMsg = ref('')
const successMsg = ref('')

const createForm = reactive({
  fullName: '',
  email: '',
  password: '',
  role: 'USER' as UserRole,
  baseCurrencyCode: 'USD',
})

function formatDate(iso: string) {
  return new Date(iso).toLocaleDateString()
}

async function loadUsers(page = 0) {
  if (auth.user?.role !== 'ADMIN') {
    loading.value = false
    return
  }
  loading.value = true
  errorMsg.value = ''
  const params = new URLSearchParams({ page: String(page), size: '20' })
  if (filters.q) params.set('q', filters.q)
  if (filters.status) params.set('status', filters.status)
  if (filters.role) params.set('role', filters.role)

  try {
    pageData.value = await $fetch<AdminUsersPage>(
      `${config.public.apiBase}/admin/users?${params.toString()}`,
      { headers: auth.authHeaders(), credentials: 'include' },
    )
  } catch (err: any) {
    errorMsg.value = err?.data?.detail || 'Failed to load user accounts.'
  } finally {
    loading.value = false
  }
}

async function createUser() {
  saving.value = true
  errorMsg.value = ''
  successMsg.value = ''
  const createdEmail = createForm.email
  try {
    await $fetch(`${config.public.apiBase}/admin/users`, {
      method: 'POST',
      headers: auth.authHeaders(),
      credentials: 'include',
      body: { ...createForm },
    })
    createForm.fullName = ''
    createForm.email = ''
    createForm.password = ''
    showCreate.value = false
    snackbar.success(t.value.feedback.userCreated, createdEmail)
    await loadUsers(0)
  } catch (err: any) {
    const msg = err?.data?.detail || 'Failed to create user.'
    errorMsg.value = msg
    snackbar.error(msg)
  } finally {
    saving.value = false
  }
}

async function toggleStatus(u: AdminUserSummary) {
  const nextStatus = u.status === 'ACTIVE' ? 'DEACTIVATED' : 'ACTIVE'
  if (nextStatus === 'DEACTIVATED') {
    const ok = await confirm({
      title: t.value.feedback.confirmDeactivateUserTitle,
      message: `${u.email} — ${t.value.feedback.confirmDeactivateUserMsg}`,
      confirmLabel: t.value.feedback.deactivateBtn,
      tone: 'danger',
    })
    if (!ok) return
  }
  errorMsg.value = ''
  successMsg.value = ''
  try {
    await $fetch(`${config.public.apiBase}/admin/users/${u.id}/status`, {
      method: 'PATCH',
      headers: auth.authHeaders(),
      credentials: 'include',
      body: { status: nextStatus },
    })
    snackbar.success(t.value.feedback.userStatusUpdated, `${u.email} → ${nextStatus}`)
    await loadUsers(pageData.value.page)
  } catch (err: any) {
    const msg = err?.data?.detail || 'Failed to update status.'
    errorMsg.value = msg
    snackbar.error(msg)
  }
}

async function toggleRole(u: AdminUserSummary) {
  const nextRole: UserRole = u.role === 'ADMIN' ? 'USER' : 'ADMIN'
  const ok = await confirm({
    title: t.value.feedback.confirmRoleChangeTitle,
    message: `${u.email} (${u.role} → ${nextRole}) — ${t.value.feedback.confirmRoleChangeMsg}`,
    confirmLabel: t.value.feedback.confirmBtn,
    tone: 'warning',
  })
  if (!ok) return
  errorMsg.value = ''
  successMsg.value = ''
  try {
    await $fetch(`${config.public.apiBase}/admin/users/${u.id}/role`, {
      method: 'PATCH',
      headers: auth.authHeaders(),
      credentials: 'include',
      body: { role: nextRole },
    })
    snackbar.success(t.value.feedback.userRoleUpdated, `${u.email} → ${nextRole}`)
    await loadUsers(pageData.value.page)
  } catch (err: any) {
    const msg = err?.data?.detail || 'Failed to update role.'
    errorMsg.value = msg
    snackbar.error(msg)
  }
}

onMounted(() => loadUsers(0))
</script>
