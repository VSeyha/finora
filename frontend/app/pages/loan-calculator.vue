<template>
  <div class="space-y-6">
    <!-- Header -->
    <div class="flex flex-wrap items-center justify-between gap-3">
      <div>
        <h1 class="text-2xl font-bold text-slate-900">{{ t.loan.title }}</h1>
        <p class="text-sm text-slate-500">
          {{ t.loan.subtitle }}
        </p>
      </div>
      <div class="flex items-center gap-2">
        <UButton color="neutral" variant="outline" size="sm" @click="exportScheduleCsv">
          {{ t.loan.exportCsv }}
        </UButton>
        <NuxtLink v-if="auth.isAuthenticated" to="/recurring">
          <UButton color="primary" size="sm">{{ t.loan.schedulePayment }}</UButton>
        </NuxtLink>
      </div>
    </div>

    <!-- Highlight Monthly Payment Banner (Mobile & Desktop Hero) -->
    <div class="bg-emerald-600 text-white rounded-2xl p-5 sm:p-6 shadow-sm flex flex-col sm:flex-row sm:items-center justify-between gap-4">
      <div class="space-y-1">
        <div class="text-xs font-semibold uppercase tracking-wider text-emerald-100">
          {{ t.loan.estMonthly }}
        </div>
        <div class="text-3xl sm:text-4xl font-bold tracking-tight">
          {{ fmt(result.monthlyPayment) }}
          <span class="text-sm font-medium text-emerald-100">{{ t.loan.perMonth }}</span>
        </div>
        <div class="text-xs text-emerald-100">
          {{ interestMethod === 'REDUCING_BALANCE' ? t.loan.reducingBalance : t.loan.flatRate }}
          · {{ result.actualMonths }} {{ t.loan.monthlyPayments }}
          <span v-if="result.monthsSaved > 0"> ({{ result.monthsSaved }} {{ t.loan.moSaved }})</span>
        </div>
      </div>

      <div class="grid grid-cols-2 gap-3 sm:gap-5 border-t sm:border-t-0 sm:border-l border-emerald-500/60 pt-3 sm:pt-0 sm:pl-6">
        <div>
          <div class="text-[11px] text-emerald-100">{{ t.loan.downPayment }} ({{ result.downPaymentPercent }}%)</div>
          <div class="text-base sm:text-lg font-bold">{{ fmt(result.downPayment) }}</div>
        </div>
        <div>
          <div class="text-[11px] text-emerald-100">{{ t.loan.loanAmount }}</div>
          <div class="text-base sm:text-lg font-bold">{{ fmt(result.loanPrincipal) }}</div>
        </div>
      </div>
    </div>

    <!-- Main Calculator Grid -->
    <div class="grid grid-cols-1 lg:grid-cols-12 gap-5">
      <!-- Calculator Controls -->
      <div class="lg:col-span-5 bg-white border border-slate-200 rounded-xl p-5 shadow-xs space-y-4">
        <div class="flex items-center justify-between">
          <h2 class="text-base font-semibold text-slate-900">{{ t.loan.parameters }}</h2>
          <select
            v-model="currencyCode"
            class="h-8 rounded-md border border-slate-300 bg-white px-2 text-xs font-semibold text-slate-700"
          >
            <option v-for="c in currencies" :key="c.code" :value="c.code">
              {{ c.code }} ({{ c.symbol }})
            </option>
          </select>
        </div>

        <UFormField :label="t.loan.totalPrice">
          <UInput v-model.number="assetPrice" type="number" min="0" step="100" class="w-full" />
        </UFormField>

        <div class="space-y-2">
          <div class="flex items-center justify-between">
            <label class="text-xs font-medium text-slate-700">{{ t.loan.downPayment }}</label>
            <div class="inline-flex rounded-md bg-slate-100 p-0.5 text-[11px] font-semibold">
              <button
                type="button"
                class="px-2 py-0.5 rounded"
                :class="downPaymentMode === 'AMOUNT' ? 'bg-white text-slate-900 shadow-2xs' : 'text-slate-500'"
                @click="downPaymentMode = 'AMOUNT'"
              >
                {{ curr.symbol }}
              </button>
              <button
                type="button"
                class="px-2 py-0.5 rounded"
                :class="downPaymentMode === 'PERCENT' ? 'bg-white text-slate-900 shadow-2xs' : 'text-slate-500'"
                @click="downPaymentMode = 'PERCENT'"
              >
                %
              </button>
            </div>
          </div>

          <UInput
            v-if="downPaymentMode === 'AMOUNT'"
            v-model.number="downPaymentAmount"
            type="number"
            min="0"
            :max="assetPrice"
            step="100"
            class="w-full"
          />
          <UInput
            v-else
            v-model.number="downPaymentPercentInput"
            type="number"
            min="0"
            max="100"
            step="1"
            class="w-full"
          />

          <div class="flex flex-wrap gap-1.5">
            <button
              v-for="pct in [0, 10, 20, 30]"
              :key="pct"
              type="button"
              class="px-2.5 py-1 rounded-full text-[11px] font-medium border transition-colors"
              :class="Math.round(result.downPaymentPercent) === pct
                ? 'bg-emerald-50 border-emerald-300 text-emerald-700'
                : 'bg-white border-slate-200 text-slate-600 hover:bg-slate-50'"
              @click="setDownPaymentPct(pct)"
            >
              {{ pct }}%
            </button>
          </div>
        </div>

        <!-- Annual Interest Rate -->
        <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <UFormField :label="t.loan.apr">
            <UInput v-model.number="annualInterestRate" type="number" min="0" max="100" step="0.1" class="w-full" />
          </UFormField>

          <UFormField :label="t.loan.interestMethod">
            <select
              v-model="interestMethod"
              class="w-full h-9 rounded-md border border-slate-300 bg-white px-2.5 text-sm text-slate-800"
            >
              <option value="REDUCING_BALANCE">{{ t.loan.reducingBalance }}</option>
              <option value="FLAT_RATE">{{ t.loan.flatRate }}</option>
            </select>
          </UFormField>
        </div>

        <!-- Loan Term (Years / Months) -->
        <div class="space-y-2">
          <div class="flex items-center justify-between">
            <label class="text-xs font-medium text-slate-700">{{ t.loan.loanTerm }}</label>
            <div class="inline-flex rounded-md bg-slate-100 p-0.5 text-[11px] font-semibold">
              <button
                type="button"
                class="px-2 py-0.5 rounded"
                :class="termUnit === 'YEARS' ? 'bg-white text-slate-900 shadow-2xs' : 'text-slate-500'"
                @click="switchTermUnit('YEARS')"
              >
                {{ t.loan.years }}
              </button>
              <button
                type="button"
                class="px-2 py-0.5 rounded"
                :class="termUnit === 'MONTHS' ? 'bg-white text-slate-900 shadow-2xs' : 'text-slate-500'"
                @click="switchTermUnit('MONTHS')"
              >
                {{ t.loan.months }}
              </button>
            </div>
          </div>

          <UInput v-model.number="termValue" type="number" min="1" :max="termUnit === 'YEARS' ? 50 : 600" class="w-full" />

          <div class="flex flex-wrap gap-1.5">
            <button
              v-for="m in [12, 24, 36, 60, 120, 240]"
              :key="m"
              type="button"
              class="px-2.5 py-1 rounded-full text-[11px] font-medium border transition-colors"
              :class="termMonths === m
                ? 'bg-emerald-50 border-emerald-300 text-emerald-700'
                : 'bg-white border-slate-200 text-slate-600 hover:bg-slate-50'"
              @click="selectTermMonths(m)"
            >
              {{ m >= 12 && m % 12 === 0 ? `${m / 12}y` : `${m}m` }}
            </button>
          </div>
        </div>

        <!-- Optional Extra Monthly Payment -->
        <UFormField :label="t.loan.extraPayment" :hint="t.loan.extraHint">
          <UInput v-model.number="extraMonthlyPayment" type="number" min="0" step="25" class="w-full" />
        </UFormField>
      </div>

      <!-- Summary KPIs & Visual Charts -->
      <div class="lg:col-span-7 space-y-4">
        <div class="grid grid-cols-2 gap-3 sm:gap-4">
          <div class="bg-white border border-slate-200 rounded-xl p-4 shadow-xs space-y-1">
            <div class="text-xs font-medium text-slate-500">{{ t.loan.totalInterest }}</div>
            <div class="text-lg sm:text-2xl font-bold text-rose-600 truncate">{{ fmt(result.totalInterest) }}</div>
            <div class="text-[11px] text-slate-500">{{ t.loan.overMonths }} {{ result.actualMonths }} {{ t.loan.monthsWord }}</div>
          </div>
          <div class="bg-white border border-slate-200 rounded-xl p-4 shadow-xs space-y-1">
            <div class="text-xs font-medium text-slate-500">{{ t.loan.totalRepayment }}</div>
            <div class="text-lg sm:text-2xl font-bold text-slate-900 truncate">{{ fmt(result.totalRepayment) }}</div>
            <div class="text-[11px] text-slate-500">{{ t.loan.principalPlusInterest }}</div>
          </div>
          <div class="bg-white border border-slate-200 rounded-xl p-4 shadow-xs space-y-1">
            <div class="text-xs font-medium text-slate-500">{{ t.loan.totalCost }}</div>
            <div class="text-lg sm:text-2xl font-bold text-slate-900 truncate">{{ fmt(result.totalCost) }}</div>
            <div class="text-[11px] text-slate-500">{{ t.loan.includesDown }} ({{ fmt(result.downPayment) }})</div>
          </div>
          <div class="bg-white border border-slate-200 rounded-xl p-4 shadow-xs space-y-1">
            <div class="text-xs font-medium text-slate-500">{{ t.loan.monthlyPlusExtra }}</div>
            <div class="text-lg sm:text-2xl font-bold text-emerald-700 truncate">
              {{ fmt(result.monthlyPayment + (Number(extraMonthlyPayment) || 0)) }}
            </div>
            <div class="text-[11px] text-slate-500">
              {{ result.monthsSaved > 0 ? `${result.monthsSaved} ${t.loan.payoffEarlier}` : t.loan.standardSchedule }}
            </div>
          </div>
        </div>

        <div class="grid grid-cols-1 md:grid-cols-2 gap-4">
          <div class="bg-white border border-slate-200 rounded-xl p-4 shadow-xs space-y-2">
            <h3 class="text-sm font-semibold text-slate-900">{{ t.loan.costBreakdown }}</h3>
            <FinanceChart :option="costDonutOption" height="220px" />
          </div>
          <div class="bg-white border border-slate-200 rounded-xl p-4 shadow-xs space-y-2">
            <h3 class="text-sm font-semibold text-slate-900">{{ t.loan.balancePaydown }}</h3>
            <FinanceChart :option="balanceLineOption" height="220px" />
          </div>
        </div>
      </div>
    </div>

    <!-- Amortization Schedule -->
    <div class="bg-white border border-slate-200 rounded-xl overflow-hidden shadow-xs">
      <div class="p-4 sm:p-5 border-b border-slate-100 flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 class="text-base font-semibold text-slate-900">{{ t.loan.scheduleTitle }}</h2>
          <p class="text-xs text-slate-500">{{ t.loan.scheduleSub }}</p>
        </div>
        <div class="inline-flex rounded-lg bg-slate-100 p-1 text-xs font-medium">
          <button
            type="button"
            class="px-2.5 py-1 rounded-md"
            :class="scheduleView === 'MONTHLY' ? 'bg-white text-slate-900 shadow-2xs' : 'text-slate-500'"
            @click="scheduleView = 'MONTHLY'"
          >
            {{ t.loan.monthly }} ({{ result.schedule.length }})
          </button>
          <button
            type="button"
            class="px-2.5 py-1 rounded-md"
            :class="scheduleView === 'YEARLY' ? 'bg-white text-slate-900 shadow-2xs' : 'text-slate-500'"
            @click="scheduleView = 'YEARLY'"
          >
            {{ t.loan.yearly }} ({{ yearlySchedule.length }})
          </button>
        </div>
      </div>

      <!-- Mobile Cards (< md) -->
      <div class="md:hidden divide-y divide-slate-100">
        <div v-for="row in displayedRows.slice(0, visibleCount)" :key="row.label" class="p-4 space-y-1.5 text-sm">
          <div class="flex items-center justify-between">
            <span class="font-semibold text-slate-900">{{ row.label }}</span>
            <span class="font-bold text-slate-900">{{ fmt(row.payment) }}</span>
          </div>
          <div class="flex items-center justify-between text-xs text-slate-500">
            <span>{{ t.loan.principal }}: <strong class="text-emerald-700">{{ fmt(row.principal) }}</strong> · {{ t.loan.interest }}: <strong class="text-rose-600">{{ fmt(row.interest) }}</strong></span>
          </div>
          <div class="text-xs text-slate-500">
            {{ t.loan.remainingBalance }}: <strong class="text-slate-800">{{ fmt(row.remainingBalance) }}</strong>
          </div>
        </div>
      </div>

      <!-- Desktop Table (md+) -->
      <div class="hidden md:block overflow-x-auto">
        <table class="w-full text-sm">
          <thead class="bg-slate-50 border-b border-slate-200 text-xs font-semibold uppercase tracking-wider text-slate-500">
            <tr>
              <th class="text-left px-4 py-3">{{ t.loan.period }}</th>
              <th class="text-right px-4 py-3">{{ t.loan.payment }}</th>
              <th class="text-right px-4 py-3">{{ t.loan.principal }}</th>
              <th class="text-right px-4 py-3">{{ t.loan.interest }}</th>
              <th class="text-right px-4 py-3">{{ t.loan.remainingBalance }}</th>
            </tr>
          </thead>
          <tbody class="divide-y divide-slate-100">
            <tr v-for="row in displayedRows.slice(0, visibleCount)" :key="row.label" class="hover:bg-slate-50/70">
              <td class="px-4 py-2.5 font-medium text-slate-700">{{ row.label }}</td>
              <td class="px-4 py-2.5 text-right font-semibold text-slate-900">{{ fmt(row.payment) }}</td>
              <td class="px-4 py-2.5 text-right text-emerald-700">{{ fmt(row.principal) }}</td>
              <td class="px-4 py-2.5 text-right text-rose-600">{{ fmt(row.interest) }}</td>
              <td class="px-4 py-2.5 text-right font-medium text-slate-800">{{ fmt(row.remainingBalance) }}</td>
            </tr>
          </tbody>
        </table>
      </div>

      <div v-if="displayedRows.length > visibleCount" class="p-3 border-t border-slate-100 text-center">
        <UButton size="xs" color="neutral" variant="outline" @click="visibleCount += 24">
          Show more ({{ displayedRows.length - visibleCount }} remaining)
        </UButton>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { calculateLoan, type LoanInterestMethod } from '~/utils/loanCalculator'

