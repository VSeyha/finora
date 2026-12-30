<template>
  <div class="space-y-6">
    <div class="flex flex-wrap items-center justify-between gap-4">
      <div>
        <h1 class="text-2xl font-bold text-slate-900">{{ t.transactions.title }}</h1>
        <p class="text-sm text-slate-500">
          {{ t.transactions.subtitle }}
        </p>
      </div>
      <UButton color="primary" @click="() => { showForm = !showForm }">
        {{ showForm ? t.transactions.closeForm : t.transactions.newTx }}
      </UButton>
    </div>

    <div v-if="errorMsg" class="p-3 rounded-lg bg-rose-50 border border-rose-200 text-rose-700 text-sm">
      {{ errorMsg }}
    </div>
    <div v-if="successMsg" class="p-3 rounded-lg bg-emerald-50 border border-emerald-200 text-emerald-800 text-sm">
      {{ successMsg }}
    </div>

    <!-- Quick-Add Panel (Expense / Income / Transfer) -->
    <div v-if="showForm" class="bg-white border border-emerald-200 rounded-xl p-6 shadow-xs space-y-4">
      <div class="flex flex-wrap items-center gap-2">
        <UButton
          v-for="tab in (['EXPENSE', 'INCOME', 'TRANSFER'] as const)"
          :key="tab"
          size="sm"
          :color="mode === tab ? 'primary' : 'neutral'"
          :variant="mode === tab ? 'solid' : 'outline'"
          @click="() => { mode = tab }"
        >
          {{ tab === 'EXPENSE' ? t.transactions.expense : tab === 'INCOME' ? t.transactions.income : t.transactions.transfer }}
        </UButton>
      </div>

      <!-- Income / Expense Form -->
      <form v-if="mode !== 'TRANSFER'" class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4" @submit.prevent="submitTransaction">
        <UFormField :label="t.transactions.account" required>
          <select v-model="txForm.accountId" class="w-full h-9 rounded-md border border-slate-300 bg-white px-3 text-sm" required>
            <option value="" disabled>{{ t.transactions.selectAccount }}</option>
            <option v-for="a in activeAccounts" :key="a.id" :value="a.id">
              {{ a.name }} ({{ a.currencyCode }} · {{ a.currencySymbol }}{{ a.currentBalance }})
            </option>
          </select>
        </UFormField>

        <UFormField :label="t.transactions.category" required>
          <select v-model="txForm.categoryId" class="w-full h-9 rounded-md border border-slate-300 bg-white px-3 text-sm" required>
            <option value="" disabled>{{ t.transactions.selectCategory }}</option>
            <option v-for="c in matchingCategories" :key="c.id" :value="c.id">
              {{ c.name }}
            </option>
          </select>
        </UFormField>

        <UFormField :label="t.transactions.amount" required>
          <UInput v-model="txForm.amount" type="number" step="0.01" min="0.01" placeholder="25.00" class="w-full" required />
        </UFormField>

        <UFormField :label="t.transactions.date" required>
          <UInput v-model="txForm.transactionDate" type="datetime-local" class="w-full" required />
        </UFormField>

        <UFormField :label="t.transactions.description" class="sm:col-span-2">
          <UInput v-model="txForm.description" :placeholder="t.transactions.descPlaceholder" class="w-full" />
        </UFormField>

        <div class="sm:col-span-2 lg:col-span-3 flex justify-end gap-2">
          <UButton color="neutral" variant="ghost" @click="() => { showForm = false }">{{ t.accounts.cancel }}</UButton>
          <UButton type="submit" color="primary" :loading="saving">
            {{ mode === 'INCOME' ? t.transactions.recordIncome : t.transactions.recordExpense }}
          </UButton>
        </div>
      </form>

      <!-- Atomic Transfer Form -->
      <form v-else class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4" @submit.prevent="submitTransfer">
        <UFormField :label="t.transactions.sourceAccount" required>
          <select v-model="transferForm.sourceAccountId" class="w-full h-9 rounded-md border border-slate-300 bg-white px-3 text-sm" required @change="fetchTransferRate">
            <option value="" disabled>{{ t.transactions.selectSource }}</option>
            <option v-for="a in activeAccounts" :key="a.id" :value="a.id">
              {{ a.name }} ({{ a.currencyCode }} · {{ a.currencySymbol }}{{ a.currentBalance }})
            </option>
          </select>
        </UFormField>

        <UFormField :label="t.transactions.destAccount" required>
          <select v-model="transferForm.destinationAccountId" class="w-full h-9 rounded-md border border-slate-300 bg-white px-3 text-sm" required @change="fetchTransferRate">
            <option value="" disabled>{{ t.transactions.selectDestination }}</option>
            <option v-for="a in activeAccounts" :key="a.id" :value="a.id">
              {{ a.name }} ({{ a.currencyCode }})
            </option>
          </select>
        </UFormField>

        <UFormField :label="t.transactions.amount" required>
          <UInput v-model="transferForm.amount" type="number" step="0.01" min="0.01" placeholder="100.00" class="w-full" required />
        </UFormField>

        <UFormField :label="t.transactions.transferDate" required>
          <UInput v-model="transferForm.transferDate" type="datetime-local" class="w-full" required />
        </UFormField>

        <UFormField :label="t.transactions.exchangeRate">
          <UInput v-model="transferForm.exchangeRate" type="number" step="0.000001" placeholder="1.00" class="w-full" />
        </UFormField>

        <UFormField :label="t.transactions.description">
          <UInput v-model="transferForm.description" :placeholder="t.transactions.transferDescPlaceholder" class="w-full" />
        </UFormField>

        <div class="sm:col-span-2 lg:col-span-3 flex justify-end gap-2">
          <UButton color="neutral" variant="ghost" @click="() => { showForm = false }">{{ t.accounts.cancel }}</UButton>
          <UButton type="submit" color="primary" :loading="saving">{{ t.transactions.executeTransfer }}</UButton>
        </div>
      </form>
    </div>

    <!-- Selected Account Context Banner -->
    <div
      v-if="selectedAccount"
      class="bg-emerald-50/80 border border-emerald-200 rounded-xl p-4 flex flex-wrap items-center justify-between gap-3"
    >
      <div class="min-w-0 space-y-0.5">
        <div class="text-xs font-medium text-emerald-700">
          {{ t.transactions.filteredByAccount }}
        </div>
        <div class="flex flex-wrap items-center gap-2">
          <span class="font-bold text-slate-900">{{ selectedAccount.name }}</span>
          <UBadge size="xs" variant="subtle" :color="selectedAccount.archived ? 'neutral' : 'success'">
            {{ selectedAccount.type }} · {{ selectedAccount.currencyCode }}
          </UBadge>
          <span class="text-sm font-semibold text-emerald-800">
            {{ selectedAccount.currencySymbol }}{{ selectedAccount.currentBalance }}
          </span>
        </div>
      </div>
      <div class="flex flex-wrap items-center gap-2">
        <NuxtLink to="/accounts">
          <UButton size="xs" color="neutral" variant="outline">{{ t.transactions.backToAccounts }}</UButton>
        </NuxtLink>
        <UButton size="xs" color="neutral" variant="ghost" @click="clearAccountFilter">
          {{ t.transactions.showAllAccounts }}
        </UButton>
      </div>
    </div>

    <!-- Filters Bar -->
    <div class="@container bg-white border border-slate-200 rounded-xl p-4">
      <div class="grid grid-cols-1 @[480px]:grid-cols-2 @[640px]:grid-cols-3 @[1060px]:grid-cols-[minmax(0,1.4fr)_minmax(0,1fr)_minmax(0,1fr)_minmax(0,1fr)_minmax(0,1fr)_auto] gap-3 items-center">
        <UInput
          v-model="filters.q"
          :placeholder="t.transactions.searchPlaceholder"
          class="w-full min-w-0 @[480px]:col-span-2 @[640px]:col-span-1"
          :ui="{ base: 'h-9 min-w-0' }"
          @keyup.enter="loadTransactions(0)"
        />
        <select
          v-model="filters.type"
          class="w-full min-w-0 h-9 rounded-md border border-slate-300 bg-white px-3 text-sm"
          @change="loadTransactions(0)"
        >
          <option value="">{{ t.transactions.allTypes }}</option>
          <option value="INCOME">{{ t.transactions.income }}</option>
          <option value="EXPENSE">{{ t.transactions.expense }}</option>
          <option value="TRANSFER_OUT">{{ t.transactions.transferOut }}</option>
          <option value="TRANSFER_IN">{{ t.transactions.transferIn }}</option>
        </select>
        <select
          v-model="filters.accountId"
          class="w-full min-w-0 h-9 rounded-md border border-slate-300 bg-white px-3 text-sm"
          @change="onAccountFilterChange"
        >
          <option value="">{{ t.transactions.allAccounts }}</option>
          <option v-for="a in allAccounts" :key="a.id" :value="a.id">
            {{ a.name }}{{ a.archived ? ` (${t.accounts.archived})` : '' }}
          </option>
        </select>
        <UInput
          v-model="filters.fromDate"
          type="date"
          class="w-full min-w-0"
          :ui="{ base: 'h-9 min-w-0' }"
          @change="loadTransactions(0)"
        />
        <UInput
          v-model="filters.toDate"
          type="date"
          class="w-full min-w-0"
          :ui="{ base: 'h-9 min-w-0' }"
          @change="loadTransactions(0)"
        />
        <UButton
          color="neutral"
          variant="outline"
          class="h-9 w-full @[480px]:col-span-2 @[640px]:col-span-1 @[1060px]:w-auto justify-center whitespace-nowrap px-4 shrink-0"
          @click="loadTransactions(0)"
        >
          {{ t.transactions.filter }}
        </UButton>
      </div>
    </div>

    <!-- Transactions List: Skeleton or Mobile Cards (< md) + Desktop Table (md+) -->
    <PageSkeleton v-if="loading" variant="table" />
    <div v-else class="bg-white border border-slate-200 rounded-xl overflow-hidden shadow-xs">
      <!-- Mobile Card View -->
      <div class="md:hidden divide-y divide-slate-100">
        <div v-if="pageData.content.length === 0" class="p-8 text-center text-sm text-slate-500">
          {{ t.transactions.empty }}
        </div>
        <div v-for="tx in pageData.content" :key="tx.id" class="p-4 space-y-2">
          <div class="flex items-start justify-between gap-3">
            <div class="min-w-0">
              <div class="font-semibold text-sm text-slate-900 truncate">{{ tx.description || tx.categoryName || tx.type }}</div>
              <div class="text-xs text-slate-500 mt-0.5">{{ formatTransactionDateTime(tx.transactionDate, locale) }} · {{ tx.accountName }}</div>
            </div>
            <div
              class="font-bold text-sm whitespace-nowrap shrink-0"
              :class="tx.type === 'INCOME' || tx.type === 'TRANSFER_IN' ? 'text-emerald-700' : 'text-slate-900'"
            >
              {{ tx.type === 'INCOME' || tx.type === 'TRANSFER_IN' ? '+' : '-' }}{{ tx.currencySymbol }}{{ tx.amount }}
            </div>
          </div>
          <div class="flex items-center justify-between gap-2 pt-1">
            <div class="flex items-center gap-2 min-w-0">
              <UBadge
                size="xs"
                variant="subtle"
                :color="tx.type === 'INCOME' ? 'success' : tx.type === 'EXPENSE' ? 'error' : 'neutral'"
              >
                {{ tx.type }}
              </UBadge>
              <span class="text-xs text-slate-500 truncate">{{ tx.categoryName || t.transactions.internalTransfer }}</span>
            </div>
            <UButton size="xs" color="error" variant="ghost" @click="deleteTx(tx)">
              {{ t.transactions.delete }}
            </UButton>
          </div>
        </div>
      </div>

      <!-- Desktop Table View -->
      <div class="hidden md:block overflow-x-auto">
        <table class="w-full text-sm">
          <thead class="bg-slate-50 border-b border-slate-200 text-xs font-semibold uppercase tracking-wider text-slate-500">
            <tr>
              <th class="text-left px-4 py-3">{{ t.transactions.date }}</th>
              <th class="text-left px-4 py-3">{{ t.transactions.description }}</th>
              <th class="text-left px-4 py-3">{{ t.transactions.category }}</th>
              <th class="text-left px-4 py-3">{{ t.transactions.account }}</th>
              <th class="text-left px-4 py-3">{{ t.transactions.type }}</th>
              <th class="text-right px-4 py-3">{{ t.transactions.amount }}</th>
              <th class="text-right px-4 py-3">{{ t.transactions.actions }}</th>
            </tr>
          </thead>
          <tbody class="divide-y divide-slate-100">
            <tr v-if="pageData.content.length === 0">
              <td colspan="7" class="px-4 py-10 text-center text-slate-500">
                {{ t.transactions.empty }}
              </td>
            </tr>
            <tr v-for="tx in pageData.content" :key="tx.id" class="hover:bg-slate-50/70">
              <td class="px-4 py-3 text-slate-500 whitespace-nowrap">{{ formatTransactionDateTime(tx.transactionDate, locale) }}</td>
              <td class="px-4 py-3 font-medium text-slate-900">{{ tx.description || '—' }}</td>
              <td class="px-4 py-3 text-slate-600">{{ tx.categoryName || t.transactions.internalTransfer }}</td>
              <td class="px-4 py-3 text-slate-600">{{ tx.accountName }}</td>
              <td class="px-4 py-3">
                <UBadge
                  size="xs"
                  variant="subtle"
                  :color="tx.type === 'INCOME' ? 'success' : tx.type === 'EXPENSE' ? 'error' : 'neutral'"
                >
                  {{ tx.type }}
                </UBadge>
              </td>
              <td class="px-4 py-3 text-right font-semibold whitespace-nowrap"
                  :class="tx.type === 'INCOME' || tx.type === 'TRANSFER_IN' ? 'text-emerald-700' : 'text-slate-900'">
                {{ tx.type === 'INCOME' || tx.type === 'TRANSFER_IN' ? '+' : '-' }}{{ tx.currencySymbol }}{{ tx.amount }}
              </td>
              <td class="px-4 py-3 text-right whitespace-nowrap">
                <UButton size="xs" color="error" variant="ghost" @click="deleteTx(tx)">
                  {{ t.transactions.delete }}
                </UButton>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <!-- Pagination -->
      <div v-if="pageData.totalPages > 1" class="flex flex-wrap items-center justify-between gap-2 px-4 py-3 border-t border-slate-100 text-xs text-slate-500">
        <span>{{ t.transactions.showingPage }} {{ pageData.page + 1 }} {{ t.transactions.ofWord }} {{ pageData.totalPages }} ({{ pageData.totalElements }} {{ t.transactions.totalWord }})</span>
        <div class="flex gap-2">
          <UButton size="xs" color="neutral" variant="outline" :disabled="pageData.page === 0" @click="loadTransactions(pageData.page - 1)">
            {{ t.transactions.previous }}
          </UButton>
          <UButton size="xs" color="neutral" variant="outline" :disabled="pageData.page + 1 >= pageData.totalPages" @click="loadTransactions(pageData.page + 1)">
            {{ t.transactions.next }}
          </UButton>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import type { AccountItem, AccountsOverview, CategoryItem, PageResponse, TransactionItem } from '~/types/finance'

