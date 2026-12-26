<template>
  <div class="space-y-6">
    <!-- Header -->
    <div class="flex flex-wrap items-center justify-between gap-4">
      <div>
        <h1 class="text-2xl font-bold text-slate-900">{{ t.groups.title }}</h1>
        <p class="text-sm text-slate-500 mt-0.5">{{ t.groups.subtitle }}</p>
      </div>
      <div class="flex items-center gap-3">
        <label class="flex items-center gap-2 text-xs font-medium text-slate-600 cursor-pointer">
          <input v-model="includeArchived" type="checkbox" class="rounded border-slate-300" @change="loadAll()">
          {{ t.groups.showArchived }}
        </label>
        <UButton color="primary" @click="() => { showCreate = !showCreate }">
          {{ showCreate ? t.groups.closeForm : t.groups.newGroup }}
        </UButton>
      </div>
    </div>

    <div v-if="errorMsg" class="p-3 rounded-lg bg-rose-50 border border-rose-200 text-rose-700 text-sm">
      {{ errorMsg }}
    </div>

    <!-- Pending Invitations -->
    <div v-if="invitations.length > 0" class="bg-amber-50 border border-amber-200 rounded-xl p-4 sm:p-5 space-y-3">
      <h2 class="text-sm font-semibold text-amber-900">{{ t.groups.pendingInvitesTitle }}</h2>
      <div class="space-y-2.5">
        <div
          v-for="inv in invitations"
          :key="inv.id"
          class="bg-white border border-amber-200 rounded-lg p-3.5 flex flex-wrap items-center justify-between gap-3"
        >
          <div>
            <div class="font-semibold text-sm text-slate-900">{{ inv.groupName }}</div>
            <div class="text-xs text-slate-500">{{ inv.groupCurrencyCode }} · {{ inv.role }}</div>
          </div>
          <div class="flex items-center gap-2">
            <UButton size="xs" color="primary" @click="acceptInvite(inv)">{{ t.groups.acceptBtn }}</UButton>
            <UButton size="xs" color="neutral" variant="outline" @click="rejectInvite(inv)">{{ t.groups.declineBtn }}</UButton>
          </div>
        </div>
      </div>
    </div>

    <!-- Claimable Guest Memberships (FR-GRP-13) -->
    <div v-if="claimableGuests.length > 0" class="bg-sky-50 border border-sky-200 rounded-xl p-4 sm:p-5 space-y-3">
      <h2 class="text-sm font-semibold text-sky-900">{{ t.groups.claimableGuestsTitle }}</h2>
      <div class="space-y-2.5">
        <div
          v-for="g in claimableGuests"
          :key="g.memberId"
          class="bg-white border border-sky-200 rounded-lg p-3.5 flex flex-wrap items-center justify-between gap-3"
        >
          <div>
            <div class="font-semibold text-sm text-slate-900">{{ g.groupName }}</div>
            <div class="text-xs text-slate-500">{{ g.displayName }} ({{ g.email }}) · {{ g.groupCurrencyCode }}</div>
          </div>
          <UButton size="xs" color="primary" @click="claimGuest(g)">{{ t.groups.claimGuestBtn }}</UButton>
        </div>
      </div>
    </div>

    <!-- Create Group Form -->
    <div v-if="showCreate" class="bg-white border border-emerald-200 rounded-xl p-5 sm:p-6 shadow-xs space-y-4">
      <h2 class="font-semibold text-slate-900">{{ t.groups.createTitle }}</h2>
      <form class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4" @submit.prevent="createGroup">
        <UFormField :label="t.groups.groupName" class="sm:col-span-2" required>
          <UInput v-model="form.name" placeholder="e.g. Kampot Weekend Trip" class="w-full" required />
        </UFormField>

        <UFormField :label="t.groups.currency" required>
          <USelect v-model="form.currencyCode" :items="['USD', 'KHR']" class="w-full" />
        </UFormField>

        <UFormField :label="t.groups.startDate">
          <UInput v-model="form.startDate" type="date" class="w-full" />
        </UFormField>

        <UFormField :label="t.groups.endDate">
          <UInput v-model="form.endDate" type="date" class="w-full" />
        </UFormField>

        <UFormField :label="t.groups.description" class="sm:col-span-2 lg:col-span-3">
          <UInput v-model="form.description" placeholder="Shared hotel, meals, and transport" class="w-full" />
        </UFormField>

        <div class="sm:col-span-2 lg:col-span-4 flex justify-end gap-2">
          <UButton type="button" color="neutral" variant="ghost" @click="() => { showCreate = false }">{{ t.accounts.cancel }}</UButton>
          <UButton type="submit" color="primary" :loading="saving">{{ t.groups.createBtn }}</UButton>
        </div>
      </form>
    </div>

    <PageSkeleton v-if="loading" variant="accounts" />

    <template v-else>
      <!-- Personal Group Summary Strip (Personal Finance Integration) -->
      <div v-if="summary" class="grid grid-cols-1 sm:grid-cols-3 gap-4">
        <div class="bg-white border border-slate-200 rounded-xl p-5 shadow-xs space-y-1">
          <span class="text-xs font-medium text-slate-500">{{ t.groups.youAreOwed }} ({{ summary.baseCurrencyCode }})</span>
          <div class="text-2xl font-bold text-emerald-700">
            +{{ summary.baseCurrencySymbol }}{{ summary.totalReceivableInBase }}
          </div>
        </div>
        <div class="bg-white border border-slate-200 rounded-xl p-5 shadow-xs space-y-1">
          <span class="text-xs font-medium text-slate-500">{{ t.groups.youOwe }} ({{ summary.baseCurrencyCode }})</span>
          <div class="text-2xl font-bold text-rose-600">
            -{{ summary.baseCurrencySymbol }}{{ summary.totalPayableInBase }}
          </div>
        </div>
        <div class="bg-white border border-slate-200 rounded-xl p-5 shadow-xs space-y-1">
          <span class="text-xs font-medium text-slate-500">{{ t.groups.netPosition }} ({{ summary.baseCurrencyCode }})</span>
          <div
            class="text-2xl font-bold"
            :class="Number(summary.netGroupPositionInBase) > 0 ? 'text-emerald-700' : Number(summary.netGroupPositionInBase) < 0 ? 'text-rose-600' : 'text-slate-900'"
          >
            {{ Number(summary.netGroupPositionInBase) > 0 ? '+' : '' }}{{ summary.baseCurrencySymbol }}{{ summary.netGroupPositionInBase }}
          </div>
        </div>
      </div>

      <!-- Groups Grid -->
      <div v-if="groups.length === 0" class="bg-white border border-dashed border-slate-300 rounded-xl p-10 text-center text-sm text-slate-500">
        {{ t.groups.empty }}
      </div>

      <div v-else class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
        <NuxtLink
          v-for="g in groups"
          :key="g.id"
          :to="`/groups/${g.id}`"
          class="block bg-white border border-slate-200 rounded-xl p-5 shadow-xs space-y-4 hover:border-emerald-300 hover:shadow-sm transition-all group"
          :class="{ 'opacity-65': g.status === 'ARCHIVED' }"
        >
          <div class="flex items-start justify-between gap-2">
            <div class="min-w-0">
              <div class="font-semibold text-slate-900 group-hover:text-emerald-700 transition-colors truncate">{{ g.name }}</div>
              <div class="text-xs text-slate-500 mt-0.5">
                {{ g.currencyCode }} · {{ g.activeMemberCount }} {{ t.groups.membersWord }}
                <span v-if="g.guestCount > 0"> · {{ g.guestCount }} {{ t.groups.guestsWord }}</span>
                · {{ g.expenseCount }} {{ t.groups.expensesWord }}
              </div>
            </div>
            <UBadge size="xs" :color="g.status === 'ARCHIVED' ? 'neutral' : 'success'" variant="subtle">
              {{ g.status === 'ARCHIVED' ? t.accounts.archived : g.myRole }}
            </UBadge>
          </div>

          <p v-if="g.description" class="text-xs text-slate-600 line-clamp-2">{{ g.description }}</p>

          <div class="flex items-end justify-between gap-2 pt-2 border-t border-slate-100">
            <div>
              <div class="text-[11px] text-slate-400">{{ t.groups.totalSpent }}</div>
              <div class="text-lg font-bold text-slate-900">{{ g.currencySymbol }}{{ g.totalExpenses }}</div>
            </div>
            <div class="text-right">
              <template v-if="Number(g.myNetBalance) > 0">
                <div class="text-[11px] font-medium text-emerald-700">{{ t.groups.owedToYou }}</div>
                <div class="text-sm font-bold text-emerald-700">+{{ g.currencySymbol }}{{ g.myNetBalance }}</div>
              </template>
              <template v-else-if="Number(g.myNetBalance) < 0">
                <div class="text-[11px] font-medium text-rose-600">{{ t.groups.youOweShort }}</div>
                <div class="text-sm font-bold text-rose-600">{{ g.currencySymbol }}{{ g.myNetBalance }}</div>
              </template>
              <template v-else>
                <UBadge size="xs" color="neutral" variant="subtle">{{ t.groups.settled }}</UBadge>
              </template>
            </div>
          </div>
        </NuxtLink>
      </div>
    </template>
  </div>
