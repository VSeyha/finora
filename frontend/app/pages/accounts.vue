<template>
  <div class="space-y-6">
    <div class="flex flex-wrap items-center justify-between gap-4">
      <div>
        <h1 class="text-2xl font-bold text-slate-900">{{ t.accounts.title }}</h1>
        <p class="text-sm text-slate-500">
          {{ t.accounts.subtitle }}
        </p>
      </div>
      <div class="flex items-center gap-3">
        <label class="flex items-center gap-2 text-xs font-medium text-slate-600 cursor-pointer">
          <input v-model="includeArchived" type="checkbox" class="rounded border-slate-300" @change="loadAccounts()">
          {{ t.accounts.showArchived }}
        </label>
        <UButton color="primary" @click="() => { showCreate = !showCreate }">
          {{ showCreate ? t.accounts.closeForm : t.accounts.newAccount }}
        </UButton>
      </div>
    </div>

    <div v-if="errorMsg" class="p-3 rounded-lg bg-rose-50 border border-rose-200 text-rose-700 text-sm">
      {{ errorMsg }}
    </div>

    <PageSkeleton v-if="loading" variant="accounts" />

    <template v-else>
    <!-- Summary Strip -->
    <div v-if="overview" class="grid grid-cols-1 sm:grid-cols-3 gap-4">
      <div class="bg-white border border-slate-200 rounded-xl p-5 shadow-xs space-y-1">
        <span class="text-sm font-medium text-slate-500">{{ t.accounts.netWorth }} ({{ overview.baseCurrencyCode }})</span>
        <div class="text-2xl font-bold text-slate-900">
          {{ overview.baseCurrencySymbol }}{{ overview.netWorth }}
        </div>
        <p class="text-xs text-slate-500">{{ t.accounts.netWorthSub }}</p>
      </div>
      <div class="bg-white border border-slate-200 rounded-xl p-5 shadow-xs space-y-1">
        <span class="text-sm font-medium text-slate-500">{{ t.accounts.totalAssets }}</span>
        <div class="text-2xl font-bold text-emerald-700">
          {{ overview.baseCurrencySymbol }}{{ overview.totalAssets }}
        </div>
        <p class="text-xs text-slate-500">{{ assetAccounts.length }} {{ t.accounts.activeAssetCount }}</p>
      </div>
      <div class="bg-white border border-slate-200 rounded-xl p-5 shadow-xs space-y-1">
        <span class="text-sm font-medium text-slate-500">{{ t.accounts.creditLiabilities }}</span>
        <div class="text-2xl font-bold text-rose-600">
          {{ overview.baseCurrencySymbol }}{{ overview.totalLiabilities }}
        </div>
        <p class="text-xs text-slate-500">{{ liabilityAccounts.length }} {{ t.accounts.activeCardCount }}</p>
      </div>
    </div>

    <!-- Create Account Panel -->
    <div v-if="showCreate" class="bg-white border border-emerald-200 rounded-xl p-6 shadow-xs space-y-4">
      <h2 class="font-semibold text-slate-900">{{ t.accounts.createTitle }}</h2>
      <form class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4" @submit.prevent="createAccount">
        <UFormField :label="t.accounts.accountName" required>
          <UInput v-model="form.name" placeholder="e.g. ABA Bank Savings" class="w-full" required />
        </UFormField>

        <UFormField :label="t.accounts.accountType" required>
          <USelect v-model="form.type" :items="['CASH', 'BANK', 'EWALLET', 'CREDIT_CARD']" class="w-full" />
        </UFormField>

        <UFormField :label="t.accounts.currency" required>
          <USelect v-model="form.currencyCode" :items="['USD', 'KHR']" class="w-full" />
        </UFormField>

        <UFormField :label="form.type === 'CREDIT_CARD' ? t.accounts.currentOwed : t.accounts.openingBalance" required>
          <UInput v-model="form.openingBalance" type="number" step="0.01" min="0" class="w-full" required />
        </UFormField>

        <UFormField v-if="form.type === 'CREDIT_CARD'" :label="t.accounts.creditLimit">
          <UInput v-model="form.creditLimit" type="number" step="0.01" min="0" placeholder="5000.00" class="w-full" />
        </UFormField>

        <div v-else class="flex items-end pb-2">
          <label class="flex items-center gap-2 text-sm text-slate-700 cursor-pointer">
            <input v-model="form.allowOverdraft" type="checkbox" class="rounded border-slate-300">
            {{ t.accounts.allowOverdraft }}
          </label>
        </div>

        <div class="sm:col-span-2 lg:col-span-3 flex justify-end gap-2 pt-2">
          <UButton color="neutral" variant="ghost" @click="() => { showCreate = false }">{{ t.accounts.cancel }}</UButton>
          <UButton type="submit" color="primary" :loading="saving">{{ t.accounts.createBtn }}</UButton>
        </div>
      </form>
    </div>

    <!-- Asset Accounts -->
    <div class="space-y-3">
      <h2 class="text-sm font-semibold uppercase tracking-wider text-slate-500">{{ t.accounts.assetSection }}</h2>
      <div v-if="assetAccounts.length === 0" class="bg-white border border-dashed border-slate-300 rounded-xl p-8 text-center text-sm text-slate-500">
        {{ t.accounts.emptyAssets }}
      </div>
      <div v-else class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
        <div
          v-for="acct in assetAccounts"
          :key="acct.id"
          role="button"
          tabindex="0"
          class="bg-white border border-slate-200 rounded-xl p-5 shadow-xs space-y-3 cursor-pointer hover:border-emerald-300 hover:shadow-sm transition-all group"
          :class="{ 'opacity-60': acct.archived }"
          @click="openAccountTransactions(acct)"
          @keydown.enter="openAccountTransactions(acct)"
        >
          <div class="flex items-start justify-between gap-2">
            <div>
              <div class="font-semibold text-slate-900 group-hover:text-emerald-700 transition-colors">{{ acct.name }}</div>
              <div class="text-xs text-slate-500">{{ acct.type }} · {{ acct.currencyCode }}</div>
            </div>
            <UBadge :color="acct.archived ? 'neutral' : 'success'" variant="subtle">
              {{ acct.archived ? t.accounts.archived : t.accounts.active }}
            </UBadge>
          </div>
          <div>
            <div class="text-2xl font-bold text-slate-900">
              {{ acct.currencySymbol }}{{ acct.currentBalance }}
            </div>
            <div v-if="acct.currencyCode !== acct.baseCurrencyCode" class="text-xs text-slate-500">
              ≈ {{ overview?.baseCurrencySymbol }}{{ acct.currentBalanceInBase }} {{ acct.baseCurrencyCode }}
            </div>
          </div>
          <div class="flex items-center justify-between gap-2 pt-2 border-t border-slate-100">
            <span class="text-xs font-medium text-emerald-700 group-hover:underline">
              {{ t.accounts.viewTransactions }} →
            </span>
            <div class="flex items-center gap-1">
              <UButton size="xs" color="neutral" variant="ghost" @click.stop="openRename(acct)">
                {{ t.accounts.edit }}
              </UButton>
              <UButton v-if="!acct.archived" size="xs" color="neutral" variant="ghost" @click.stop="archiveAccount(acct)">
                {{ t.accounts.archive }}
              </UButton>
              <UButton size="xs" color="error" variant="ghost" @click.stop="deleteAccount(acct)">
                {{ t.accounts.delete }}
              </UButton>
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- Credit Card Liabilities -->
    <div v-if="liabilityAccounts.length > 0" class="space-y-3">
      <h2 class="text-sm font-semibold uppercase tracking-wider text-rose-600">{{ t.accounts.creditLiabilities }}</h2>
      <div class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
        <div
          v-for="acct in liabilityAccounts"
          :key="acct.id"
          role="button"
          tabindex="0"
          class="bg-white border border-rose-200 rounded-xl p-5 shadow-xs space-y-3 cursor-pointer hover:border-rose-300 hover:shadow-sm transition-all group"
          :class="{ 'opacity-60': acct.archived }"
          @click="openAccountTransactions(acct)"
          @keydown.enter="openAccountTransactions(acct)"
        >
          <div class="flex items-start justify-between gap-2">
            <div>
              <div class="font-semibold text-slate-900 group-hover:text-rose-700 transition-colors">{{ acct.name }}</div>
              <div class="text-xs text-slate-500">{{ t.accounts.creditCardLabel }} · {{ acct.currencyCode }}</div>
            </div>
            <UBadge color="error" variant="subtle">{{ t.accounts.liability }}</UBadge>
          </div>
          <div>
            <div class="text-2xl font-bold text-rose-600">
              {{ acct.currencySymbol }}{{ acct.currentBalance }} {{ t.accounts.owed }}
            </div>
            <div v-if="acct.creditLimit" class="text-xs text-slate-500">
              {{ t.accounts.creditLimitLabel }}: {{ acct.currencySymbol }}{{ acct.creditLimit }}
            </div>
          </div>
          <div class="flex items-center justify-between gap-2 pt-2 border-t border-slate-100">
            <span class="text-xs font-medium text-rose-600 group-hover:underline">
              {{ t.accounts.viewTransactions }} →
            </span>
            <div class="flex items-center gap-1">
              <UButton size="xs" color="neutral" variant="ghost" @click.stop="openRename(acct)">
                {{ t.accounts.edit }}
              </UButton>
              <UButton v-if="!acct.archived" size="xs" color="neutral" variant="ghost" @click.stop="archiveAccount(acct)">
                {{ t.accounts.archive }}
              </UButton>
              <UButton size="xs" color="error" variant="ghost" @click.stop="deleteAccount(acct)">
                {{ t.accounts.delete }}
              </UButton>
            </div>
          </div>
        </div>
      </div>
    </div>
    </template>

    <!-- Rename Account Modal -->
    <ClientOnly>
      <Teleport to="body">
        <div
          v-if="editingAccount"
          role="dialog"
          aria-modal="true"
          :aria-label="t.accounts.renameTitle"
          class="fixed inset-0 z-[115] flex items-center justify-center p-4"
        >
          <div class="fixed inset-0 bg-slate-900/50 backdrop-blur-[1px]" @click="closeRename" />
          <form
            class="relative z-10 w-full max-w-md rounded-2xl bg-white shadow-2xl border border-slate-200 p-5 sm:p-6 space-y-4"
            @submit.prevent="submitRename"
          >
            <div class="flex items-center justify-between gap-2">
              <h3 class="text-base font-semibold text-slate-900">{{ t.accounts.renameTitle }}</h3>
              <button
                type="button"
                aria-label="Close"
                class="w-8 h-8 rounded-lg flex items-center justify-center text-slate-500 hover:bg-slate-100 cursor-pointer"
                @click="closeRename"
              >
                <svg class="w-4 h-4 pointer-events-none" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24">
                  <path stroke-linecap="round" stroke-linejoin="round" d="M6 18L18 6M6 6l12 12" />
                </svg>
              </button>
            </div>

            <UFormField :label="t.accounts.accountName" required>
              <UInput
                v-model="renameValue"
                placeholder="e.g. ABA Bank Savings"
                class="w-full"
                autofocus
                required
              />
            </UFormField>

            <div class="flex flex-col-reverse sm:flex-row sm:justify-end gap-2 pt-1">
              <UButton type="button" color="neutral" variant="ghost" class="justify-center" @click="closeRename">
                {{ t.accounts.cancel }}
              </UButton>
              <UButton type="submit" color="primary" class="justify-center" :loading="renaming" :disabled="!renameValue.trim()">
                {{ t.accounts.renameSave }}
              </UButton>
            </div>
          </form>
        </div>
      </Teleport>
    </ClientOnly>
  </div>