definePageMeta({ middleware: 'auth' })

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const config = useRuntimeConfig()
const { t, locale } = useI18n()
const { confirm } = useConfirm()
const snackbar = useSnackbar()
const cache = useApiCache()
let searchDebounceTimer: ReturnType<typeof setTimeout> | null = null

const allAccounts = ref<AccountItem[]>([])
const activeAccounts = computed(() => allAccounts.value.filter(a => !a.archived))
const categories = ref<CategoryItem[]>([])
const pageData = ref<PageResponse<TransactionItem>>({
  content: [], page: 0, size: 20, totalElements: 0, totalPages: 0,
})

const showForm = ref(false)
const loading = ref(true)
const mode = ref<'EXPENSE' | 'INCOME' | 'TRANSFER'>('EXPENSE')
const saving = ref(false)
const errorMsg = ref('')
const successMsg = ref('')

const txForm = reactive({
  accountId: '',
  categoryId: '',
  amount: '',
  transactionDate: nowLocalDateTimeInput(),
  description: '',
})

const transferForm = reactive({
  sourceAccountId: '',
  destinationAccountId: '',
  amount: '',
  exchangeRate: '',
  transferDate: nowLocalDateTimeInput(),
  description: '',
})

const filters = reactive({
  q: '',
  type: '',
  accountId: typeof route.query.accountId === 'string' ? route.query.accountId : '',
  fromDate: '',
  toDate: '',
})