</template>

<script setup lang="ts">
import type {
  ClaimableGuestItem,
  GroupDetailResponse,
  GroupInvitationItem,
  GroupListItem,
  PersonalGroupSummary,
} from '~/types/group'

definePageMeta({ middleware: 'auth' })

const auth = useAuthStore()
const config = useRuntimeConfig()
const { t } = useI18n()
const snackbar = useSnackbar()
const cache = useApiCache()

const loading = ref(true)
const includeArchived = ref(false)
const showCreate = ref(false)
const saving = ref(false)
const errorMsg = ref('')

const groups = ref<GroupListItem[]>([])
const summary = ref<PersonalGroupSummary | null>(null)
const invitations = ref<GroupInvitationItem[]>([])
const claimableGuests = ref<ClaimableGuestItem[]>([])

const form = reactive({
  name: '',
  description: '',
  currencyCode: auth.user?.baseCurrencyCode || 'USD',
  startDate: '',
  endDate: '',
})

async function loadAll(forceFresh = false) {
  const key = `groups:${includeArchived.value}`
  const cached = forceFresh !== true
    ? cache.getCached<{
      gList: GroupListItem[]
      sRes: PersonalGroupSummary
      invList: GroupInvitationItem[]
      guestList: ClaimableGuestItem[]
    }>(key)
    : undefined
  if (cached) {
    groups.value = cached.gList
    summary.value = cached.sRes
    invitations.value = cached.invList
    claimableGuests.value = cached.guestList
    loading.value = false
  } else {
    loading.value = true
  }
  errorMsg.value = ''
  try {
    const [gList, sRes, invList, guestList] = await Promise.all([
      auth.authedFetch<GroupListItem[]>(`${config.public.apiBase}/groups?includeArchived=${includeArchived.value}`),
      auth.authedFetch<PersonalGroupSummary>(`${config.public.apiBase}/groups/me/summary`),
      auth.authedFetch<GroupInvitationItem[]>(`${config.public.apiBase}/groups/invitations/me`),
      auth.authedFetch<ClaimableGuestItem[]>(`${config.public.apiBase}/groups/claimable-guests`),
    ])
    groups.value = gList
    summary.value = sRes
    invitations.value = invList
    claimableGuests.value = guestList
    cache.setCached(key, { gList, sRes, invList, guestList })
  } catch (err: any) {
    errorMsg.value = err?.data?.detail || 'Failed to load shared groups.'
  } finally {
    loading.value = false
  }
}