</template>

<script setup lang="ts">
import type { AccountItem, AccountType, AccountsOverview } from '~/types/finance'

definePageMeta({ middleware: 'auth' })

const auth = useAuthStore()
const config = useRuntimeConfig()
const { t } = useI18n()
const { confirm } = useConfirm()
const snackbar = useSnackbar()
const cache = useApiCache()

const overview = ref<AccountsOverview | null>(null)
const loading = ref(true)
const includeArchived = ref(false)
const showCreate = ref(false)
const saving = ref(false)
const errorMsg = ref('')
const editingAccount = ref<AccountItem | null>(null)
const renameValue = ref('')
const renaming = ref(false)

const form = reactive({
  name: '',
  type: 'BANK' as AccountType,
  currencyCode: auth.user?.baseCurrencyCode || 'USD',
  openingBalance: '0.00',
  allowOverdraft: false,
  creditLimit: '',
})

const assetAccounts = computed(() => (overview.value?.accounts || []).filter(a => !a.liability))
const liabilityAccounts = computed(() => (overview.value?.accounts || []).filter(a => a.liability))

function openAccountTransactions(acct: AccountItem) {
  navigateTo({ path: '/transactions', query: { accountId: acct.id } })
}

function openRename(acct: AccountItem) {
  editingAccount.value = acct
  renameValue.value = acct.name
}

