<template>
  <div class="space-y-6">
    <div class="flex flex-wrap items-center justify-between gap-4">
      <div>
        <h1 class="text-2xl font-bold text-slate-900">{{ t.recurring.title }}</h1>
        <p class="text-sm text-slate-500">
          {{ t.recurring.subtitle }}
        </p>
      </div>
      <UButton color="primary" @click="() => { showCreate = !showCreate }">
        {{ showCreate ? t.recurring.closeForm : t.recurring.newRule }}
      </UButton>
    </div>

    <div v-if="errorMsg" class="p-3 rounded-lg bg-rose-50 border border-rose-200 text-rose-700 text-sm">
      {{ errorMsg }}
    </div>
    <div v-if="successMsg" class="p-3 rounded-lg bg-emerald-50 border border-emerald-200 text-emerald-800 text-sm">
      {{ successMsg }}
    </div>

    <!-- Create Recurring Rule Form -->
    <div v-if="showCreate" class="bg-white border border-emerald-200 rounded-xl p-6 shadow-xs space-y-4">
      <h2 class="font-semibold text-slate-900">{{ t.recurring.createTitle }}</h2>
      <form class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4" @submit.prevent="createRule">
        <UFormField :label="t.transactions.type" required>
          <USelect v-model="form.type" :items="['EXPENSE', 'INCOME', 'TRANSFER']" class="w-full" />
        </UFormField>

        <UFormField :label="t.recurring.frequency" required>
          <USelect v-model="form.frequency" :items="['MONTHLY', 'WEEKLY', 'DAILY', 'YEARLY']" class="w-full" />
        </UFormField>

        <UFormField :label="t.transactions.amount" required>
          <UInput v-model="form.amount" type="number" step="0.01" min="0.01" placeholder="500.00" class="w-full" required />
        </UFormField>

        <UFormField :label="form.type === 'TRANSFER' ? t.transactions.sourceAccount : t.transactions.account" required>
          <select v-model="form.accountId" class="w-full h-9 rounded-md border border-slate-300 bg-white px-3 text-sm" required>
            <option value="" disabled>{{ t.transactions.selectAccount }}</option>
            <option v-for="a in activeAccounts" :key="a.id" :value="a.id">{{ a.name }} ({{ a.currencyCode }})</option>
          </select>
        </UFormField>

        <UFormField v-if="form.type === 'TRANSFER'" :label="t.transactions.destAccount" required>
          <select v-model="form.destinationAccountId" class="w-full h-9 rounded-md border border-slate-300 bg-white px-3 text-sm" required>
            <option value="" disabled>{{ t.transactions.selectDestination }}</option>
            <option v-for="a in activeAccounts" :key="a.id" :value="a.id">{{ a.name }} ({{ a.currencyCode }})</option>
          </select>
        </UFormField>

        <UFormField v-else :label="t.transactions.category" required>
          <select v-model="form.categoryId" class="w-full h-9 rounded-md border border-slate-300 bg-white px-3 text-sm" required>
            <option value="" disabled>{{ t.transactions.selectCategory }}</option>
            <option v-for="c in matchingCategories" :key="c.id" :value="c.id">{{ c.name }}</option>
          </select>
        </UFormField>

        <UFormField :label="t.transactions.description">
          <UInput v-model="form.description" :placeholder="t.recurring.descPlaceholder" class="w-full" />
        </UFormField>

        <UFormField :label="t.budgets.startDate" required>
          <UInput v-model="form.startDate" type="date" class="w-full" required />
        </UFormField>

        <UFormField :label="t.recurring.endDateOptional">
          <UInput v-model="form.endDate" type="date" class="w-full" />
        </UFormField>

        <UFormField :label="t.recurring.reminderDays">
          <UInput v-model="form.reminderDaysBefore" type="number" min="0" max="30" class="w-full" />
        </UFormField>

        <div class="sm:col-span-2 lg:col-span-3 flex justify-end gap-2">
          <UButton color="neutral" variant="ghost" type="button" @click="() => { showCreate = false }">{{ t.accounts.cancel }}</UButton>
          <UButton type="submit" color="primary" :loading="saving">{{ t.recurring.createBtn }}</UButton>
        </div>
      </form>
    </div>

    <!-- Rules List -->
    <PageSkeleton v-if="loading" variant="list" />

    <div v-else-if="rules.length === 0" class="bg-white border border-dashed border-slate-300 rounded-xl p-10 text-center text-sm text-slate-500">
      {{ t.recurring.empty }}
    </div>

    <div v-else class="space-y-4">
      <div v-for="r in rules" :key="r.id" class="bg-white border border-slate-200 rounded-xl p-5 shadow-xs space-y-3">
        <div class="flex flex-wrap items-start justify-between gap-3">
          <div>
            <div class="flex items-center gap-2">
              <span class="font-semibold text-slate-900">{{ r.description || r.categoryName || r.type }}</span>
              <UBadge size="xs" variant="subtle" :color="r.status === 'ACTIVE' ? 'success' : r.status === 'PAUSED' ? 'warning' : 'neutral'">
                {{ r.status }}
              </UBadge>
              <UBadge size="xs" variant="subtle" color="neutral">{{ r.frequency }}</UBadge>
            </div>
            <div class="text-xs text-slate-500 mt-1">
              {{ r.accountName }}
              <span v-if="r.destinationAccountName">→ {{ r.destinationAccountName }}</span>
              <span v-else-if="r.categoryName">· {{ r.categoryName }}</span>
              · {{ t.recurring.nextRun }}: <strong class="text-slate-700">{{ r.nextExecutionDate }}</strong>
              <span v-if="r.anchorDay && r.frequency === 'MONTHLY'">({{ t.recurring.anchorDay }} {{ r.anchorDay }})</span>
            </div>
          </div>

          <div class="flex flex-wrap items-center gap-2">
            <span class="text-base sm:text-lg font-bold mr-1" :class="r.type === 'INCOME' ? 'text-emerald-700' : 'text-slate-900'">
              {{ r.type === 'INCOME' ? '+' : r.type === 'EXPENSE' ? '-' : '⇄ ' }}{{ r.currencySymbol }}{{ r.amount }}
            </span>
            <UButton v-if="r.status === 'ACTIVE'" size="xs" color="primary" variant="soft" @click="runNow(r.id)">
              {{ t.recurring.runNow }}
            </UButton>
            <UButton v-if="r.status === 'ACTIVE'" size="xs" color="neutral" variant="outline" @click="pauseRule(r)">
              {{ t.recurring.pause }}
            </UButton>
            <UButton v-if="r.status === 'PAUSED'" size="xs" color="primary" variant="outline" @click="resumeRule(r.id)">
              {{ t.recurring.resume }}
            </UButton>
            <UButton size="xs" color="neutral" variant="ghost" @click="toggleHistory(r.id)">
              {{ expandedRuleId === r.id ? t.recurring.hideHistory : t.recurring.history }}
            </UButton>
          </div>
        </div>

        <!-- Execution History -->
        <div v-if="expandedRuleId === r.id" class="border-t border-slate-100 pt-3">
          <div v-if="executions.length === 0" class="text-xs text-slate-500">{{ t.recurring.noExecutions }}</div>
          <div v-else class="space-y-2">
            <div
              v-for="ex in executions"
              :key="ex.id"
              class="flex flex-col sm:flex-row sm:items-center justify-between gap-2 text-xs p-2.5 rounded-lg bg-slate-50 border border-slate-100"
            >
              <div class="flex flex-wrap items-center gap-2">
                <UBadge size="xs" :color="ex.status === 'SUCCESS' ? 'success' : 'error'" variant="subtle">
                  {{ ex.status }}
                </UBadge>
                <span class="font-medium text-slate-800">{{ t.recurring.scheduled }}: {{ ex.scheduledDate }}</span>
                <span v-if="ex.retryCount > 0" class="text-slate-500">({{ t.recurring.retries }}: {{ ex.retryCount }})</span>
                <span v-if="ex.errorMessage" class="text-rose-600">· {{ ex.errorMessage }}</span>
              </div>
              <UButton v-if="ex.status === 'FAILED'" size="xs" color="warning" variant="soft" @click="retryExecution(r.id, ex.id)">
                {{ t.recurring.retry }}
              </UButton>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import type {
  AccountItem,
  AccountsOverview,
  CategoryItem,
  RecurringExecutionItem,
  RecurringFrequency,
  RecurringRuleItem,
  RecurringRuleType,
} from '~/types/finance'

