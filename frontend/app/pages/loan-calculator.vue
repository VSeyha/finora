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
        <UButton
          v-if="activeTab === 'CALCULATOR'"
          color="neutral"
          variant="outline"
          size="sm"
          @click="exportScheduleCsv"
        >
          {{ t.loan.exportCsv }}
        </UButton>
        <ClientOnly>
          <NuxtLink v-if="auth.isAuthenticated" to="/recurring">
            <UButton color="primary" size="sm">{{ t.loan.schedulePayment }}</UButton>
          </NuxtLink>
        </ClientOnly>
      </div>
    </div>

    <!-- Mode Tabs -->
    <div class="inline-flex flex-wrap rounded-xl bg-slate-100 p-1 gap-1">
      <button
        type="button"
        class="px-4 py-2 rounded-lg text-sm font-semibold transition-colors cursor-pointer flex items-center gap-2"
        :class="activeTab === 'ADVISOR' ? 'bg-white text-slate-900 shadow-xs' : 'text-slate-600 hover:text-slate-900'"
        @click="activeTab = 'ADVISOR'"
      >
        <span>{{ t.loan.tabAdvisor }}</span>
        <UBadge size="xs" color="primary" variant="subtle">{{ t.loan.recommendedBadge }}</UBadge>
      </button>
      <button
        type="button"
        class="px-4 py-2 rounded-lg text-sm font-semibold transition-colors cursor-pointer"
        :class="activeTab === 'CALCULATOR' ? 'bg-white text-slate-900 shadow-xs' : 'text-slate-600 hover:text-slate-900'"
        @click="activeTab = 'CALCULATOR'"
      >
        {{ t.loan.tabCalculator }}
      </button>
    </div>

    <!-- ========================================================== -->
    <!-- TAB 1: SAFE BORROWING ADVISOR                              -->
    <!-- ========================================================== -->
    <template v-if="activeTab === 'ADVISOR'">
      <!-- Hero Safe Recommendation Banner -->
      <div
        class="rounded-2xl p-5 sm:p-6 shadow-sm flex flex-col lg:flex-row lg:items-center justify-between gap-5 text-white"
        :class="affordability.recommended.loanAmount > 0 ? 'bg-emerald-600' : 'bg-amber-600'"
      >
        <div class="space-y-1.5 min-w-0">
          <div class="text-xs font-semibold uppercase tracking-wider text-white/80">
            {{ t.loan.safeHeroTitle }}
          </div>
          <div class="text-3xl sm:text-4xl font-bold tracking-tight">
            {{ fmt(affordability.recommended.loanAmount) }}
          </div>
          <div v-if="affordability.recommended.loanAmount > 0" class="text-xs sm:text-sm text-white/90">
            {{ t.loan.safePaymentLabel }}: <strong>{{ fmt(affordability.recommended.monthlyPayment) }}{{ t.loan.perMonth }}</strong>
            · {{ t.loan.dtiLabel }} {{ affordability.recommended.dtiPercent }}%
            · {{ t.loan.keepsSavingsLabel }} <strong>{{ fmt(affordability.recommended.leftoverCashFlow) }}</strong>{{ t.loan.forSavingsSuffix }}
          </div>
          <div v-else class="text-xs sm:text-sm text-white/95">
            {{ t.loan.safeHeroZeroHint }}
          </div>
        </div>

        <div class="flex flex-col sm:flex-row sm:items-center gap-4 border-t lg:border-t-0 lg:border-l border-white/25 pt-4 lg:pt-0 lg:pl-6">
          <div class="grid grid-cols-2 gap-4 sm:gap-6">
            <div>
              <div class="text-[11px] text-white/80">{{ t.loan.bankMaxShort }}</div>
              <div class="text-base sm:text-lg font-bold">{{ fmt(affordability.bankMax.loanAmount) }}</div>
              <div
                v-if="affordability.bankMaxCausesDeficit"
                class="text-[11px] font-semibold text-amber-200 mt-0.5"
              >
                {{ t.loan.bankDeficitTag }}
              </div>
            </div>
            <div>
              <div class="text-[11px] text-white/80">
                {{ advisorDownPayment > 0 ? t.loan.totalBudgetShort : t.loan.stressTestShort }}
              </div>
              <div class="text-base sm:text-lg font-bold">
                {{ fmt(advisorDownPayment > 0 ? affordability.recommended.totalPurchaseBudget : affordability.stressTestSafeLoanAmount) }}
              </div>
              <div class="text-[11px] text-white/80 mt-0.5">
                {{ advisorDownPayment > 0 ? `${t.loan.downPayment}: ${fmt(advisorDownPayment)}` : `${affordability.stressTestApr}% APR` }}
              </div>
            </div>
          </div>

          <button
            v-if="affordability.recommended.loanAmount > 0"
            type="button"
            class="px-4 py-2.5 rounded-xl bg-white text-emerald-700 hover:bg-emerald-50 font-semibold text-xs sm:text-sm transition-colors cursor-pointer shrink-0 shadow-xs"
            @click="applyLoanToCalculator(affordability.recommended.loanAmount)"
          >
            {{ t.loan.applySafeToCalcBtn }}
          </button>
        </div>
      </div>

      <!-- Main Advisor Grid -->
      <div class="grid grid-cols-1 lg:grid-cols-12 gap-5">
        <!-- Left Controls: Financial Profile & Loan Terms -->
        <div class="lg:col-span-5 bg-white border border-slate-200 rounded-xl p-5 shadow-xs space-y-4">
          <div class="flex items-center justify-between">
            <h2 class="text-base font-semibold text-slate-900">{{ t.loan.financialProfileTitle }}</h2>
            <select
              v-model="currencyCode"
              class="h-8 rounded-md border border-slate-300 bg-white px-2 text-xs font-semibold text-slate-700"
            >
              <option v-for="c in currencies" :key="c.code" :value="c.code">
                {{ c.code }} ({{ c.symbol }})
              </option>
            </select>
          </div>

          <UFormField :label="t.loan.monthlyIncome" required>
            <UInput v-model.number="monthlyIncome" type="number" min="0" step="100" class="w-full" />
          </UFormField>

          <UFormField :label="t.loan.existingDebts" :hint="t.loan.existingDebtsHint">
            <UInput v-model.number="existingMonthlyDebts" type="number" min="0" step="50" class="w-full" />
          </UFormField>

          <UFormField :label="t.loan.monthlyExpenses" :hint="t.loan.monthlyExpensesHint">
            <UInput v-model.number="monthlyExpenses" type="number" min="0" step="50" class="w-full" />
          </UFormField>

          <!-- Safety Buffer % -->
          <div class="space-y-2">
            <div class="flex items-center justify-between">
              <label class="text-xs font-medium text-slate-700">{{ t.loan.safetyBuffer }} ({{ safetyBufferPercent }}%)</label>
              <span class="text-xs font-semibold text-emerald-700">{{ fmt(affordability.safetyBufferAmount) }}</span>
            </div>
            <div class="flex flex-wrap gap-1.5">
              <button
                v-for="pct in [10, 15, 20, 25]"
                :key="pct"
                type="button"
                class="px-2.5 py-1 rounded-full text-[11px] font-medium border transition-colors cursor-pointer"
                :class="safetyBufferPercent === pct
                  ? 'bg-emerald-50 border-emerald-300 text-emerald-700'
                  : 'bg-white border-slate-200 text-slate-600 hover:bg-slate-50'"
                @click="safetyBufferPercent = pct"
              >
                {{ pct }}%
              </button>
            </div>
            <p class="text-[11px] text-slate-500">
              {{ fmt(affordability.safetyBufferAmount) }} {{ t.loan.safetyBufferReserved }}
            </p>
          </div>

          <div class="border-t border-slate-100 pt-4 space-y-4">
            <h3 class="text-sm font-semibold text-slate-900">{{ t.loan.loanTermsTitle }}</h3>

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
                  class="px-2.5 py-1 rounded-full text-[11px] font-medium border transition-colors cursor-pointer"
                  :class="termMonths === m
                    ? 'bg-emerald-50 border-emerald-300 text-emerald-700'
                    : 'bg-white border-slate-200 text-slate-600 hover:bg-slate-50'"
                  @click="selectTermMonths(m)"
                >
                  {{ m >= 12 && m % 12 === 0 ? `${m / 12}y` : `${m}m` }}
                </button>
              </div>
            </div>

            <UFormField :label="t.loan.plannedDownPayment">
              <UInput v-model.number="advisorDownPayment" type="number" min="0" step="500" class="w-full" />
            </UFormField>
          </div>
        </div>

        <!-- Right Column: 3-Tier Cards, Guidance, Charts & Target Loan Check -->
        <div class="lg:col-span-7 space-y-4">
          <!-- 3-Tier Comparison Cards -->
          <div class="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <!-- Conservative -->
            <div class="bg-white border border-slate-200 rounded-xl p-4 shadow-xs flex flex-col justify-between space-y-3">
              <div class="space-y-1">
                <div class="text-xs font-semibold text-sky-700">{{ t.loan.tierConservativeTitle }}</div>
                <div class="text-[11px] text-slate-500">{{ t.loan.tierConservativeSub }}</div>
                <div class="text-xl font-bold text-slate-900 pt-1 truncate">{{ fmt(affordability.conservative.loanAmount) }}</div>
              </div>
              <div class="space-y-1.5 text-xs border-t border-slate-100 pt-2.5">
                <div class="flex justify-between gap-2">
                  <span class="text-slate-500">{{ t.loan.tierMonthlyPayment }}</span>
                  <span class="font-semibold text-slate-800">{{ fmt(affordability.conservative.monthlyPayment) }}</span>
                </div>
                <div class="flex justify-between gap-2">
                  <span class="text-slate-500">{{ t.loan.tierTotalDti }}</span>
                  <span class="font-semibold text-slate-800">{{ affordability.conservative.dtiPercent }}%</span>
                </div>
                <div class="flex justify-between gap-2">
                  <span class="text-slate-500">{{ t.loan.tierLeftover }}</span>
                  <span class="font-semibold text-emerald-700">{{ fmt(affordability.conservative.leftoverCashFlow) }}</span>
                </div>
                <div v-if="advisorDownPayment > 0" class="flex justify-between gap-2">
                  <span class="text-slate-500">{{ t.loan.tierPurchaseBudget }}</span>
                  <span class="font-semibold text-slate-800">{{ fmt(affordability.conservative.totalPurchaseBudget) }}</span>
                </div>
              </div>
              <UButton
                v-if="affordability.conservative.loanAmount > 0"
                size="xs"
                color="neutral"
                variant="outline"
                block
                @click="applyLoanToCalculator(affordability.conservative.loanAmount)"
              >
                {{ t.loan.tierUseBtn }}
              </UButton>
            </div>

            <!-- Finora Safe (Highlighted) -->
            <div class="bg-emerald-50/50 border-2 border-emerald-500 rounded-xl p-4 shadow-xs flex flex-col justify-between space-y-3">
              <div class="space-y-1">
                <div class="flex items-center justify-between gap-1">
                  <span class="text-xs font-bold text-emerald-800">{{ t.loan.tierSafeTitle }}</span>
                  <UBadge size="xs" color="primary" variant="solid">{{ t.loan.recommendedBadge }}</UBadge>
                </div>
                <div class="text-[11px] text-emerald-700">{{ t.loan.tierSafeSub }}</div>
                <div class="text-xl font-bold text-emerald-900 pt-1 truncate">{{ fmt(affordability.recommended.loanAmount) }}</div>
              </div>
              <div class="space-y-1.5 text-xs border-t border-emerald-200/70 pt-2.5">
                <div class="flex justify-between gap-2">
                  <span class="text-slate-600">{{ t.loan.tierMonthlyPayment }}</span>
                  <span class="font-semibold text-slate-900">{{ fmt(affordability.recommended.monthlyPayment) }}</span>
                </div>
                <div class="flex justify-between gap-2">
                  <span class="text-slate-600">{{ t.loan.tierTotalDti }}</span>
                  <span class="font-semibold text-emerald-800">{{ affordability.recommended.dtiPercent }}%</span>
                </div>
                <div class="flex justify-between gap-2">
                  <span class="text-slate-600">{{ t.loan.tierLeftover }}</span>
                  <span class="font-semibold text-emerald-700">{{ fmt(affordability.recommended.leftoverCashFlow) }}</span>
                </div>
                <div v-if="advisorDownPayment > 0" class="flex justify-between gap-2">
                  <span class="text-slate-600">{{ t.loan.tierPurchaseBudget }}</span>
                  <span class="font-semibold text-slate-900">{{ fmt(affordability.recommended.totalPurchaseBudget) }}</span>
                </div>
              </div>
              <UButton
                v-if="affordability.recommended.loanAmount > 0"
                size="xs"
                color="primary"
                block
                @click="applyLoanToCalculator(affordability.recommended.loanAmount)"
              >
                {{ t.loan.tierUseBtn }}
              </UButton>
            </div>

            <!-- Estimated Bank Max -->
            <div
              class="rounded-xl p-4 shadow-xs flex flex-col justify-between space-y-3 border"
              :class="affordability.bankMaxCausesDeficit ? 'bg-rose-50/40 border-rose-200' : 'bg-white border-slate-200'"
            >
              <div class="space-y-1">
                <div class="text-xs font-semibold text-amber-700">{{ t.loan.tierBankTitle }}</div>
                <div class="text-[11px] text-slate-500">{{ t.loan.tierBankSub }}</div>
                <div class="text-xl font-bold text-slate-900 pt-1 truncate">{{ fmt(affordability.bankMax.loanAmount) }}</div>
              </div>
              <div class="space-y-1.5 text-xs border-t border-slate-100 pt-2.5">
                <div class="flex justify-between gap-2">
                  <span class="text-slate-500">{{ t.loan.tierMonthlyPayment }}</span>
                  <span class="font-semibold text-slate-800">{{ fmt(affordability.bankMax.monthlyPayment) }}</span>
                </div>
                <div class="flex justify-between gap-2">
                  <span class="text-slate-500">{{ t.loan.tierTotalDti }}</span>
                  <span class="font-semibold text-amber-700">{{ affordability.bankMax.dtiPercent }}%</span>
                </div>
                <div class="flex justify-between gap-2">
                  <span class="text-slate-500">{{ t.loan.tierLeftover }}</span>
                  <span
                    class="font-semibold"
                    :class="affordability.bankMax.leftoverCashFlow < 0 ? 'text-rose-600' : 'text-amber-700'"
                  >
                    {{ fmtSigned(affordability.bankMax.leftoverCashFlow) }}
                  </span>
                </div>
                <div v-if="advisorDownPayment > 0" class="flex justify-between gap-2">
                  <span class="text-slate-500">{{ t.loan.tierPurchaseBudget }}</span>
                  <span class="font-semibold text-slate-800">{{ fmt(affordability.bankMax.totalPurchaseBudget) }}</span>
                </div>
              </div>
              <UButton
                v-if="affordability.bankMax.loanAmount > 0"
                size="xs"
                color="neutral"
                variant="ghost"
                block
                @click="applyLoanToCalculator(affordability.bankMax.loanAmount)"
              >
                {{ t.loan.tierUseBtn }}
              </UButton>
            </div>
          </div>

          <!-- Why Finora Recommends This Amount -->
          <div class="bg-white border border-slate-200 rounded-xl p-4 sm:p-5 shadow-xs space-y-3">
            <h3 class="text-sm font-semibold text-slate-900">{{ t.loan.whyTitle }}</h3>
            <p class="text-xs sm:text-sm text-slate-600 leading-relaxed">
              {{ limitingFactorExplanation }}
            </p>

            <div
              v-if="affordability.bankMaxCausesDeficit"
              class="p-3 rounded-lg bg-rose-50 border border-rose-200 text-rose-800 text-xs leading-relaxed"
            >
              <strong>{{ t.loan.bankDeficitWarningPrefix }}</strong>
              {{ t.loan.bankDeficitWarningBody }}
              <strong>{{ fmt(Math.abs(affordability.bankMax.leftoverCashFlow)) }}{{ t.loan.perMonth }}</strong>
              {{ t.loan.bankDeficitWarningSuffix }}
            </div>

            <div
              v-if="affordability.recommended.loanAmount > 0"
              class="p-3 rounded-lg bg-slate-50 border border-slate-200 text-slate-700 text-xs leading-relaxed"
            >
              <strong>{{ t.loan.stressTestNotePrefix }}</strong>
              {{ t.loan.stressTestNoteMid }} {{ affordability.stressTestApr }}{{ t.loan.stressTestNoteSuffix }}
              <strong class="text-slate-900">{{ fmt(affordability.stressTestSafeLoanAmount) }}</strong>.
            </div>
          </div>

          <!-- Visual Charts -->
          <div class="grid grid-cols-1 md:grid-cols-2 gap-4">
            <div class="bg-white border border-slate-200 rounded-xl p-4 shadow-xs space-y-2">
              <h3 class="text-sm font-semibold text-slate-900">{{ t.loan.incomeAllocationTitle }}</h3>
              <FinanceChart :option="incomeAllocationOption" height="230px" />
            </div>
            <div class="bg-white border border-slate-200 rounded-xl p-4 shadow-xs space-y-2">
              <h3 class="text-sm font-semibold text-slate-900">{{ t.loan.borrowingComparisonTitle }}</h3>
              <FinanceChart :option="borrowingComparisonOption" height="230px" />
            </div>
          </div>

          <!-- Current Calculator Loan Health Check -->
          <div
            v-if="affordability.targetLoanAssessment"
            class="bg-white border border-slate-200 rounded-xl p-4 sm:p-5 shadow-xs space-y-3"
          >
            <div class="flex flex-wrap items-center justify-between gap-2">
              <div>
                <h3 class="text-sm font-semibold text-slate-900">{{ t.loan.targetCheckTitle }}</h3>
                <p class="text-xs text-slate-500">{{ t.loan.targetCheckSub }}</p>
              </div>
              <UBadge :color="statusBadgeColor(affordability.targetLoanAssessment.status)" variant="subtle" size="sm">
                {{ statusLabel(affordability.targetLoanAssessment.status) }}
              </UBadge>
            </div>

            <div class="grid grid-cols-2 sm:grid-cols-4 gap-3 text-xs">
              <div class="p-2.5 rounded-lg bg-slate-50">
                <div class="text-slate-500">{{ t.loan.currentLoanLabel }}</div>
                <div class="font-bold text-slate-900 mt-0.5">{{ fmt(affordability.targetLoanAssessment.desiredLoanAmount) }}</div>
              </div>
              <div class="p-2.5 rounded-lg bg-slate-50">
                <div class="text-slate-500">{{ t.loan.tierMonthlyPayment }}</div>
                <div class="font-bold text-slate-900 mt-0.5">{{ fmt(affordability.targetLoanAssessment.monthlyPayment) }}</div>
              </div>
              <div class="p-2.5 rounded-lg bg-slate-50">
                <div class="text-slate-500">{{ t.loan.tierTotalDti }}</div>
                <div class="font-bold text-slate-900 mt-0.5">{{ affordability.targetLoanAssessment.dtiPercent }}%</div>
              </div>
              <div class="p-2.5 rounded-lg bg-slate-50">
                <div class="text-slate-500">{{ t.loan.leftoverAfterLoan }}</div>
                <div
                  class="font-bold mt-0.5"
                  :class="affordability.targetLoanAssessment.leftoverCashFlow < 0 ? 'text-rose-600' : 'text-emerald-700'"
                >
                  {{ fmtSigned(affordability.targetLoanAssessment.leftoverCashFlow) }}
                </div>
              </div>
            </div>

            <p class="text-xs text-slate-600 leading-relaxed">
              {{ targetStatusMessage(affordability.targetLoanAssessment.status) }}
              <span v-if="affordability.targetLoanAssessment.overSafeLimitAmount > 0" class="font-semibold text-rose-700">
                ({{ t.loan.overSafeBy }} {{ fmt(affordability.targetLoanAssessment.overSafeLimitAmount) }})
              </span>
            </p>
          </div>
        </div>
      </div>
    </template>

    <!-- ========================================================== -->
    <!-- TAB 2: PAYMENT & AMORTIZATION CALCULATOR                   -->
    <!-- ========================================================== -->
    <template v-else>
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

      <!-- Inline Safe Borrowing Health Check Strip -->
      <div
        v-if="affordability.targetLoanAssessment"
        class="rounded-xl border p-4 flex flex-wrap items-center justify-between gap-3"
        :class="statusStripClass(affordability.targetLoanAssessment.status)"
      >
        <div class="space-y-1 min-w-0">
          <div class="flex flex-wrap items-center gap-2">
            <UBadge :color="statusBadgeColor(affordability.targetLoanAssessment.status)" variant="solid" size="xs">
              {{ statusLabel(affordability.targetLoanAssessment.status) }}
            </UBadge>
            <span class="text-xs sm:text-sm font-semibold text-slate-900">
              {{ t.loan.safeLimitLabel }}: {{ fmt(affordability.recommended.loanAmount) }}
            </span>
            <span class="text-xs text-slate-600">
              · {{ t.loan.dtiLabel }} {{ affordability.targetLoanAssessment.dtiPercent }}%
              · {{ t.loan.leftoverAfterLoan }}: {{ fmtSigned(affordability.targetLoanAssessment.leftoverCashFlow) }}
            </span>
          </div>
          <p class="text-xs text-slate-700">
            {{ targetStatusMessage(affordability.targetLoanAssessment.status) }}
          </p>
        </div>

        <div class="flex items-center gap-2 shrink-0">
          <UButton
            v-if="affordability.targetLoanAssessment.status !== 'COMFORTABLE' && affordability.recommended.loanAmount > 0"
            size="xs"
            color="primary"
            @click="applyLoanToCalculator(affordability.recommended.loanAmount)"
          >
            {{ t.loan.setToSafeBtn }}
          </UButton>
          <UButton size="xs" color="neutral" variant="outline" @click="activeTab = 'ADVISOR'">
            {{ t.loan.adjustProfileBtn }}
          </UButton>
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
          <UButton size="xs" color="neutral" variant="outline" @click="() => { visibleCount += 24 }">
            {{ t.loan.showMore }} ({{ displayedRows.length - visibleCount }} {{ t.loan.remaining }})
          </UButton>
        </div>
      </div>
    </template>
  </div>