const auth = useAuthStore()
const { t } = useI18n()

const currencies = [
  { code: 'USD', symbol: '$', digits: 2 },
  { code: 'KHR', symbol: '៛', digits: 2 },
  { code: 'THB', symbol: '฿', digits: 2 },
  { code: 'EUR', symbol: '€', digits: 2 },
  { code: 'JPY', symbol: '¥', digits: 0 },
]

const currencyCode = ref(auth.user?.baseCurrencyCode || 'USD')
const curr = computed(() => currencies.find(c => c.code === currencyCode.value) || currencies[0]!)

const assetPrice = ref(25000)
const downPaymentMode = ref<'AMOUNT' | 'PERCENT'>('AMOUNT')
const downPaymentAmount = ref(5000)
const downPaymentPercentInput = ref(20)
const annualInterestRate = ref(6.5)
const interestMethod = ref<LoanInterestMethod>('REDUCING_BALANCE')
const termUnit = ref<'YEARS' | 'MONTHS'>('YEARS')
const termValue = ref(5)
const extraMonthlyPayment = ref(0)

const scheduleView = ref<'MONTHLY' | 'YEARLY'>('MONTHLY')
const visibleCount = ref(24)

const effectiveDownPayment = computed(() => {
  if (downPaymentMode.value === 'PERCENT') {
    return (Number(assetPrice.value) || 0) * ((Number(downPaymentPercentInput.value) || 0) / 100)
  }
  return Number(downPaymentAmount.value) || 0
})