const selectedAccount = computed(() =>
  filters.accountId ? allAccounts.value.find(a => a.id === filters.accountId) || null : null,
)

const matchingCategories = computed(() =>
  categories.value.filter(c => c.type === (mode.value === 'INCOME' ? 'INCOME' : 'EXPENSE')),
)

watch(mode, () => {
  txForm.categoryId = ''
})

watch(() => route.query.accountId, async (nextId) => {
  const normalized = typeof nextId === 'string' ? nextId : ''
  if (filters.accountId !== normalized) {
    filters.accountId = normalized
    syncFormDefaultAccount()
    await loadTransactions(0)
  }
})

function syncFormDefaultAccount() {
  if (filters.accountId && activeAccounts.value.some(a => a.id === filters.accountId)) {
    txForm.accountId = filters.accountId
  }
}

async function onAccountFilterChange() {
  syncFormDefaultAccount()
  const nextQuery = { ...route.query }
  if (filters.accountId) {
    nextQuery.accountId = filters.accountId
  } else {
    delete nextQuery.accountId
  }
  await router.replace({ query: nextQuery })
  await loadTransactions(0)
}

async function clearAccountFilter() {
  filters.accountId = ''
  await onAccountFilterChange()
}

watch(() => filters.q, () => {
  if (searchDebounceTimer) clearTimeout(searchDebounceTimer)
  searchDebounceTimer = setTimeout(() => {
    loadTransactions(0)
  }, 300)
})