</template>

<script setup lang="ts">
import {
  assessLoanAffordability,
  calculateLoan,
  type AffordabilityStatus,
  type LoanInterestMethod,
} from '~/utils/loanCalculator'

const auth = useAuthStore()
const { t } = useI18n()
const snackbar = useSnackbar()

const activeTab = ref<'ADVISOR' | 'CALCULATOR'>('ADVISOR')

const currencies = [
  { code: 'USD', symbol: '$', digits: 2 },
  { code: 'KHR', symbol: '៛', digits: 2 },
]

const currencyCode = ref(auth.user?.baseCurrencyCode || 'USD')
const curr = computed(() => currencies.find(c => c.code === currencyCode.value) || currencies[0]!)

// Shared loan terms
const annualInterestRate = ref(6.5)
const interestMethod = ref<LoanInterestMethod>('REDUCING_BALANCE')
const termUnit = ref<'YEARS' | 'MONTHS'>('YEARS')
const termValue = ref(5)

// Safe Borrowing Advisor inputs
const monthlyIncome = ref(2500)
const existingMonthlyDebts = ref(200)
const monthlyExpenses = ref(1100)
const safetyBufferPercent = ref(15)
const advisorDownPayment = ref(5000)

// Payment & Amortization inputs
const assetPrice = ref(25000)
const downPaymentMode = ref<'AMOUNT' | 'PERCENT'>('AMOUNT')
const downPaymentAmount = ref(5000)
const downPaymentPercentInput = ref(20)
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

