<template>
  <div class="space-y-6">
    <div class="flex flex-wrap items-center justify-between gap-4">
      <div>
        <h1 class="text-2xl font-bold text-slate-900">{{ t.savings.title }}</h1>
        <p class="text-sm text-slate-500">
          {{ t.savings.subtitle }}
        </p>
      </div>
      <UButton color="primary" @click="() => { showCreate = !showCreate }">
        {{ showCreate ? t.savings.closeForm : t.savings.newGoal }}
      </UButton>
    </div>

    <div v-if="errorMsg" class="p-3 rounded-lg bg-rose-50 border border-rose-200 text-rose-700 text-sm">
      {{ errorMsg }}
    </div>

    <!-- Create Goal Form -->
    <div v-if="showCreate" class="bg-white border border-emerald-200 rounded-xl p-6 shadow-xs space-y-4">
      <h2 class="font-semibold text-slate-900">{{ t.savings.createTitle }}</h2>
      <form class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4" @submit.prevent="createGoal">
        <UFormField :label="t.savings.goalName" required>
          <UInput v-model="goalForm.name" placeholder="e.g. Emergency Fund" class="w-full" required />
        </UFormField>
        <UFormField :label="t.savings.targetAmount" required>
          <UInput v-model="goalForm.targetAmount" type="number" step="0.01" min="0.01" placeholder="5000.00" class="w-full" required />
        </UFormField>
        <UFormField :label="t.savings.currency" required>
          <USelect v-model="goalForm.currencyCode" :items="['USD', 'KHR']" class="w-full" />
        </UFormField>
        <UFormField :label="t.savings.deadline">
          <UInput v-model="goalForm.deadline" type="date" class="w-full" />
        </UFormField>
        <div class="sm:col-span-2 lg:col-span-4 flex justify-end gap-2">
          <UButton color="neutral" variant="ghost" type="button" @click="() => { showCreate = false }">{{ t.accounts.cancel }}</UButton>
          <UButton type="submit" color="primary" :loading="saving">{{ t.savings.createBtn }}</UButton>
        </div>
      </form>
    </div>

    <!-- Goals List -->
    <PageSkeleton v-if="loading" variant="cards" />

    <div v-else-if="goals.length === 0" class="bg-white border border-dashed border-slate-300 rounded-xl p-10 text-center text-sm text-slate-500">
      {{ t.savings.empty }}
    </div>

    <div v-else class="grid grid-cols-1 lg:grid-cols-2 gap-4">
      <div v-for="g in goals" :key="g.id" class="bg-white border border-slate-200 rounded-xl p-5 shadow-xs space-y-4">
        <div class="flex items-start justify-between gap-2">
          <div>
            <div class="font-semibold text-slate-900">{{ g.name }}</div>
            <div class="text-xs text-slate-500">
              {{ g.currencyCode }} {{ g.deadline ? `· ${t.savings.targetDate} ${g.deadline}` : '' }}
            </div>
          </div>
          <UBadge :color="g.status === 'COMPLETED' ? 'success' : 'info'" variant="subtle">
            {{ g.status === 'COMPLETED' ? t.savings.completed : `${g.progressPercent}%` }}
          </UBadge>
        </div>

        <div class="space-y-1.5">
          <div class="flex justify-between text-sm">
            <span class="font-semibold text-emerald-700">{{ g.currencySymbol }}{{ g.currentAmount }} {{ t.dashboard.saved }}</span>
            <span class="text-slate-500">{{ g.currencySymbol }}{{ g.remainingAmount }} {{ t.dashboard.leftOf }} {{ g.currencySymbol }}{{ g.targetAmount }}</span>
          </div>
          <div class="h-2.5 w-full rounded-full bg-slate-100 overflow-hidden">
            <div class="h-full rounded-full bg-emerald-600 transition-all" :style="{ width: `${Number(g.progressPercent)}%` }" />
          </div>
        </div>

        <!-- Inline Add Contribution -->
        <div v-if="contributingGoalId === g.id" class="p-3.5 rounded-lg bg-slate-50 border border-slate-200 space-y-3">
          <div class="text-xs font-semibold text-slate-700">{{ t.savings.addContribTo }} {{ g.name }}</div>
          <form class="grid grid-cols-1 sm:grid-cols-3 gap-2.5" @submit.prevent="submitContribution(g.id)">
            <select v-model="contribForm.sourceAccountId" class="h-9 rounded-md border border-slate-300 bg-white px-2.5 text-xs" required>
              <option value="" disabled>{{ t.savings.fundingAccount }}</option>
              <option v-for="a in activeAccounts" :key="a.id" :value="a.id">
                {{ a.name }} ({{ a.currencySymbol }}{{ a.currentBalance }})
              </option>
            </select>
            <UInput v-model="contribForm.amount" type="number" step="0.01" min="0.01" :placeholder="t.transactions.amount" size="sm" required />
            <div class="flex gap-1.5">
              <UButton type="submit" color="primary" size="xs" :loading="saving">{{ t.savings.contribute }}</UButton>
              <UButton type="button" color="neutral" variant="ghost" size="xs" @click="() => { contributingGoalId = null }">{{ t.accounts.cancel }}</UButton>
            </div>
          </form>
        </div>

        <div v-else class="flex justify-end pt-1">
          <UButton size="xs" color="primary" variant="soft" @click="() => { contributingGoalId = g.id }">
            {{ t.savings.addContrib }}
          </UButton>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import type { AccountItem, AccountsOverview, SavingsGoalItem } from '~/types/finance'

