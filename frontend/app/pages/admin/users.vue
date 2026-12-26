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
        <div class="flex flex-wrap items-center gap-2">
          <UButton
            v-if="activeTab === 'users'"
            color="primary"
            @click="() => { showCreate = !showCreate }"
          >
            {{ showCreate ? t.admin.closeForm : t.admin.createUserBtn }}
          </UButton>
          <UButton
            v-else
            color="primary"
            @click="() => { showInviteForm = !showInviteForm }"
          >
            {{ showInviteForm ? t.admin.closeForm : t.admin.generateInviteBtn }}
          </UButton>
        </div>
      </div>

      <!-- Pending Approval Callout Banner -->
      <div
        v-if="pageData.pendingUsers > 0"
        class="p-4 rounded-xl bg-amber-50 border border-amber-200 flex flex-wrap items-center justify-between gap-3"
      >
        <div class="flex items-center gap-2.5 text-sm font-medium text-amber-900">
          <span class="w-2.5 h-2.5 rounded-full bg-amber-500 shrink-0" />
          <span><strong>{{ pageData.pendingUsers }}</strong> {{ t.admin.pendingBanner }}</span>
        </div>
        <UButton size="xs" color="warning" variant="solid" @click="filterPending">
          {{ t.admin.viewPendingBtn }}
        </UButton>
      </div>

      <div v-if="errorMsg" class="p-3 rounded-lg bg-rose-50 border border-rose-200 text-rose-700 text-sm">
        {{ errorMsg }}
      </div>

      <!-- KPI Summary Strip -->
      <div v-if="loading && pageData.totalUsers === 0" class="grid grid-cols-2 lg:grid-cols-5 gap-3 sm:gap-4 animate-pulse">
        <div v-for="i in 5" :key="i" class="bg-white border border-slate-200 rounded-xl p-4 shadow-xs space-y-2">
          <div class="h-3 w-20 rounded bg-slate-200" />
          <div class="h-7 w-12 rounded bg-slate-200" />
        </div>
      </div>
      <div v-else class="grid grid-cols-2 lg:grid-cols-5 gap-3 sm:gap-4">
        <div class="bg-white border border-slate-200 rounded-xl p-4 shadow-xs space-y-1">
          <div class="text-xs font-medium text-slate-500">{{ t.admin.totalUsers }}</div>
          <div class="text-2xl font-bold text-slate-900">{{ pageData.totalUsers }}</div>
        </div>
        <div class="bg-white border border-slate-200 rounded-xl p-4 shadow-xs space-y-1">
          <div class="text-xs font-medium text-slate-500">{{ t.admin.activeUsers }}</div>
          <div class="text-2xl font-bold text-emerald-700">{{ pageData.activeUsers }}</div>
        </div>
        <button
          type="button"
          class="text-left bg-white border rounded-xl p-4 shadow-xs space-y-1 cursor-pointer transition-colors"
          :class="pageData.pendingUsers > 0 ? 'border-amber-300 bg-amber-50/40 hover:bg-amber-50' : 'border-slate-200 hover:bg-slate-50'"
          @click="filterPending"
        >
          <div class="text-xs font-medium text-amber-700">{{ t.admin.pendingUsers }}</div>
          <div class="text-2xl font-bold text-amber-600">{{ pageData.pendingUsers }}</div>
        </button>
        <div class="bg-white border border-slate-200 rounded-xl p-4 shadow-xs space-y-1">
          <div class="text-xs font-medium text-slate-500">{{ t.admin.deactivatedUsers }}</div>
          <div class="text-2xl font-bold text-rose-600">{{ pageData.deactivatedUsers }}</div>
        </div>
        <div class="bg-white border border-slate-200 rounded-xl p-4 shadow-xs space-y-1 col-span-2 lg:col-span-1">
          <div class="text-xs font-medium text-slate-500">{{ t.admin.adminUsers }}</div>
          <div class="text-2xl font-bold text-sky-700">{{ pageData.adminUsers }}</div>
        </div>
      </div>

      <!-- Section Tabs: Users & Approvals | Invite Links -->
      <div class="inline-flex rounded-xl bg-slate-100 p-1 gap-1">
        <button
          type="button"
          class="px-4 py-2 rounded-lg text-sm font-semibold transition-colors cursor-pointer flex items-center gap-2"
          :class="activeTab === 'users' ? 'bg-white text-slate-900 shadow-xs' : 'text-slate-600 hover:text-slate-900'"
          @click="activeTab = 'users'"
        >
          <span>{{ t.admin.usersTab }}</span>
          <UBadge v-if="pageData.pendingUsers > 0" size="xs" color="warning" variant="solid">
            {{ pageData.pendingUsers }}
          </UBadge>
        </button>
        <button
          type="button"
          class="px-4 py-2 rounded-lg text-sm font-semibold transition-colors cursor-pointer flex items-center gap-2"
          :class="activeTab === 'invites' ? 'bg-white text-slate-900 shadow-xs' : 'text-slate-600 hover:text-slate-900'"
          @click="switchToInvites"
        >
          <span>{{ t.admin.invitesTab }}</span>
          <UBadge v-if="activeInviteCount > 0" size="xs" color="success" variant="subtle">
            {{ activeInviteCount }}
          </UBadge>
        </button>
      </div>

      <!-- TAB 1: USERS & APPROVAL QUEUE -->
      <template v-if="activeTab === 'users'">
        <!-- Admin Create User Panel -->
        <div v-if="showCreate" class="bg-white border border-emerald-200 rounded-xl p-5 sm:p-6 shadow-xs space-y-4">
          <h2 class="font-semibold text-slate-900">{{ t.admin.createTitle }}</h2>
          <form class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4" @submit.prevent="createUser">
            <UFormField :label="t.auth.fullName" required>
              <UInput v-model="createForm.fullName" placeholder="Dara Sok" class="w-full" required />
            </UFormField>
            <UFormField :label="t.auth.email" required>
              <UInput v-model="createForm.email" type="text" placeholder="dara" minlength="2" maxlength="255" class="w-full" required />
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
              <UButton color="neutral" variant="ghost" type="button" @click="() => { showCreate = false }">{{ t.accounts.cancel }}</UButton>
              <UButton type="submit" color="primary" :loading="saving">{{ t.admin.createUserBtn }}</UButton>
            </div>
          </form>
        </div>

        <!-- Search & Filter Bar -->
        <div class="@container bg-white border border-slate-200 rounded-xl p-4">
          <div class="grid grid-cols-1 @[480px]:grid-cols-2 @[760px]:grid-cols-[minmax(0,1.4fr)_minmax(0,1fr)_minmax(0,1fr)_auto] gap-3 items-center">
            <UInput
              v-model="filters.q"
              :placeholder="t.admin.searchPlaceholder"
              class="w-full min-w-0"
              :ui="{ base: 'h-9 min-w-0' }"
              @keyup.enter="loadUsers(0)"
            />
            <select
              v-model="filters.status"
              class="w-full min-w-0 h-9 rounded-md border border-slate-300 bg-white px-3 text-sm"
              @change="loadUsers(0)"
            >
              <option value="">{{ t.admin.allStatuses }}</option>
              <option value="PENDING">PENDING</option>
              <option value="ACTIVE">ACTIVE</option>
              <option value="REJECTED">REJECTED</option>
              <option value="DEACTIVATED">DEACTIVATED</option>
            </select>
            <select
              v-model="filters.role"
              class="w-full min-w-0 h-9 rounded-md border border-slate-300 bg-white px-3 text-sm"
              @change="loadUsers(0)"
            >
              <option value="">{{ t.admin.allRoles }}</option>
              <option value="USER">USER</option>
              <option value="ADMIN">ADMIN</option>
            </select>
            <UButton
              color="neutral"
              variant="outline"
              class="h-9 
              -full @[760px]:w-auto justify-center whitespace-nowrap px-4 shrink-0"
              @click="loadUsers(0)"
            >
              {{ t.admin.filter }}
            </UButton>
          </div>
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
                  <div v-if="u.requestNote" class="text-xs text-amber-800 bg-amber-50 rounded px-2 py-1 mt-1.5 border border-amber-100">
                    "{{ u.requestNote }}"
                  </div>
                  <div class="text-[11px] text-slate-400 mt-1">
                    {{ u.baseCurrencyCode }} · {{ u.preferredLanguage.toUpperCase() }} · {{ formatDate(u.createdAt) }}
                  </div>
                </div>
                <div class="flex flex-col items-end gap-1 shrink-0">
                  <UBadge size="xs" :color="statusColor(u.status)" variant="subtle">{{ u.status }}</UBadge>
                  <UBadge size="xs" :color="u.role === 'ADMIN' ? 'info' : 'neutral'" variant="subtle">{{ u.role }}</UBadge>
                </div>
              </div>
              <div v-if="u.id !== auth.user?.id" class="flex flex-wrap gap-2 pt-1 border-t border-slate-100">
                <template v-if="u.status === 'PENDING'">
                  <UButton size="xs" color="primary" @click="approveUser(u)">{{ t.admin.approve }}</UButton>
                  <UButton size="xs" color="error" variant="soft" @click="rejectUser(u)">{{ t.admin.reject }}</UButton>
                </template>
                <template v-else-if="u.status === 'REJECTED'">
                  <UButton size="xs" color="primary" variant="soft" @click="approveUser(u)">{{ t.admin.approve }}</UButton>
                </template>
                <template v-else>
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
                </template>
                <UButton size="xs" color="error" variant="ghost" @click="deleteUser(u)">
                  {{ t.admin.deleteUser }}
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
                    <div v-if="u.requestNote" class="text-xs text-amber-800 bg-amber-50 rounded px-2 py-0.5 mt-1 inline-block border border-amber-100">
                      "{{ u.requestNote }}"
                    </div>
                  </td>
                  <td class="px-4 py-3">
                    <UBadge size="xs" :color="u.role === 'ADMIN' ? 'info' : 'neutral'" variant="subtle">{{ u.role }}</UBadge>
                  </td>
                  <td class="px-4 py-3">
                    <UBadge size="xs" :color="statusColor(u.status)" variant="subtle">{{ u.status }}</UBadge>
                  </td>
                  <td class="px-4 py-3 text-slate-600 text-xs">
                    {{ u.baseCurrencyCode }} · {{ u.preferredLanguage.toUpperCase() }}
                  </td>
                  <td class="px-4 py-3 text-slate-500 text-xs whitespace-nowrap">{{ formatDate(u.createdAt) }}</td>
                  <td class="px-4 py-3 text-right whitespace-nowrap">
                    <div v-if="u.id !== auth.user?.id" class="inline-flex items-center gap-1.5">
                      <template v-if="u.status === 'PENDING'">
                        <UButton size="xs" color="primary" @click="approveUser(u)">{{ t.admin.approve }}</UButton>
                        <UButton size="xs" color="error" variant="soft" @click="rejectUser(u)">{{ t.admin.reject }}</UButton>
                      </template>
                      <template v-else-if="u.status === 'REJECTED'">
                        <UButton size="xs" color="primary" variant="soft" @click="approveUser(u)">{{ t.admin.approve }}</UButton>
                      </template>
                      <template v-else>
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
                      </template>
                      <UButton size="xs" color="error" variant="ghost" @click="deleteUser(u)">
                        {{ t.admin.deleteUser }}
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

      <!-- TAB 2: ADMIN INVITE LINKS -->
      <template v-else>
        <!-- Newly Generated Invite Link Callout -->
        <div
          v-if="latestInviteUrl"
          class="bg-emerald-50 border border-emerald-200 rounded-xl p-4 sm:p-5 space-y-2.5"
        >
          <div class="text-sm font-semibold text-emerald-900">{{ t.admin.latestInviteReady }}</div>
          <div class="flex flex-col sm:flex-row gap-2">
            <input
              :value="latestInviteUrl"
              readonly
              class="flex-1 h-9 rounded-lg border border-emerald-300 bg-white px-3 text-xs font-mono text-slate-800"
              @focus="($event.target as HTMLInputElement)?.select()"
            >
            <UButton size="sm" color="primary" class="justify-center shrink-0" @click="copyLink(latestInviteUrl)">
              {{ t.admin.copyInviteLink }}
            </UButton>
          </div>
        </div>

        <!-- Create Invite Form -->
        <div v-if="showInviteForm" class="bg-white border border-emerald-200 rounded-xl p-5 sm:p-6 shadow-xs space-y-4">
          <div>
            <h2 class="font-semibold text-slate-900">{{ t.admin.invitesTitle }}</h2>
            <p class="text-xs text-slate-500 mt-0.5">{{ t.admin.invitesSub }}</p>
          </div>
          <form class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4" @submit.prevent="createInvite">
            <UFormField :label="t.admin.inviteEmailOptional">
              <UInput v-model="inviteForm.email" type="text" placeholder="friend" maxlength="255" class="w-full" />
            </UFormField>
            <UFormField :label="t.admin.role">
              <USelect v-model="inviteForm.role" :items="['USER', 'ADMIN']" class="w-full" />
            </UFormField>
            <UFormField :label="t.admin.inviteExpiryHours">
              <UInput v-model="inviteForm.expiresInHours" type="number" min="1" max="720" class="w-full" />
            </UFormField>
            <UFormField :label="t.admin.inviteNoteOptional">
              <UInput v-model="inviteForm.note" placeholder="e.g. Family member" class="w-full" />
            </UFormField>
            <div class="sm:col-span-2 lg:col-span-4 flex justify-end gap-2">
              <UButton type="button" color="neutral" variant="ghost" @click="() => { showInviteForm = false }">{{ t.accounts.cancel }}</UButton>
              <UButton type="submit" color="primary" :loading="savingInvite">{{ t.admin.createInviteBtn }}</UButton>
            </div>
          </form>
        </div>

        <!-- Invites List -->
        <PageSkeleton v-if="loadingInvites" variant="list" />
        <div v-else-if="invites.length === 0" class="bg-white border border-dashed border-slate-300 rounded-xl p-10 text-center text-sm text-slate-500">
          {{ t.admin.noInvites }}
        </div>
        <div v-else class="space-y-3">
          <div
            v-for="inv in invites"
            :key="inv.id"
            class="bg-white border border-slate-200 rounded-xl p-4 sm:p-5 shadow-xs flex flex-wrap items-center justify-between gap-3"
          >
            <div class="space-y-1 min-w-0">
              <div class="flex flex-wrap items-center gap-2">
                <span class="font-semibold text-sm text-slate-900">
                  {{ inv.email || t.admin.anyEmail }}
                </span>
                <UBadge size="xs" :color="inviteStatusColor(inv.status)" variant="subtle">{{ inv.status }}</UBadge>
                <UBadge size="xs" :color="inv.role === 'ADMIN' ? 'info' : 'neutral'" variant="subtle">{{ inv.role }}</UBadge>
              </div>
              <div v-if="inv.note" class="text-xs text-slate-600">{{ inv.note }}</div>
              <div class="text-xs text-slate-400">
                {{ t.admin.expiresLabel }}: {{ formatDateTime(inv.expiresAt) }}
              </div>
            </div>
            <div v-if="inv.status === 'ACTIVE'">
              <UButton size="xs" color="error" variant="ghost" @click="revokeInvite(inv)">
                {{ t.admin.revokeInvite }}
              </UButton>
            </div>
          </div>
        </div>
      </template>
    </template>
  </div>
