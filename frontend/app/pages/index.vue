<template>
  <div class="space-y-6">
    <!-- Top Header matching Figma Clean Light Fintech layout -->
    <div class="flex flex-wrap items-center justify-between gap-4">
      <div>
        <h1 class="text-2xl font-bold text-slate-900">{{ t.dashboard.title }}</h1>
        <p class="text-sm text-slate-500">
          {{ summary?.currentMonth || '' }} · {{ t.dashboard.subtitlePrefix }} {{ summary?.baseCurrencyCode || auth.user?.baseCurrencyCode || 'USD' }} {{ t.dashboard.subtitleSuffix }}
        </p>
      </div>
      <div class="flex items-center gap-2.5">
        <div class="inline-flex rounded-lg bg-slate-100 p-1 text-xs font-medium">
          <button
            type="button"
            class="px-2.5 py-1 rounded-md transition-colors"
            :class="trendMonths === 6 ? 'bg-white text-slate-900 shadow-2xs' : 'text-slate-500'"
            @click="switchRange(6)"
          >
            6M
          </button>
          <button
            type="button"
            class="px-2.5 py-1 rounded-md transition-colors"
            :class="trendMonths === 12 ? 'bg-white text-slate-900 shadow-2xs' : 'text-slate-500'"
            @click="switchRange(12)"
          >
            1Y
          </button>
        </div>
        <NuxtLink to="/reports">
          <UButton color="neutral" variant="outline" size="sm">{{ t.dashboard.reportsExport }}</UButton>
        </NuxtLink>
        <NuxtLink to="/transactions">
          <UButton color="primary" size="sm">{{ t.dashboard.newTransaction }}</UButton>
        </NuxtLink>
      </div>
    </div>

    <PageSkeleton v-if="loading" variant="dashboard" />

    <template v-else>
    <!-- Row 1: KPI Summary Strip (2x2 on mobile, 4-col on desktop) -->
    <div class="grid grid-cols-2 lg:grid-cols-4 gap-3 sm:gap-4">
      <div class="bg-white border border-slate-200 rounded-xl p-3.5 sm:p-5 shadow-xs space-y-1.5 sm:space-y-2 min-w-0">
        <div class="flex items-center justify-between gap-1">
          <span class="text-xs sm:text-sm font-medium text-slate-600 truncate">{{ t.dashboard.netWorth }}</span>
          <span class="text-[10px] sm:text-xs font-semibold px-1.5 sm:px-2 py-0.5 rounded-full bg-emerald-50 text-emerald-700 shrink-0">{{ t.dashboard.live }}</span>
        </div>
        <div class="text-lg sm:text-2xl font-bold text-slate-900 truncate">
          {{ sym }}{{ summary?.netWorth || '0.00' }}
        </div>
        <p class="text-[11px] sm:text-xs text-slate-500 truncate">
          {{ t.dashboard.assets }} {{ sym }}{{ summary?.totalAssets || '0.00' }} · {{ t.dashboard.debt }} -{{ sym }}{{ summary?.totalLiabilities || '0.00' }}
        </p>
      </div>

      <div class="bg-white border border-slate-200 rounded-xl p-3.5 sm:p-5 shadow-xs space-y-1.5 sm:space-y-2 min-w-0">
        <div class="flex items-center justify-between gap-1">
          <span class="text-xs sm:text-sm font-medium text-slate-600 truncate">{{ t.dashboard.income }}</span>
          <span class="text-[10px] sm:text-xs font-semibold px-1.5 sm:px-2 py-0.5 rounded-full bg-emerald-50 text-emerald-700 shrink-0">
            {{ Number(summary?.incomeChangePercent || 0) >= 0 ? '+' : '' }}{{ summary?.incomeChangePercent || '0.0' }}%
          </span>
        </div>
        <div class="text-lg sm:text-2xl font-bold text-slate-900 truncate">{{ sym }}{{ summary?.monthlyIncome || '0.00' }}</div>
        <p class="text-[11px] sm:text-xs text-slate-500 truncate">{{ t.dashboard.vsPrevMonth }}</p>
      </div>

      <div class="bg-white border border-slate-200 rounded-xl p-3.5 sm:p-5 shadow-xs space-y-1.5 sm:space-y-2 min-w-0">
        <div class="flex items-center justify-between gap-1">
          <span class="text-xs sm:text-sm font-medium text-slate-600 truncate">{{ t.dashboard.expenses }}</span>
          <span class="text-[10px] sm:text-xs font-semibold px-1.5 sm:px-2 py-0.5 rounded-full bg-rose-50 text-rose-700 shrink-0">
            {{ Number(summary?.expenseChangePercent || 0) >= 0 ? '+' : '' }}{{ summary?.expenseChangePercent || '0.0' }}%
          </span>
        </div>
        <div class="text-lg sm:text-2xl font-bold text-slate-900 truncate">{{ sym }}{{ summary?.monthlyExpenses || '0.00' }}</div>
        <p class="text-[11px] sm:text-xs text-slate-500 truncate">{{ summary?.expenseBreakdown.length || 0 }} {{ t.dashboard.activeCategories }}</p>
      </div>

      <div class="bg-white border border-slate-200 rounded-xl p-3.5 sm:p-5 shadow-xs space-y-1.5 sm:space-y-2 min-w-0">
        <div class="flex items-center justify-between gap-1">
          <span class="text-xs sm:text-sm font-medium text-slate-600 truncate">{{ t.dashboard.cashFlow }}</span>
          <span class="text-[10px] sm:text-xs font-semibold px-1.5 sm:px-2 py-0.5 rounded-full bg-emerald-50 text-emerald-700 shrink-0">
            {{ summary?.savingsRatePercent || '0.0' }}%
          </span>
        </div>
        <div class="text-lg sm:text-2xl font-bold truncate" :class="Number(summary?.monthlyNetCashFlow || 0) >= 0 ? 'text-emerald-700' : 'text-rose-600'">
          {{ Number(summary?.monthlyNetCashFlow || 0) >= 0 ? '+' : '' }}{{ sym }}{{ summary?.monthlyNetCashFlow || '0.00' }}
        </div>
        <p class="text-[11px] sm:text-xs text-slate-500 truncate">{{ t.dashboard.transfersExcluded }}</p>
      </div>
    </div>

    <!-- Row 2: Analytics Charts -->
    <div class="grid grid-cols-1 lg:grid-cols-12 gap-4">
      <div class="lg:col-span-8 bg-white border border-slate-200 rounded-xl p-5 shadow-xs space-y-3">
        <div class="flex items-center justify-between">
          <div>
            <h2 class="text-base font-semibold text-slate-900">{{ t.dashboard.incomeVsExpenses }}</h2>
            <p class="text-xs text-slate-500">{{ trendMonths }}M · {{ t.dashboard.cashFlowPerf }} ({{ summary?.baseCurrencyCode || 'USD' }})</p>
          </div>
        </div>
        <FinanceChart :option="barChartOption" height="250px" />
      </div>

      <div class="lg:col-span-4 bg-white border border-slate-200 rounded-xl p-5 shadow-xs space-y-3">
        <div class="flex items-center justify-between">
          <h2 class="text-base font-semibold text-slate-900">{{ t.dashboard.expensesByCategory }}</h2>
          <span class="text-xs text-slate-500">{{ summary?.currentMonth }}</span>
        </div>
        <div v-if="!summary || summary.expenseBreakdown.length === 0" class="h-[250px] flex items-center justify-center text-sm text-slate-400">
          {{ t.dashboard.noExpensesMonth }}
        </div>
        <FinanceChart v-else :option="donutChartOption" height="250px" />
      </div>
    </div>

    <!-- Row 3: Active Budgets & Savings Goals -->
    <div class="grid grid-cols-1 lg:grid-cols-2 gap-4">
      <div class="bg-white border border-slate-200 rounded-xl p-6 shadow-xs space-y-3">
        <div class="flex items-center justify-between">
          <h2 class="text-base font-semibold text-slate-900">{{ t.dashboard.activeBudgets }}</h2>
          <NuxtLink to="/budgets" class="text-sm font-medium text-emerald-700 hover:underline">{{ t.dashboard.manageBudgets }}</NuxtLink>
        </div>
        <div v-if="!summary || summary.activeBudgets.length === 0" class="text-sm text-slate-500">
          {{ t.dashboard.noBudgets }} <NuxtLink to="/budgets" class="text-emerald-700 font-semibold hover:underline">{{ t.dashboard.createBudget }}</NuxtLink>.
        </div>
        <div v-else class="space-y-3">
          <div v-for="b in summary.activeBudgets.slice(0, 4)" :key="b.id" class="space-y-1">
            <div class="flex justify-between text-xs">
              <span class="font-semibold text-slate-800">{{ b.name }}</span>
              <span class="text-slate-600">{{ b.currencySymbol }}{{ b.totalSpent }} / {{ b.currencySymbol }}{{ b.totalAmount }} ({{ b.usagePercent }}%)</span>
            </div>
            <div class="h-2 w-full rounded-full bg-slate-100 overflow-hidden">
              <div
                class="h-full rounded-full"
                :class="Number(b.usagePercent) >= 100 ? 'bg-rose-500' : Number(b.usagePercent) >= 80 ? 'bg-amber-500' : 'bg-emerald-600'"
                :style="{ width: `${Math.min(100, Number(b.usagePercent))}%` }"
              />
            </div>
          </div>
        </div>
      </div>

      <div class="bg-white border border-slate-200 rounded-xl p-6 shadow-xs space-y-3">
        <div class="flex items-center justify-between">
          <h2 class="text-base font-semibold text-slate-900">{{ t.dashboard.activeSavings }}</h2>
          <NuxtLink to="/savings" class="text-sm font-medium text-emerald-700 hover:underline">{{ t.dashboard.addContribution }}</NuxtLink>
        </div>
        <div v-if="!summary || summary.activeSavingsGoals.length === 0" class="text-sm text-slate-500">
          {{ t.dashboard.noGoals }} <NuxtLink to="/savings" class="text-emerald-700 font-semibold hover:underline">{{ t.dashboard.createGoal }}</NuxtLink>.
        </div>
        <div v-else class="space-y-3">
          <div v-for="g in summary.activeSavingsGoals.slice(0, 3)" :key="g.id" class="space-y-1 p-3 rounded-lg bg-slate-50 border border-slate-100">
            <div class="flex justify-between text-xs">
              <span class="font-semibold text-slate-800">{{ g.name }}</span>
              <span class="text-emerald-700 font-semibold">{{ g.progressPercent }}%</span>
            </div>
            <div class="h-1.5 w-full rounded-full bg-slate-200 overflow-hidden">
              <div class="h-full rounded-full bg-emerald-600" :style="{ width: `${Number(g.progressPercent)}%` }" />
            </div>
            <div class="flex justify-between text-[11px] text-slate-500">
              <span>{{ g.currencySymbol }}{{ g.currentAmount }} {{ t.dashboard.saved }}</span>
              <span>{{ g.currencySymbol }}{{ g.remainingAmount }} {{ t.dashboard.leftOf }} {{ g.currencySymbol }}{{ g.targetAmount }}</span>
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- Row 4: Recent Transactions -->
    <div class="bg-white border border-slate-200 rounded-xl p-6 shadow-xs space-y-3">
      <div class="flex items-center justify-between">
        <div>
          <h2 class="text-base font-semibold text-slate-900">{{ t.dashboard.recentTransactions }}</h2>
          <p class="text-xs text-slate-500">{{ t.dashboard.recentSub }}</p>
        </div>
        <NuxtLink to="/transactions" class="text-sm font-medium text-emerald-700 hover:underline">{{ t.dashboard.viewAllTransactions }}</NuxtLink>
      </div>
      <div v-if="!summary || summary.recentTransactions.length === 0" class="text-sm text-slate-500 py-4">
        {{ t.dashboard.noTransactions }} <NuxtLink to="/transactions" class="text-emerald-700 font-semibold hover:underline">{{ t.dashboard.recordFirstTx }}</NuxtLink>.
      </div>
      <div v-else class="divide-y divide-slate-100">
        <div v-for="tx in summary.recentTransactions" :key="tx.id" class="py-2.5 flex items-center justify-between gap-3 text-sm">
          <div class="min-w-0">
            <div class="font-medium text-slate-900 truncate">{{ tx.description || tx.categoryName || tx.type }}</div>
            <div class="text-xs text-slate-500">{{ formatTransactionDateTime(tx.transactionDate, locale) }} · {{ tx.categoryName || t.transactions.transfer }} · {{ tx.accountName }}</div>
          </div>
          <div class="font-semibold whitespace-nowrap"
               :class="tx.type === 'INCOME' || tx.type === 'TRANSFER_IN' ? 'text-emerald-700' : 'text-slate-900'">
            {{ tx.type === 'INCOME' || tx.type === 'TRANSFER_IN' ? '+' : '-' }}{{ tx.currencySymbol }}{{ tx.amount }}
          </div>
        </div>
      </div>
    </div>
    </template>
  </div>