const affordability = computed(() =>
  assessLoanAffordability({
    monthlyIncome: Number(monthlyIncome.value) || 0,
    existingMonthlyDebts: Number(existingMonthlyDebts.value) || 0,
    monthlyExpenses: Number(monthlyExpenses.value) || 0,
    annualInterestRate: Number(annualInterestRate.value) || 0,
    termMonths: termMonths.value,
    interestMethod: interestMethod.value,
    safetyBufferPercent: Number(safetyBufferPercent.value) || 0,
    downPayment: Number(advisorDownPayment.value) || 0,
    desiredLoanAmount: result.value.loanPrincipal,
    digits: curr.value.digits,
  }),
)

function applyLoanToCalculator(loanAmount: number) {
  const down = Math.max(0, Number(advisorDownPayment.value) || 0)
  downPaymentMode.value = 'AMOUNT'
  downPaymentAmount.value = down
  assetPrice.value = Math.round((loanAmount + down) * 100) / 100
  activeTab.value = 'CALCULATOR'
  snackbar.success(t.value.loan.appliedSafeToast)
}

const limitingFactorExplanation = computed(() => {
  switch (affordability.value.limitingFactor) {
    case 'EXISTING_DEBT_LIMIT':
      return t.value.loan.reasonExistingDebt
    case 'EXPENSES_AND_BUFFER':
      return t.value.loan.reasonExpensesBuffer
    default:
      return t.value.loan.reasonSafeDti
  }
})