const termMonths = computed(() => {
  const val = Math.max(1, Math.round(Number(termValue.value) || 1))
  return termUnit.value === 'YEARS' ? val * 12 : val
})

function setDownPaymentPct(pct: number) {
  downPaymentPercentInput.value = pct
  downPaymentAmount.value = Math.round(((Number(assetPrice.value) || 0) * pct) / 100)
}

function switchTermUnit(unit: 'YEARS' | 'MONTHS') {
  if (termUnit.value === unit) return
  if (unit === 'MONTHS') {
    termValue.value = Math.max(1, Math.round((Number(termValue.value) || 1) * 12))
  } else {
    termValue.value = Math.max(1, Math.round((Number(termValue.value) || 12) / 12))
  }
  termUnit.value = unit
}

function selectTermMonths(months: number) {
  if (termUnit.value === 'YEARS' && months % 12 === 0) {
    termValue.value = months / 12
  } else {
    termUnit.value = 'MONTHS'
    termValue.value = months
  }
}

const result = computed(() =>
  calculateLoan({
    assetPrice: Number(assetPrice.value) || 0,
    downPayment: effectiveDownPayment.value,
    annualInterestRate: Number(annualInterestRate.value) || 0,
    termMonths: termMonths.value,
    interestMethod: interestMethod.value,
    extraMonthlyPayment: Number(extraMonthlyPayment.value) || 0,
    digits: curr.value.digits,
  }),
)

