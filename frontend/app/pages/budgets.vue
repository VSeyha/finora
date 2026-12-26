<template>
  <div class="space-y-6">
    <div class="flex flex-wrap items-center justify-between gap-4">
      <div>
        <h1 class="text-2xl font-bold text-slate-900">{{ t.budgets.title }}</h1>
        <p class="text-sm text-slate-500">
          {{ t.budgets.subtitle }}
        </p>
      </div>
      <UButton color="primary" @click="() => { showCreate = !showCreate }">
        {{ showCreate ? t.budgets.closeForm : t.budgets.createBtn }}
      </UButton>
    </div>

    <div v-if="errorMsg" class="p-3 rounded-lg bg-rose-50 border border-rose-200 text-rose-700 text-sm">
      {{ errorMsg }}
    </div>

    <!-- Create Budget Form -->
    <div v-if="showCreate" class="bg-white border border-emerald-200 rounded-xl p-6 shadow-xs space-y-4">
      <h2 class="font-semibold text-slate-900">{{ t.budgets.newTitle }}</h2>
      <form class="space-y-4" @submit.prevent="createBudget">
        <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
          <UFormField :label="t.budgets.budgetName" required>
            <UInput v-model="form.name" placeholder="e.g. December Monthly Budget" class="w-full" required />
          </UFormField>
          <UFormField :label="t.budgets.period" required>
            <USelect v-model="form.periodType" :items="['MONTHLY', 'WEEKLY', 'YEARLY', 'CUSTOM']" class="w-full" />
          </UFormField>
          <UFormField :label="t.budgets.startDate" required>
            <UInput v-model="form.startDate" type="date" class="w-full" required />
          </UFormField>
          <UFormField :label="t.budgets.endDate" required>
            <UInput v-model="form.endDate" type="date" class="w-full" required />
          </UFormField>
          <UFormField :label="t.budgets.totalLimit" required>
            <UInput v-model="form.totalAmount" type="number" step="0.01" min="0.01" placeholder="1500.00" class="w-full" required />
          </UFormField>
        </div>

        <div class="space-y-2 border-t border-slate-100 pt-3">
          <div class="flex items-center justify-between">
            <span class="text-xs font-semibold uppercase tracking-wider text-slate-500">{{ t.budgets.optionalCats }}</span>
            <UButton size="xs" color="neutral" variant="outline" type="button" @click="addAllocationRow">{{ t.budgets.addCategory }}</UButton>
          </div>
          <div v-for="(row, idx) in form.allocations" :key="idx" class="flex flex-col sm:flex-row sm:items-center gap-2 sm:gap-3">
            <select v-model="row.categoryId" class="flex-1 h-10 sm:h-9 rounded-md border border-slate-300 bg-white px-3 text-sm" required>
              <option value="" disabled>{{ t.budgets.selectExpenseCat }}</option>
              <option v-for="c in expenseCategories" :key="c.id" :value="c.id">{{ c.name }}</option>
            </select>
            <div class="flex items-center gap-2">
              <UInput v-model="row.allocatedAmount" type="number" step="0.01" min="0.01" :placeholder="t.budgets.limitPlaceholder" class="flex-1 sm:w-36" required />
              <UButton size="xs" color="error" variant="ghost" type="button" @click="() => { form.allocations.splice(idx, 1) }">{{ t.budgets.remove }}</UButton>
            </div>
          </div>
        </div>

        <div class="flex justify-end gap-2">
          <UButton color="neutral" variant="ghost" type="button" @click="() => { showCreate = false }">{{ t.accounts.cancel }}</UButton>
          <UButton type="submit" color="primary" :loading="saving">{{ t.budgets.createBtn }}</UButton>
        </div>
      </form>
    </div>

    <!-- Budgets List -->
    <PageSkeleton v-if="loading" variant="cards" />

    <div v-else-if="budgets.length === 0" class="bg-white border border-dashed border-slate-300 rounded-xl p-10 text-center text-sm text-slate-500">
      {{ t.budgets.empty }}
    </div>

    <div v-else class="grid grid-cols-1 lg:grid-cols-2 gap-4">
      <div v-for="b in budgets" :key="b.id" class="bg-white border border-slate-200 rounded-xl p-5 shadow-xs space-y-4">
        <div class="flex items-start justify-between gap-2">
          <div>
            <div class="font-semibold text-slate-900">{{ b.name }}</div>
            <div class="text-xs text-slate-500">{{ b.periodType }} · {{ b.startDate }} {{ t.budgets.toWord }} {{ b.endDate }}</div>
          </div>
          <div class="flex items-center gap-2">
            <UBadge
              variant="subtle"
              :color="Number(b.usagePercent) >= 100 ? 'error' : Number(b.usagePercent) >= 80 ? 'warning' : 'success'"
            >
              {{ b.usagePercent }}%
            </UBadge>
            <UButton size="xs" color="neutral" variant="ghost" @click="archiveBudget(b)">{{ t.accounts.archive }}</UButton>
          </div>
        </div>

        <div class="space-y-1.5">
          <div class="flex justify-between text-sm">
            <span class="font-medium text-slate-700">{{ b.currencySymbol }}{{ b.totalSpent }} {{ t.budgets.spent }}</span>
            <span class="text-slate-500">{{ t.budgets.ofWord }} {{ b.currencySymbol }}{{ b.totalAmount }} ({{ b.currencySymbol }}{{ b.remainingAmount }} {{ t.budgets.left }})</span>
          </div>
          <div class="h-2.5 w-full rounded-full bg-slate-100 overflow-hidden">
            <div
              class="h-full rounded-full transition-all"
              :class="Number(b.usagePercent) >= 100 ? 'bg-rose-500' : Number(b.usagePercent) >= 80 ? 'bg-amber-500' : 'bg-emerald-600'"
              :style="{ width: `${Math.min(100, Number(b.usagePercent))}%` }"
            />
          </div>
        </div>

        <div v-if="b.categories.length > 0" class="space-y-2.5 pt-2 border-t border-slate-100">
          <div v-for="cat in b.categories" :key="cat.budgetCategoryId" class="space-y-1">
            <div class="flex items-center justify-between text-xs">
              <span class="flex items-center gap-1.5 font-medium text-slate-700">
                <span class="w-2 h-2 rounded-full" :style="{ backgroundColor: cat.categoryColor }" />
                {{ cat.categoryName }}
              </span>
              <span class="text-slate-600">
                {{ b.currencySymbol }}{{ cat.spentAmount }} / {{ b.currencySymbol }}{{ cat.allocatedAmount }} ({{ cat.usagePercent }}%)
              </span>
            </div>
            <div class="h-1.5 w-full rounded-full bg-slate-100 overflow-hidden">
              <div
                class="h-full rounded-full"
                :class="Number(cat.usagePercent) >= 100 ? 'bg-rose-500' : Number(cat.usagePercent) >= 80 ? 'bg-amber-500' : 'bg-emerald-500'"
                :style="{ width: `${Math.min(100, Number(cat.usagePercent))}%` }"
              />
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import type { BudgetItem, BudgetPeriodType, CategoryItem } from '~/types/finance'