onBeforeUnmount(() => {
  if (searchDebounceTimer) clearTimeout(searchDebounceTimer)
})

async function loadReferenceData(forceFresh = false) {
  const cachedAccounts = !forceFresh ? cache.getCached<AccountsOverview>('accounts:true') : undefined
  const cachedCats = !forceFresh ? cache.getCached<CategoryItem[]>('categories:all') : undefined
  if (cachedAccounts) {
    allAccounts.value = cachedAccounts.accounts
    syncFormDefaultAccount()
  }
  if (cachedCats) {
    categories.value = cachedCats
  }
  const [acctOverview, catList] = await Promise.all([
    auth.authedFetch<AccountsOverview>(`${config.public.apiBase}/accounts?includeArchived=true`),
    auth.authedFetch<CategoryItem[]>(`${config.public.apiBase}/categories`),
  ])
  allAccounts.value = acctOverview.accounts
  categories.value = catList
  cache.setCached('accounts:true', acctOverview)
  cache.setCached('categories:all', catList)
  syncFormDefaultAccount()
}

async function loadTransactions(page = 0, forceFresh = false) {
  const params = new URLSearchParams({ page: String(page), size: '20' })
  if (filters.q) params.set('q', filters.q)
  if (filters.type) params.set('type', filters.type)
  if (filters.accountId) params.set('accountId', filters.accountId)
  if (filters.fromDate) params.set('fromDate', filters.fromDate)
  if (filters.toDate) params.set('toDate', filters.toDate)

  const qs = params.toString()
  const key = `tx:${qs}`
  const cached = !forceFresh ? cache.getCached<PageResponse<TransactionItem>>(key) : undefined
  if (cached) {
    pageData.value = cached
    loading.value = false
  } else {
    loading.value = true
  }
  try {
    const fresh = await auth.authedFetch<PageResponse<TransactionItem>>(
      `${config.public.apiBase}/transactions?${qs}`,
    )
    pageData.value = fresh
    cache.setCached(key, fresh)
  } finally {
    loading.value = false
  }
}