</template>

<script setup lang="ts">
import type {
  AdminInviteSummary,
  AdminUserSummary,
  AdminUsersPage,
  CreatedInviteResponse,
  UserRole,
  UserStatus,
} from '~/types/auth'

definePageMeta({ middleware: 'auth' })

const auth = useAuthStore()
const config = useRuntimeConfig()
const { t } = useI18n()
const { confirm } = useConfirm()
const snackbar = useSnackbar()

const activeTab = ref<'users' | 'invites'>('users')

const pageData = ref<AdminUsersPage>({
  totalUsers: 0,
  activeUsers: 0,
  pendingUsers: 0,
  deactivatedUsers: 0,
  adminUsers: 0,
  content: [],
  page: 0,
  size: 20,
  totalElements: 0,
  totalPages: 0,
})

const invites = ref<AdminInviteSummary[]>([])
const loadingInvites = ref(false)
const showInviteForm = ref(false)
const savingInvite = ref(false)
const latestInviteUrl = ref('')

const inviteForm = reactive({
  email: '',
  role: 'USER' as UserRole,
  expiresInHours: '48',
  note: '',
})

const filters = reactive({ q: '', status: '', role: '' })
const loading = ref(true)
const showCreate = ref(false)
const saving = ref(false)
const errorMsg = ref('')