definePageMeta({ middleware: 'auth' })

const auth = useAuthStore()
const config = useRuntimeConfig()
const { t } = useI18n()
const { confirm } = useConfirm()
const snackbar = useSnackbar()
const cache = useApiCache()
const now = new Date()
const firstOfMonth = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-01`
const lastOfMonth = new Date(now.getFullYear(), now.getMonth() + 1, 0).toISOString().slice(0, 10)

const budgets = ref<BudgetItem[]>([])
const expenseCategories = ref<CategoryItem[]>([])
const loading = ref(true)
const showCreate = ref(false)
const saving = ref(false)
const errorMsg = ref('')

const form = reactive({
  name: '',
  periodType: 'MONTHLY' as BudgetPeriodType,
  startDate: firstOfMonth,
  endDate: lastOfMonth,
  totalAmount: '',
  allocations: [] as Array<{ categoryId: string; allocatedAmount: string }>,
})

function addAllocationRow() {
  form.allocations.push({ categoryId: '', allocatedAmount: '' })
}

async function loadData(forceFresh = false) {
  const cachedBudgets = forceFresh !== true ? cache.getCached<BudgetItem[]>('budgets') : undefined
  const cachedCats = forceFresh !== true ? cache.getCached<CategoryItem[]>('categories:EXPENSE') : undefined
  if (cachedBudgets) {
    budgets.value = cachedBudgets
    if (cachedCats) expenseCategories.value = cachedCats
    loading.value = false
  } else {
    loading.value = true
  }
  try {
    const [bList, cats] = await Promise.all([
      auth.authedFetch<BudgetItem[]>(`${config.public.apiBase}/budgets`),
      auth.authedFetch<CategoryItem[]>(`${config.public.apiBase}/categories?type=EXPENSE`),
    ])
    budgets.value = bList
    expenseCategories.value = cats
    cache.setCached('budgets', bList)
    cache.setCached('categories:EXPENSE', cats)
  } finally {
    loading.value = false
  }
}

async function createBudget() {
  saving.value = true
  errorMsg.value = ''
  const createdName = form.name
  try {
    await $fetch(`${config.public.apiBase}/budgets`, {
      method: 'POST',
      headers: auth.authHeaders(),
      credentials: 'include',
      body: {
        name: form.name,
        periodType: form.periodType,
        startDate: form.startDate,
        endDate: form.endDate,
        totalAmount: Number(form.totalAmount),
        categoryAllocations: form.allocations
          .filter(a => a.categoryId && a.allocatedAmount)
          .map(a => ({ categoryId: a.categoryId, allocatedAmount: Number(a.allocatedAmount) })),
      },
    })
    form.name = ''
    form.totalAmount = ''
    form.allocations = []
    showCreate.value = false
    snackbar.success(t.value.feedback.budgetCreated, createdName)
    cache.invalidate(['budgets', 'dashboard:'])
    await loadData(true)
  } catch (err: any) {
    const msg = err?.data?.detail || 'Failed to create budget.'
    errorMsg.value = msg
    snackbar.error(msg)
  } finally {
    saving.value = false
  }
}

async function archiveBudget(b: BudgetItem) {
  const ok = await confirm({
    title: t.value.feedback.confirmArchiveBudgetTitle,
    message: `${b.name} — ${t.value.feedback.confirmArchiveBudgetMsg}`,
    confirmLabel: t.value.feedback.archiveBtn,
    tone: 'warning',
  })
  if (!ok) return
  errorMsg.value = ''
  try {
    await $fetch(`${config.public.apiBase}/budgets/${b.id}`, {
      method: 'DELETE',
      headers: auth.authHeaders(),
      credentials: 'include',
    })
    snackbar.success(t.value.feedback.budgetArchived, b.name)
    cache.invalidate(['budgets', 'dashboard:'])
    await loadData(true)
  } catch (err: any) {
    const msg = err?.data?.detail || 'Failed to archive budget.'
    errorMsg.value = msg
    snackbar.error(msg)
  }
}

onMounted(loadData)
</script>