</template>

<script setup lang="ts">
import type { DashboardSummary } from '~/types/finance'

definePageMeta({ middleware: 'auth' })

const auth = useAuthStore()
const config = useRuntimeConfig()
const { t, locale } = useI18n()
const cache = useApiCache()
const trendMonths = ref(6)
const summary = ref<DashboardSummary | null>(null)
const loading = ref(true)
const sym = computed(() => summary.value?.baseCurrencySymbol || '$')

const barChartOption = computed(() => {
  const pts = summary.value?.trend || []
  return {
    tooltip: { trigger: 'axis' },
    legend: { top: 0, right: 0, textStyle: { color: '#475569', fontSize: 12 } },
    grid: { left: 48, right: 16, top: 34, bottom: 28 },
    xAxis: {
      type: 'category',
      data: pts.map(p => p.label),
      axisLine: { lineStyle: { color: '#E2E8F0' } },
      axisLabel: { color: '#64748B', fontSize: 11 },
    },
    yAxis: {
      type: 'value',
      splitLine: { lineStyle: { color: '#F1F5F9' } },
      axisLabel: { color: '#64748B', fontSize: 11 },
    },
    series: [
      {
        name: t.value.dashboard.income,
        type: 'bar',
        barMaxWidth: 22,
        itemStyle: { color: '#059669', borderRadius: [5, 5, 0, 0] },
        data: pts.map(p => Number(p.income)),
      },
      {
        name: t.value.dashboard.expenses,
        type: 'bar',
        barMaxWidth: 22,
        itemStyle: { color: '#E11D48', borderRadius: [5, 5, 0, 0] },
        data: pts.map(p => Number(p.expenses)),
      },
    ],
  }
})