async function createGroup() {
  saving.value = true
  errorMsg.value = ''
  try {
    const created = await auth.authedFetch<GroupDetailResponse>(`${config.public.apiBase}/groups`, {
      method: 'POST',
      body: {
        name: form.name,
        description: form.description || null,
        currencyCode: form.currencyCode,
        startDate: form.startDate || null,
        endDate: form.endDate || null,
      },
    })
    snackbar.success(t.value.feedback.groupCreated, created.name)
    cache.invalidate('groups:')
    await navigateTo(`/groups/${created.id}`)
  } catch (err: any) {
    const msg = err?.data?.detail || 'Failed to create group.'
    errorMsg.value = msg
    snackbar.error(msg)
  } finally {
    saving.value = false
  }
}

async function acceptInvite(inv: GroupInvitationItem) {
  try {
    await auth.authedFetch(`${config.public.apiBase}/groups/invitations/${inv.id}/accept`, { method: 'POST' })
    snackbar.success(t.value.feedback.inviteAccepted, inv.groupName)
    await navigateTo(`/groups/${inv.groupId}`)
  } catch (err: any) {
    snackbar.error(err?.data?.detail || 'Failed to accept invitation.')
  }
}

async function rejectInvite(inv: GroupInvitationItem) {
  try {
    await auth.authedFetch(`${config.public.apiBase}/groups/invitations/${inv.id}/reject`, { method: 'POST' })
    snackbar.info(t.value.feedback.inviteRejected, inv.groupName)
    cache.invalidate('groups:')
    await loadAll(true)
  } catch (err: any) {
    snackbar.error(err?.data?.detail || 'Failed to decline invitation.')
  }
}

async function claimGuest(g: ClaimableGuestItem) {
  try {
    await auth.authedFetch(`${config.public.apiBase}/groups/${g.groupId}/members/${g.memberId}/claim`, { method: 'POST' })
    snackbar.success(t.value.feedback.guestClaimed, g.groupName)
    await navigateTo(`/groups/${g.groupId}`)
  } catch (err: any) {
    snackbar.error(err?.data?.detail || 'Failed to claim guest membership.')
  }
}

onMounted(loadAll)
</script>