const createForm = reactive({
  fullName: '',
  email: '',
  password: '',
  role: 'USER' as UserRole,
  baseCurrencyCode: 'USD',
})

const activeInviteCount = computed(() => invites.value.filter(i => i.status === 'ACTIVE').length)

function formatDate(iso: string) {
  return new Date(iso).toLocaleDateString()
}

function formatDateTime(iso: string) {
  return new Date(iso).toLocaleString()
}

function statusColor(status: UserStatus) {
  switch (status) {
    case 'ACTIVE': return 'success'
    case 'PENDING': return 'warning'
    case 'REJECTED': return 'error'
    default: return 'neutral'
  }
}

function inviteStatusColor(status: AdminInviteSummary['status']) {
  switch (status) {
    case 'ACTIVE': return 'success'
    case 'USED': return 'info'
    case 'REVOKED': return 'error'
    default: return 'neutral'
  }
}

async function filterPending() {
  activeTab.value = 'users'
  filters.status = 'PENDING'
  await loadUsers(0)
}

async function switchToInvites() {
  activeTab.value = 'invites'
  await loadInvites()
}

function extractErrorMessage(err: any, fallback: string) {
  const detail = err?.data?.detail || err?.data?.message || err?.data?.error
  if (detail) return detail
  const status = err?.statusCode ?? err?.response?.status
  return status ? `${fallback} (HTTP ${status})` : fallback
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
    pageData.value = await auth.authedFetch<AdminUsersPage>(
      `${config.public.apiBase}/admin/users?${params.toString()}`,
    )
  } catch (err: any) {
    errorMsg.value = extractErrorMessage(err, 'Failed to load user accounts.')
  } finally {
    loading.value = false
  }
}

