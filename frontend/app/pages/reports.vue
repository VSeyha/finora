<template>
  <div class="space-y-6">
    <div class="flex flex-wrap items-center justify-between gap-4">
      <div>
        <h1 class="text-2xl font-bold text-slate-900">{{ t.reports.title }}</h1>
        <p class="text-sm text-slate-500">
          {{ t.reports.subtitle }}
        </p>
      </div>
      <div class="flex items-center gap-2">
        <UButton color="neutral" variant="outline" size="sm" :loading="exporting" @click="downloadExport('CSV')">
          {{ t.reports.exportCsv }}
        </UButton>
        <UButton color="primary" size="sm" :loading="exporting" @click="downloadExport('PDF')">
          {{ t.reports.exportPdf }}
        </UButton>
      </div>
    </div>

    <!-- Period Controls -->
    <div class="bg-white border border-slate-200 rounded-xl p-4 grid grid-cols-1 sm:flex sm:flex-wrap sm:items-end gap-3 sm:gap-4">
      <UFormField :label="t.reports.fromDate" class="w-full sm:w-auto">
        <UInput v-model="fromDate" type="date" class="w-full" />
      </UFormField>
      <UFormField :label="t.reports.toDate" class="w-full sm:w-auto">
        <UInput v-model="toDate" type="date" class="w-full" />
      </UFormField>
      <UButton color="primary" variant="soft" class="w-full sm:w-auto justify-center" @click="loadReports">{{ t.reports.applyPeriod }}</UButton>
    </div>

    <PageSkeleton v-if="loading" variant="reports" />

    <template v-else>
    <!-- Cash Flow Summary Strip -->
    <div v-if="cashFlow" class="grid grid-cols-1 sm:grid-cols-3 gap-4">
      <div class="bg-white border border-slate-200 rounded-xl p-5 shadow-xs">
        <span class="text-xs font-semibold uppercase tracking-wider text-slate-500">{{ t.reports.totalIncome }}</span>
        <div class="text-2xl font-bold text-emerald-700 mt-1">{{ cashFlow.baseCurrencySymbol }}{{ cashFlow.totalInflow }}</div>
      </div>
      <div class="bg-white border border-slate-200 rounded-xl p-5 shadow-xs">
        <span class="text-xs font-semibold uppercase tracking-wider text-slate-500">{{ t.reports.totalExpenses }}</span>
        <div class="text-2xl font-bold text-rose-600 mt-1">{{ cashFlow.baseCurrencySymbol }}{{ cashFlow.totalOutflow }}</div>
      </div>
      <div class="bg-white border border-slate-200 rounded-xl p-5 shadow-xs">
        <span class="text-xs font-semibold uppercase tracking-wider text-slate-500">{{ t.reports.netCashFlow }}</span>
        <div class="text-2xl font-bold text-slate-900 mt-1">{{ cashFlow.baseCurrencySymbol }}{{ cashFlow.netCashFlow }}</div>
      </div>
    </div>

    <!-- Cash Flow Chart -->
    <div class="bg-white border border-slate-200 rounded-xl p-6 shadow-xs space-y-3">
      <h2 class="text-base font-semibold text-slate-900">{{ t.reports.cashFlowOverTime }}</h2>
      <FinanceChart :option="cashFlowChartOption" height="280px" />
    </div>

    <!-- Income & Expense Category Breakdowns -->
    <div class="grid grid-cols-1 lg:grid-cols-2 gap-4">
      <div class="bg-white border border-slate-200 rounded-xl p-6 shadow-xs space-y-3">
        <div class="flex items-center justify-between">
          <h2 class="text-base font-semibold text-slate-900">{{ t.reports.expensesByCat }}</h2>
          <span class="text-sm font-bold text-rose-600">{{ expenseReport?.baseCurrencySymbol }}{{ expenseReport?.totalAmount || '0.00' }}</span>
        </div>
        <div v-if="!expenseReport || expenseReport.categories.length === 0" class="text-sm text-slate-500">
          {{ t.reports.noExpensesPeriod }}
        </div>
        <div v-else class="divide-y divide-slate-100">
          <div v-for="c in expenseReport.categories" :key="c.categoryName" class="py-2.5 flex items-center justify-between text-sm">
            <span class="flex items-center gap-2 font-medium text-slate-800">
              <span class="w-2.5 h-2.5 rounded-full" :style="{ backgroundColor: c.categoryColor }" />
              {{ c.categoryName }}
              <span class="text-xs text-slate-400">({{ c.transactionCount }} {{ t.reports.txShort }})</span>
            </span>
            <span class="font-semibold text-slate-900">
              {{ expenseReport.baseCurrencySymbol }}{{ c.amount }} <span class="text-xs text-slate-500">({{ c.percentage }}%)</span>
            </span>
          </div>
        </div>
      </div>

      <div class="bg-white border border-slate-200 rounded-xl p-6 shadow-xs space-y-3">
        <div class="flex items-center justify-between">
          <h2 class="text-base font-semibold text-slate-900">{{ t.reports.incomeByCat }}</h2>
          <span class="text-sm font-bold text-emerald-700">{{ incomeReport?.baseCurrencySymbol }}{{ incomeReport?.totalAmount || '0.00' }}</span>
        </div>
        <div v-if="!incomeReport || incomeReport.categories.length === 0" class="text-sm text-slate-500">
          {{ t.reports.noIncomePeriod }}
        </div>
        <div v-else class="divide-y divide-slate-100">
          <div v-for="c in incomeReport.categories" :key="c.categoryName" class="py-2.5 flex items-center justify-between text-sm">
            <span class="flex items-center gap-2 font-medium text-slate-800">
              <span class="w-2.5 h-2.5 rounded-full" :style="{ backgroundColor: c.categoryColor }" />
              {{ c.categoryName }}
              <span class="text-xs text-slate-400">({{ c.transactionCount }} {{ t.reports.txShort }})</span>
            </span>
            <span class="font-semibold text-emerald-700">
              {{ incomeReport.baseCurrencySymbol }}{{ c.amount }} <span class="text-xs text-slate-500">({{ c.percentage }}%)</span>
            </span>
          </div>
        </div>
      </div>
    </div>
    </template>
  </div>