function statusBadgeColor(status: AffordabilityStatus): 'success' | 'warning' | 'error' {
  if (status === 'COMFORTABLE') return 'success'
  if (status === 'STRETCHED') return 'warning'
  return 'error'
}

function statusStripClass(status: AffordabilityStatus): string {
  if (status === 'COMFORTABLE') return 'bg-emerald-50/70 border-emerald-200'
  if (status === 'STRETCHED') return 'bg-amber-50/70 border-amber-200'
  return 'bg-rose-50/70 border-rose-200'
}

function statusLabel(status: AffordabilityStatus): string {
  if (status === 'COMFORTABLE') return t.value.loan.statusComfortable
  if (status === 'STRETCHED') return t.value.loan.statusStretched
  return t.value.loan.statusRisky
}

function targetStatusMessage(status: AffordabilityStatus): string {
  if (status === 'COMFORTABLE') return t.value.loan.targetComfortableMsg
  if (status === 'STRETCHED') return t.value.loan.targetStretchedMsg
  return t.value.loan.targetRiskyMsg
}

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

function fmtSigned(val: number): string {
  if (val < 0) return `-${fmt(Math.abs(val))}`
  return fmt(val)
}

const incomeAllocationOption = computed(() => {
  const a = affordability.value
  const leftover = Math.max(0, a.recommended.leftoverCashFlow)
  return {
    tooltip: { trigger: 'item', formatter: '{b}: {c} ({d}%)' },
    legend: { bottom: 0, textStyle: { color: '#475569', fontSize: 11 } },
    series: [
      {
        type: 'pie',
        radius: ['50%', '74%'],
        center: ['50%', '41%'],
        itemStyle: { borderRadius: 4, borderColor: '#fff', borderWidth: 2 },
        label: { show: false },
        data: [
          { name: t.value.loan.chartExpenses, value: a.monthlyExpenses, itemStyle: { color: '#64748B' } },
          { name: t.value.loan.chartExistingDebts, value: a.existingMonthlyDebts, itemStyle: { color: '#F59E0B' } },
          { name: t.value.loan.chartNewLoan, value: a.recommended.monthlyPayment, itemStyle: { color: '#0EA5E9' } },
          { name: t.value.loan.chartSavingsBuffer, value: leftover, itemStyle: { color: '#059669' } },
        ],
      },
    ],
  }
})