async function loadInvites() {
  if (auth.user?.role !== 'ADMIN') return
  loadingInvites.value = true
  try {
    invites.value = await auth.authedFetch<AdminInviteSummary[]>(
      `${config.public.apiBase}/admin/invites`,
    )
  } catch (err: any) {
    snackbar.error(extractErrorMessage(err, 'Failed to load invite links.'))
  } finally {
    loadingInvites.value = false
  }
}

async function createUser() {
  saving.value = true
  errorMsg.value = ''
  const createdEmail = createForm.email
  try {
    await auth.authedFetch(`${config.public.apiBase}/admin/users`, {
      method: 'POST',
      body: { ...createForm },
    })
    createForm.fullName = ''
    createForm.email = ''
    createForm.password = ''
    showCreate.value = false
    snackbar.success(t.value.feedback.userCreated, createdEmail)
    await loadUsers(0)
  } catch (err: any) {
    const msg = extractErrorMessage(err, 'Failed to create user.')
    errorMsg.value = msg
    snackbar.error(msg)
  } finally {
    saving.value = false
  }
}

async function approveUser(u: AdminUserSummary) {
  errorMsg.value = ''
  try {
    await auth.authedFetch(`${config.public.apiBase}/admin/users/${u.id}/approve`, {
      method: 'POST',
    })
    snackbar.success(t.value.feedback.userApproved, u.email)
    await loadUsers(pageData.value.page)
  } catch (err: any) {
    const msg = extractErrorMessage(err, 'Failed to approve user.')
    errorMsg.value = msg
    snackbar.error(msg)
  }
}