definePageMeta({ middleware: 'auth' })

const auth = useAuthStore()
const config = useRuntimeConfig()
const { t } = useI18n()
const snackbar = useSnackbar()
const cache = useApiCache()
const today = new Date().toISOString().slice(0, 10)

const goals = ref<SavingsGoalItem[]>([])
const activeAccounts = ref<AccountItem[]>([])
const loading = ref(true)
const showCreate = ref(false)
const contributingGoalId = ref<string | null>(null)
const saving = ref(false)
const errorMsg = ref('')

const goalForm = reactive({
  name: '',
  targetAmount: '',
  currencyCode: auth.user?.baseCurrencyCode || 'USD',
  deadline: '',
})

const contribForm = reactive({
  sourceAccountId: '',
  amount: '',
})

async function loadData(forceFresh = false) {
  const cachedGoals = forceFresh !== true ? cache.getCached<SavingsGoalItem[]>('savings') : undefined
  const cachedAccts = forceFresh !== true ? cache.getCached<AccountsOverview>('accounts:false') : undefined
  if (cachedGoals) {
    goals.value = cachedGoals
    if (cachedAccts) activeAccounts.value = cachedAccts.accounts
    loading.value = false
  } else {
    loading.value = true
  }
  try {
    const [gList, acctOverview] = await Promise.all([
      auth.authedFetch<SavingsGoalItem[]>(`${config.public.apiBase}/savings-goals`),
      auth.authedFetch<AccountsOverview>(`${config.public.apiBase}/accounts`),
    ])
    goals.value = gList
    activeAccounts.value = acctOverview.accounts
    cache.setCached('savings', gList)
    cache.setCached('accounts:false', acctOverview)
  } finally {
    loading.value = false
  }
}

async function createGoal() {
  saving.value = true
  errorMsg.value = ''
  const createdName = goalForm.name
  try {
    await $fetch(`${config.public.apiBase}/savings-goals`, {
      method: 'POST',
      headers: auth.authHeaders(),
      credentials: 'include',
      body: {
        name: goalForm.name,
        targetAmount: Number(goalForm.targetAmount),
        currencyCode: goalForm.currencyCode,
        deadline: goalForm.deadline || null,
      },
    })
    goalForm.name = ''
    goalForm.targetAmount = ''
    goalForm.deadline = ''
    showCreate.value = false
    snackbar.success(t.value.feedback.goalCreated, createdName)
    cache.invalidate(['savings', 'dashboard:'])
    await loadData(true)
  } catch (err: any) {
    const msg = err?.data?.detail || 'Failed to create savings goal.'
    errorMsg.value = msg
    snackbar.error(msg)
  } finally {
    saving.value = false
  }
}

async function submitContribution(goalId: string) {
  saving.value = true
  errorMsg.value = ''
  try {
    await $fetch(`${config.public.apiBase}/savings-goals/${goalId}/contributions`, {
      method: 'POST',
      headers: auth.authHeaders(),
      credentials: 'include',
      body: {
        sourceAccountId: contribForm.sourceAccountId,
        amount: Number(contribForm.amount),
        contributionDate: today,
      },
    })
    contribForm.amount = ''
    contributingGoalId.value = null
    snackbar.success(t.value.feedback.contributionAdded)
    cache.invalidate(['savings', 'accounts:', 'dashboard:', 'tx:'])
    await loadData(true)
  } catch (err: any) {
    const msg = err?.data?.detail || 'Failed to add contribution.'
    errorMsg.value = msg
    snackbar.error(msg)
  } finally {
    saving.value = false
  }
}

onMounted(loadData)
</script>