async function fetchTransferRate() {
  const src = activeAccounts.value.find(a => a.id === transferForm.sourceAccountId)
  const dst = activeAccounts.value.find(a => a.id === transferForm.destinationAccountId)
  if (!src || !dst) return
  if (src.currencyCode === dst.currencyCode) {
    transferForm.exchangeRate = '1'
    return
  }
  try {
    const res = await $fetch<{ rate: string }>(
      `${config.public.apiBase}/currencies/rates?from=${src.currencyCode}&to=${dst.currencyCode}`,
    )
    transferForm.exchangeRate = res.rate
  } catch {
    // user can enter manually
  }
}

async function submitTransaction() {
  saving.value = true
  errorMsg.value = ''
  successMsg.value = ''
  try {
    await $fetch(`${config.public.apiBase}/transactions`, {
      method: 'POST',
      headers: auth.authHeaders(),
      credentials: 'include',
      body: {
        type: mode.value,
        accountId: txForm.accountId,
        categoryId: txForm.categoryId,
        amount: Number(txForm.amount),
        transactionDate: txForm.transactionDate,
        description: txForm.description || null,
      },
    })
    txForm.amount = ''
    txForm.description = ''
    txForm.transactionDate = nowLocalDateTimeInput()
    showForm.value = false
    snackbar.success(t.value.feedback.txCreated)
    cache.invalidate(['tx:', 'dashboard:', 'accounts:', 'budgets', 'reports:'])
    await Promise.all([loadReferenceData(true), loadTransactions(0, true)])
  } catch (err: any) {
    const msg = err?.data?.detail || 'Failed to record transaction.'
    errorMsg.value = msg
    snackbar.error(msg)
  } finally {
    saving.value = false
  }
}