async function rejectUser(u: AdminUserSummary) {
  const ok = await confirm({
    title: t.value.feedback.confirmRejectUserTitle,
    message: `${u.email} — ${t.value.feedback.confirmRejectUserMsg}`,
    confirmLabel: t.value.feedback.rejectBtn,
    tone: 'danger',
  })
  if (!ok) return
  errorMsg.value = ''
  try {
    await auth.authedFetch(`${config.public.apiBase}/admin/users/${u.id}/reject`, {
      method: 'POST',
    })
    snackbar.success(t.value.feedback.userRejected, u.email)
    await loadUsers(pageData.value.page)
  } catch (err: any) {
    const msg = extractErrorMessage(err, 'Failed to reject request.')
    errorMsg.value = msg
    snackbar.error(msg)
  }
}

async function deleteUser(u: AdminUserSummary) {
  const ok = await confirm({
    title: t.value.feedback.confirmDeleteUserTitle,
    message: `${u.fullName} (${u.email}) — ${t.value.feedback.confirmDeleteUserMsg}`,
    confirmLabel: t.value.feedback.deleteBtn,
    tone: 'danger',
  })
  if (!ok) return
  errorMsg.value = ''
  try {
    await auth.authedFetch(`${config.public.apiBase}/admin/users/${u.id}`, {
      method: 'DELETE',
    })
    snackbar.success(t.value.feedback.userDeleted, u.email)
    await loadUsers(pageData.value.page)
  } catch (err: any) {
    const msg = extractErrorMessage(err, 'Failed to delete user account.')
    errorMsg.value = msg
    snackbar.error(msg)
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
  try {
    await auth.authedFetch(`${config.public.apiBase}/admin/users/${u.id}/status`, {
      method: 'PATCH',
      body: { status: nextStatus },
    })
    snackbar.success(t.value.feedback.userStatusUpdated, `${u.email} → ${nextStatus}`)
    await loadUsers(pageData.value.page)
  } catch (err: any) {
    const msg = extractErrorMessage(err, 'Failed to update status.')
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
  try {
    await auth.authedFetch(`${config.public.apiBase}/admin/users/${u.id}/role`, {
      method: 'PATCH',
      body: { role: nextRole },
    })
    snackbar.success(t.value.feedback.userRoleUpdated, `${u.email} → ${nextRole}`)
    await loadUsers(pageData.value.page)
  } catch (err: any) {
    const msg = extractErrorMessage(err, 'Failed to update role.')
    errorMsg.value = msg
    snackbar.error(msg)
  }
}

async function createInvite() {
  savingInvite.value = true
  try {
    const res = await auth.authedFetch<CreatedInviteResponse>(`${config.public.apiBase}/admin/invites`, {
      method: 'POST',
      body: {
        email: inviteForm.email.trim() || null,
        role: inviteForm.role,
        expiresInHours: Number(inviteForm.expiresInHours || 48),
        note: inviteForm.note.trim() || null,
      },
    })
    latestInviteUrl.value = `${window.location.origin}/auth/register?invite=${encodeURIComponent(res.inviteToken)}`
    inviteForm.email = ''
    inviteForm.note = ''
    showInviteForm.value = false
    snackbar.success(t.value.feedback.inviteCreated)
    await loadInvites()
  } catch (err: any) {
    snackbar.error(extractErrorMessage(err, 'Failed to create invite link.'))
  } finally {
    savingInvite.value = false
  }
}

async function copyLink(url: string) {
  try {
    await navigator.clipboard.writeText(url)
    snackbar.success(t.value.feedback.inviteCopied)
  } catch {
    snackbar.info(url)
  }
}

async function revokeInvite(inv: AdminInviteSummary) {
  const ok = await confirm({
    title: t.value.feedback.confirmRevokeInviteTitle,
    message: `${inv.email || t.value.admin.anyEmail} — ${t.value.feedback.confirmRevokeInviteMsg}`,
    confirmLabel: t.value.feedback.revokeBtn,
    tone: 'danger',
  })
  if (!ok) return
  try {
    await auth.authedFetch(`${config.public.apiBase}/admin/invites/${inv.id}/revoke`, {
      method: 'POST',
    })
    snackbar.success(t.value.feedback.inviteRevoked)
    await loadInvites()
  } catch (err: any) {
    snackbar.error(extractErrorMessage(err, 'Failed to revoke invite.'))
  }
}

onMounted(async () => {
  await Promise.all([loadUsers(0), loadInvites()])
})
</script>