definePageMeta({ middleware: 'auth' })

const auth = useAuthStore()
const config = useRuntimeConfig()
const { t } = useI18n()
const { confirm } = useConfirm()
const snackbar = useSnackbar()
const today = new Date().toISOString().slice(0, 10)

const rules = ref<RecurringRuleItem[]>([])
const activeAccounts = ref<AccountItem[]>([])
const categories = ref<CategoryItem[]>([])
const expandedRuleId = ref<string | null>(null)
const executions = ref<RecurringExecutionItem[]>([])

const showCreate = ref(false)
const loading = ref(true)
const saving = ref(false)
const errorMsg = ref('')
const successMsg = ref('')

const form = reactive({
  type: 'EXPENSE' as RecurringRuleType,
  frequency: 'MONTHLY' as RecurringFrequency,
  accountId: '',
  destinationAccountId: '',
  categoryId: '',
  amount: '',
  description: '',
  startDate: today,
  endDate: '',
  reminderDaysBefore: '1',
})

const matchingCategories = computed(() =>
  categories.value.filter(c => c.type === (form.type === 'INCOME' ? 'INCOME' : 'EXPENSE')),
)

watch(() => form.type, () => {
  form.categoryId = ''
})

async function loadAll() {
  loading.value = true
  try {
    const [ruleList, acctOverview, catList] = await Promise.all([
      $fetch<RecurringRuleItem[]>(`${config.public.apiBase}/recurring-rules`, { headers: auth.authHeaders(), credentials: 'include' }),
      $fetch<AccountsOverview>(`${config.public.apiBase}/accounts`, { headers: auth.authHeaders(), credentials: 'include' }),
      $fetch<CategoryItem[]>(`${config.public.apiBase}/categories`, { headers: auth.authHeaders(), credentials: 'include' }),
    ])
    rules.value = ruleList
    activeAccounts.value = acctOverview.accounts
    categories.value = catList
  } finally {
    loading.value = false
  }
}