</template>

<script setup lang="ts">
import type { CashFlowReport, CategoryReport } from '~/types/finance'

definePageMeta({ middleware: 'auth' })

const auth = useAuthStore()
const config = useRuntimeConfig()
const { t } = useI18n()
const snackbar = useSnackbar()
const cache = useApiCache()
const now = new Date()
const sixMonthsAgo = new Date(now.getFullYear(), now.getMonth() - 5, 1).toISOString().slice(0, 10)
const today = now.toISOString().slice(0, 10)

const fromDate = ref(sixMonthsAgo)
const toDate = ref(today)
const loading = ref(true)
const exporting = ref(false)

const cashFlow = ref<CashFlowReport | null>(null)
const incomeReport = ref<CategoryReport | null>(null)
const expenseReport = ref<CategoryReport | null>(null)

const cashFlowChartOption = computed(() => {
  const pts = cashFlow.value?.periods || []
  return {
    tooltip: { trigger: 'axis' },
    legend: { top: 0, right: 0 },
    grid: { left: 48, right: 16, top: 34, bottom: 28 },
    xAxis: { type: 'category', data: pts.map(p => p.label) },
    yAxis: { type: 'value', splitLine: { lineStyle: { color: '#F1F5F9' } } },
    series: [
      { name: t.value.dashboard.income, type: 'bar', barMaxWidth: 20, itemStyle: { color: '#059669', borderRadius: [4, 4, 0, 0] }, data: pts.map(p => Number(p.income)) },
      { name: t.value.dashboard.expenses, type: 'bar', barMaxWidth: 20, itemStyle: { color: '#E11D48', borderRadius: [4, 4, 0, 0] }, data: pts.map(p => Number(p.expenses)) },
      { name: t.value.reports.netCashFlow, type: 'line', smooth: true, itemStyle: { color: '#0284C7' }, data: pts.map(p => Number(p.netCashFlow)) },
    ],
  }
})

async function loadReports() {
  const q = `fromDate=${fromDate.value}&toDate=${toDate.value}`
  const key = `reports:${q}`
  const cached = cache.getCached<{ cf: CashFlowReport; inc: CategoryReport; exp: CategoryReport }>(key)
  if (cached) {
    cashFlow.value = cached.cf
    incomeReport.value = cached.inc
    expenseReport.value = cached.exp
    loading.value = false
  } else {
    loading.value = true
  }
  try {
    const [cf, inc, exp] = await Promise.all([
      auth.authedFetch<CashFlowReport>(`${config.public.apiBase}/reports/cash-flow?${q}`),
      auth.authedFetch<CategoryReport>(`${config.public.apiBase}/reports/income?${q}`),
      auth.authedFetch<CategoryReport>(`${config.public.apiBase}/reports/expenses?${q}`),
    ])
    cashFlow.value = cf
    incomeReport.value = inc
    expenseReport.value = exp
    cache.setCached(key, { cf, inc, exp })
  } finally {
    loading.value = false
  }
}

async function downloadExport(format: 'CSV' | 'PDF') {
  exporting.value = true
  try {
    const url = `${config.public.apiBase}/reports/export?type=CASH_FLOW&format=${format}&fromDate=${fromDate.value}&toDate=${toDate.value}`
    const blob = await $fetch<Blob>(url, {
      headers: auth.authHeaders(),
      credentials: 'include',
      responseType: 'blob',
    })
    const href = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = href
    a.download = `finora-report-${fromDate.value}-to-${toDate.value}.${format.toLowerCase()}`
    a.click()
    URL.revokeObjectURL(href)
    snackbar.success(`${format} report downloaded.`)
  } catch (err: any) {
    snackbar.error(err?.data?.detail || `Failed to export ${format} report.`)
  } finally {
    exporting.value = false
  }
}

onMounted(loadReports)
</script>