const donutChartOption = computed(() => {
  const items = summary.value?.expenseBreakdown || []
  return {
    tooltip: { trigger: 'item', formatter: '{b}: {c} ({d}%)' },
    legend: { bottom: 0, textStyle: { color: '#475569', fontSize: 11 } },
    series: [
      {
        type: 'pie',
        radius: ['52%', '76%'],
        center: ['50%', '42%'],
        itemStyle: { borderRadius: 4, borderColor: '#fff', borderWidth: 2 },
        label: { show: false },
        data: items.map(i => ({
          name: i.categoryName,
          value: Number(i.amount),
          itemStyle: { color: i.categoryColor || '#059669' },
        })),
      },
    ],
  }
})

async function loadSummary() {
  const key = `dashboard:${trendMonths.value}`
  const cached = cache.getCached<DashboardSummary>(key)
  if (cached) {
    summary.value = cached
    loading.value = false
  } else {
    loading.value = true
  }
  try {
    const fresh = await auth.authedFetch<DashboardSummary>(
      `${config.public.apiBase}/dashboard/summary?months=${trendMonths.value}`,
    )
    summary.value = fresh
    cache.setCached(key, fresh)
  } catch {
    // handled by middleware
  } finally {
    loading.value = false
  }
}

async function switchRange(months: number) {
  trendMonths.value = months
  await loadSummary()
}

onMounted(loadSummary)
</script>