const borrowingComparisonOption = computed(() => {
  const a = affordability.value
  return {
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    grid: { left: 56, right: 12, top: 16, bottom: 28 },
    xAxis: {
      type: 'category',
      data: [
        t.value.loan.chartConservative,
        t.value.loan.chartFinoraSafe,
        t.value.loan.chartStressTest,
        t.value.loan.chartBankMax,
      ],
      axisLabel: { color: '#64748B', fontSize: 10 },
    },
    yAxis: {
      type: 'value',
      splitLine: { lineStyle: { color: '#F1F5F9' } },
      axisLabel: { color: '#64748B', fontSize: 10 },
    },
    series: [
      {
        type: 'bar',
        barMaxWidth: 34,
        itemStyle: { borderRadius: [6, 6, 0, 0] },
        data: [
          { value: a.conservative.loanAmount, itemStyle: { color: '#0EA5E9' } },
          { value: a.recommended.loanAmount, itemStyle: { color: '#059669' } },
          { value: a.stressTestSafeLoanAmount, itemStyle: { color: '#10B981' } },
          { value: a.bankMax.loanAmount, itemStyle: { color: a.bankMaxCausesDeficit ? '#E11D48' : '#F59E0B' } },
        ],
      },
    ],
  }
})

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
        { name: t.value.loan.downPayment, value: result.value.downPayment, itemStyle: { color: '#0EA5E9' } },
        { name: t.value.loan.loanAmount, value: result.value.loanPrincipal, itemStyle: { color: '#059669' } },
        { name: t.value.loan.totalInterest, value: result.value.totalInterest, itemStyle: { color: '#E11D48' } },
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
        name: t.value.loan.remainingBalance,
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