async function submitTransfer() {
  saving.value = true
  errorMsg.value = ''
  successMsg.value = ''
  try {
    await $fetch(`${config.public.apiBase}/transfers`, {
      method: 'POST',
      headers: auth.authHeaders(),
      credentials: 'include',
      body: {
        sourceAccountId: transferForm.sourceAccountId,
        destinationAccountId: transferForm.destinationAccountId,
        amount: Number(transferForm.amount),
        exchangeRate: transferForm.exchangeRate ? Number(transferForm.exchangeRate) : null,
        transferDate: transferForm.transferDate,
        description: transferForm.description || null,
      },
    })
    transferForm.amount = ''
    transferForm.description = ''
    transferForm.transferDate = nowLocalDateTimeInput()
    showForm.value = false
    snackbar.success(t.value.feedback.transferCreated)
    cache.invalidate(['tx:', 'dashboard:', 'accounts:', 'budgets', 'reports:'])
    await Promise.all([loadReferenceData(true), loadTransactions(0, true)])
  } catch (err: any) {
    const msg = err?.data?.detail || 'Transfer failed.'
    errorMsg.value = msg
    snackbar.error(msg)
  } finally {
    saving.value = false
  }
}

async function deleteTx(tx: TransactionItem) {
  const label = `${tx.description || tx.categoryName || tx.type} (${tx.currencySymbol}${tx.amount})`
  const ok = await confirm({
    title: t.value.feedback.confirmDeleteTxTitle,
    message: `${label} — ${t.value.feedback.confirmDeleteTxMsg}`,
    confirmLabel: t.value.feedback.deleteBtn,
    tone: 'danger',
  })
  if (!ok) return
  errorMsg.value = ''
  successMsg.value = ''
  try {
    await $fetch(`${config.public.apiBase}/transactions/${tx.id}`, {
      method: 'DELETE',
      headers: auth.authHeaders(),
      credentials: 'include',
    })
    snackbar.success(t.value.feedback.txDeleted, label)
    cache.invalidate(['tx:', 'dashboard:', 'accounts:', 'budgets', 'reports:'])
    await Promise.all([loadReferenceData(true), loadTransactions(pageData.value.page, true)])
  } catch (err: any) {
    const msg = err?.data?.detail || 'Failed to delete transaction.'
    errorMsg.value = msg
    snackbar.error(msg)
  }
}

onMounted(async () => {
  await Promise.all([loadReferenceData(), loadTransactions(0)])
})
</script>