const yearlySchedule = computed(() => {
  const rows: Array<{ label: string; payment: number; principal: number; interest: number; remainingBalance: number }> = []
  for (let i = 0; i < result.value.schedule.length; i += 12) {
    const slice = result.value.schedule.slice(i, i + 12)
    rows.push({
      label: `${t.value.loan.yearLabel} ${Math.floor(i / 12) + 1}`,
      payment: slice.reduce((a, r) => a + r.payment, 0),
      principal: slice.reduce((a, r) => a + r.principal + r.extraPayment, 0),
      interest: slice.reduce((a, r) => a + r.interest, 0),
      remainingBalance: slice[slice.length - 1]?.remainingBalance ?? 0,
    })
  }
  return rows
})

const displayedRows = computed(() => {
  if (scheduleView.value === 'YEARLY') return yearlySchedule.value
  return result.value.schedule.map(r => ({
    label: `${t.value.loan.monthLabel} ${r.month}`,
    payment: r.payment,
    principal: r.principal + r.extraPayment,
    interest: r.interest,
    remainingBalance: r.remainingBalance,
  }))
})

function fmt(val: number): string {
  return `${curr.value.symbol}${val.toLocaleString('en-US', {
    minimumFractionDigits: curr.value.digits,
    maximumFractionDigits: curr.value.digits,
  })}`
}