async function createRule() {
  saving.value = true
  errorMsg.value = ''
  successMsg.value = ''
  try {
    await $fetch(`${config.public.apiBase}/recurring-rules`, {
      method: 'POST',
      headers: auth.authHeaders(),
      credentials: 'include',
      body: {
        type: form.type,
        frequency: form.frequency,
        accountId: form.accountId,
        destinationAccountId: form.type === 'TRANSFER' ? form.destinationAccountId : null,
        categoryId: form.type === 'TRANSFER' ? null : form.categoryId,
        amount: Number(form.amount),
        description: form.description || null,
        startDate: form.startDate,
        endDate: form.endDate || null,
        reminderDaysBefore: Number(form.reminderDaysBefore || 0),
      },
    })
    form.amount = ''
    form.description = ''
    showCreate.value = false
    snackbar.success(t.value.feedback.ruleCreated)
    await loadAll()
  } catch (err: any) {
    const msg = err?.data?.detail || 'Failed to create recurring rule.'
    errorMsg.value = msg
    snackbar.error(msg)
  } finally {
    saving.value = false
  }
}

async function pauseRule(rule: RecurringRuleItem) {
  const label = rule.description || rule.categoryName || rule.type
  const ok = await confirm({
    title: t.value.feedback.confirmPauseRuleTitle,
    message: `${label} — ${t.value.feedback.confirmPauseRuleMsg}`,
    confirmLabel: t.value.feedback.pauseBtn,
    tone: 'warning',
  })
  if (!ok) return
  try {
    await $fetch(`${config.public.apiBase}/recurring-rules/${rule.id}/pause`, {
      method: 'POST', headers: auth.authHeaders(), credentials: 'include',
    })
    snackbar.success(t.value.feedback.rulePaused, label)
    await loadAll()
  } catch (err: any) {
    snackbar.error(err?.data?.detail || 'Failed to pause rule.')
  }
}

async function resumeRule(id: string) {
  try {
    await $fetch(`${config.public.apiBase}/recurring-rules/${id}/resume`, {
      method: 'POST', headers: auth.authHeaders(), credentials: 'include',
    })
    snackbar.success(t.value.feedback.ruleResumed)
    await loadAll()
  } catch (err: any) {
    snackbar.error(err?.data?.detail || 'Failed to resume rule.')
  }
}

async function toggleHistory(ruleId: string) {
  if (expandedRuleId.value === ruleId) {
    expandedRuleId.value = null
    return
  }
  expandedRuleId.value = ruleId
  executions.value = await $fetch<RecurringExecutionItem[]>(
    `${config.public.apiBase}/recurring-rules/${ruleId}/executions`,
    { headers: auth.authHeaders(), credentials: 'include' },
  )
}

async function runNow(ruleId: string) {
  errorMsg.value = ''
  successMsg.value = ''
  try {
    const res = await $fetch<RecurringExecutionItem>(
      `${config.public.apiBase}/recurring-rules/${ruleId}/run-now`,
      { method: 'POST', headers: auth.authHeaders(), credentials: 'include' },
    )
    if (res.status === 'SUCCESS') {
      snackbar.success(t.value.feedback.ruleExecuted, res.scheduledDate)
    } else {
      snackbar.error(res.errorMessage || 'Execution failed.')
    }
    await loadAll()
    expandedRuleId.value = null
    await toggleHistory(ruleId)
  } catch (err: any) {
    const msg = err?.data?.detail || 'Failed to execute rule.'
    errorMsg.value = msg
    snackbar.error(msg)
  }
}

async function retryExecution(ruleId: string, executionId: string) {
  try {
    const res = await $fetch<RecurringExecutionItem>(
      `${config.public.apiBase}/recurring-rules/${ruleId}/executions/${executionId}/retry`,
      { method: 'POST', headers: auth.authHeaders(), credentials: 'include' },
    )
    if (res.status === 'SUCCESS') {
      snackbar.success(t.value.feedback.ruleRetried)
    } else {
      snackbar.error(res.errorMessage || 'Retry failed.')
    }
    expandedRuleId.value = null
    await toggleHistory(ruleId)
  } catch (err: any) {
    snackbar.error(err?.data?.detail || 'Retry failed.')
  }
}

onMounted(loadAll)
</script>