function closeRename() {
  editingAccount.value = null
  renameValue.value = ''
}

async function submitRename() {
  if (!editingAccount.value) return
  const nextName = renameValue.value.trim()
  if (!nextName) return
  renaming.value = true
  errorMsg.value = ''
  try {
    await $fetch(`${config.public.apiBase}/accounts/${editingAccount.value.id}`, {
      method: 'PATCH',
      headers: auth.authHeaders(),
      credentials: 'include',
      body: { name: nextName },
    })
    snackbar.success(t.value.feedback.accountUpdated, nextName)
    cache.invalidate(['accounts:', 'dashboard:', 'tx:'])
    closeRename()
    await loadAccounts(true)
  } catch (err: any) {
    const msg = err?.data?.detail || 'Failed to update account name.'
    errorMsg.value = msg
    snackbar.error(msg)
  } finally {
    renaming.value = false
  }
}

async function loadAccounts(forceFresh = false) {
  const key = `accounts:${includeArchived.value}`
  const cached = forceFresh !== true ? cache.getCached<AccountsOverview>(key) : undefined
  if (cached) {
    overview.value = cached
    loading.value = false
  } else {
    loading.value = true
  }
  errorMsg.value = ''
  try {
    const fresh = await auth.authedFetch<AccountsOverview>(
      `${config.public.apiBase}/accounts?includeArchived=${includeArchived.value}`,
    )
    overview.value = fresh
    cache.setCached(key, fresh)
  } catch (err: any) {
    errorMsg.value = err?.data?.detail || 'Failed to load accounts.'
  } finally {
    loading.value = false
  }
}