const costDonutOption = computed(() => ({
  tooltip: { trigger: 'item', formatter: '{b}: {c} ({d}%)' },
  legend: { bottom: 0, textStyle: { color: '#475569', fontSize: 11 } },
  series: [
    {
      type: 'pie',
      radius: ['52%', '76%'],
      center: ['50%', '42%'],
      itemStyle: { borderRadius: 4, borderColor: '#fff', borderWidth: 2 },
      label: { show: false },
      data: [
        { name: 'Down Payment', value: result.value.downPayment, itemStyle: { color: '#0EA5E9' } },
        { name: 'Loan Principal', value: result.value.loanPrincipal, itemStyle: { color: '#059669' } },
        { name: 'Total Interest', value: result.value.totalInterest, itemStyle: { color: '#E11D48' } },
      ],
    },
  ],
}))

const balanceLineOption = computed(() => {
  const pts = yearlySchedule.value.length >= 2
    ? yearlySchedule.value
    : result.value.schedule.map(r => ({ label: `M${r.month}`, remainingBalance: r.remainingBalance }))
  return {
    tooltip: { trigger: 'axis' },
    grid: { left: 50, right: 14, top: 14, bottom: 26 },
    xAxis: { type: 'category', data: pts.map(p => p.label), axisLabel: { color: '#64748B', fontSize: 10 } },
    yAxis: { type: 'value', splitLine: { lineStyle: { color: '#F1F5F9' } }, axisLabel: { color: '#64748B', fontSize: 10 } },
    series: [
      {
        name: 'Remaining Balance',
        type: 'line',
        smooth: true,
        itemStyle: { color: '#059669' },
        areaStyle: { color: 'rgba(5, 150, 105, 0.12)' },
        data: pts.map(p => p.remainingBalance),
      },
    ],
  }
})

function exportScheduleCsv() {
  const lines = ['Month,Payment,Principal,Interest,Extra Payment,Remaining Balance']
  for (const r of result.value.schedule) {
    lines.push([r.month, r.payment, r.principal, r.interest, r.extraPayment, r.remainingBalance].join(','))
  }
  const blob = new Blob(['\uFEFF' + lines.join('\n')], { type: 'text/csv;charset=utf-8;' })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = `finora-loan-schedule-${currencyCode.value}.csv`
  a.click()
  URL.revokeObjectURL(url)
}
</script>