async function createAccount() {
  saving.value = true
  errorMsg.value = ''
  const createdName = form.name
  try {
    await $fetch(`${config.public.apiBase}/accounts`, {
      method: 'POST',
      headers: auth.authHeaders(),
      credentials: 'include',
      body: {
        name: form.name,
        type: form.type,
        currencyCode: form.currencyCode,
        openingBalance: Number(form.openingBalance),
        allowOverdraft: form.allowOverdraft,
        creditLimit: form.type === 'CREDIT_CARD' && form.creditLimit ? Number(form.creditLimit) : null,
      },
    })
    form.name = ''
    form.openingBalance = '0.00'
    form.creditLimit = ''
    showCreate.value = false
    snackbar.success(t.value.feedback.accountCreated, createdName)
    cache.invalidate(['accounts:', 'dashboard:', 'tx:'])
    await loadAccounts(true)
  } catch (err: any) {
    const msg = err?.data?.detail || 'Failed to create account.'
    errorMsg.value = msg
    snackbar.error(msg)
  } finally {
    saving.value = false
  }
}

async function archiveAccount(acct: AccountItem) {
  const ok = await confirm({
    title: t.value.feedback.confirmArchiveAccountTitle,
    message: `${acct.name} — ${t.value.feedback.confirmArchiveAccountMsg}`,
    confirmLabel: t.value.feedback.archiveBtn,
    tone: 'warning',
  })
  if (!ok) return
  errorMsg.value = ''
  try {
    await $fetch(`${config.public.apiBase}/accounts/${acct.id}/archive`, {
      method: 'POST',
      headers: auth.authHeaders(),
      credentials: 'include',
    })
    snackbar.success(t.value.feedback.accountArchived, acct.name)
    cache.invalidate(['accounts:', 'dashboard:', 'tx:'])
    await loadAccounts(true)
  } catch (err: any) {
    const msg = err?.data?.detail || 'Could not archive account.'
    errorMsg.value = msg
    snackbar.error(msg)
  }
}

async function deleteAccount(acct: AccountItem) {
  const ok = await confirm({
    title: t.value.feedback.confirmDeleteAccountTitle,
    message: `${acct.name} — ${t.value.feedback.confirmDeleteAccountMsg}`,
    confirmLabel: t.value.feedback.deleteBtn,
    tone: 'danger',
  })
  if (!ok) return
  errorMsg.value = ''
  try {
    await $fetch(`${config.public.apiBase}/accounts/${acct.id}`, {
      method: 'DELETE',
      headers: auth.authHeaders(),
      credentials: 'include',
    })
    snackbar.success(t.value.feedback.accountDeleted, acct.name)
    cache.invalidate(['accounts:', 'dashboard:', 'tx:'])
    await loadAccounts(true)
  } catch (err: any) {
    const msg = err?.data?.detail || 'Could not delete account.'
    errorMsg.value = msg
    snackbar.error(msg)
  }
}

onMounted(loadAccounts)
</script>
