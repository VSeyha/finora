<template>
  <div class="space-y-6">
    <!-- Top Back + Title -->
    <div class="flex flex-wrap items-start justify-between gap-3">
      <div class="space-y-1 min-w-0">
        <NuxtLink to="/groups" class="text-xs font-medium text-emerald-700 hover:underline">
          {{ t.groups.backToGroups }}
        </NuxtLink>
        <div class="flex flex-wrap items-center gap-2">
          <h1 class="text-2xl font-bold text-slate-900 truncate">{{ group?.name || t.groups.title }}</h1>
          <UBadge v-if="group" size="xs" :color="group.status === 'ARCHIVED' ? 'neutral' : 'success'" variant="subtle">
            {{ group.currencyCode }} · {{ group.status }}
          </UBadge>
        </div>
        <p v-if="group?.description" class="text-sm text-slate-500">{{ group.description }}</p>
      </div>

      <div v-if="group" class="flex flex-wrap items-center gap-2">
        <UButton
          v-if="group.shareToken"
          size="sm"
          color="neutral"
          variant="outline"
          @click="copyShareUrl"
        >
          {{ t.groups.copyShareBtn }}
        </UButton>
        <template v-if="group.status === 'ACTIVE'">
          <UButton size="sm" color="neutral" variant="outline" @click="openSettlementForm()">
            {{ t.groups.recordSettlementBtn }}
          </UButton>
          <UButton size="sm" color="primary" @click="openNewExpenseForm()">
            {{ t.groups.addExpenseBtn }}
          </UButton>
        </template>
        <UButton
          v-else-if="group.myRole === 'OWNER'"
          size="sm"
          color="primary"
          variant="soft"
          @click="unarchiveGroup"
        >
          {{ t.groups.unarchiveGroupBtn }}
        </UButton>
      </div>
    </div>

    <div v-if="errorMsg" class="p-3 rounded-lg bg-rose-50 border border-rose-200 text-rose-700 text-sm">
      {{ errorMsg }}
    </div>

    <PageSkeleton v-if="loading" variant="dashboard" />

    <template v-else-if="group">
      <!-- KPI Strip (2x2 mobile, 4-col desktop) -->
      <div class="grid grid-cols-2 lg:grid-cols-4 gap-3 sm:gap-4">
        <div class="bg-white border border-slate-200 rounded-xl p-4 shadow-xs space-y-1">
          <div class="text-xs text-slate-500">{{ t.groups.totalSpent }}</div>
          <div class="text-xl sm:text-2xl font-bold text-slate-900">{{ group.currencySymbol }}{{ group.totalExpenses }}</div>
          <div class="text-[11px] text-slate-400">{{ group.expenseCount }} {{ t.groups.expensesWord }}</div>
        </div>
        <div class="bg-white border border-slate-200 rounded-xl p-4 shadow-xs space-y-1">
          <div class="text-xs text-slate-500">{{ t.groups.outstandingDebt }}</div>
          <div class="text-xl sm:text-2xl font-bold text-amber-700">{{ group.currencySymbol }}{{ group.totalOutstandingDebt }}</div>
          <div class="text-[11px] text-slate-400">{{ group.suggestions.length }} {{ t.groups.tabSettlements.toLowerCase() }}</div>
        </div>
        <div class="bg-white border border-slate-200 rounded-xl p-4 shadow-xs space-y-1">
          <div class="text-xs text-slate-500">{{ t.groups.yourNetBalance }}</div>
          <div
            class="text-xl sm:text-2xl font-bold"
            :class="Number(myBalance?.netBalance || 0) > 0 ? 'text-emerald-700' : Number(myBalance?.netBalance || 0) < 0 ? 'text-rose-600' : 'text-slate-900'"
          >
            {{ Number(myBalance?.netBalance || 0) > 0 ? '+' : '' }}{{ group.currencySymbol }}{{ myBalance?.netBalance || '0.00' }}
          </div>
          <div class="text-[11px] text-slate-400">
            {{ Number(myBalance?.netBalance || 0) > 0 ? t.groups.owedToYou : Number(myBalance?.netBalance || 0) < 0 ? t.groups.youOweShort : t.groups.settled }}
          </div>
        </div>
        <div class="bg-white border border-slate-200 rounded-xl p-4 shadow-xs space-y-1">
          <div class="text-xs text-slate-500">{{ t.groups.tabMembers }}</div>
          <div class="text-xl sm:text-2xl font-bold text-slate-900">{{ group.activeMemberCount + group.guestCount }}</div>
          <div class="text-[11px] text-slate-400">
            {{ group.activeMemberCount }} {{ t.groups.membersWord }} · {{ group.guestCount }} {{ t.groups.guestsWord }}
          </div>
        </div>
      </div>

      <!-- Workspace Tabs -->
      <div class="flex flex-wrap gap-1.5 bg-slate-100 p-1 rounded-xl">
        <button
          v-for="tab in tabs"
          :key="tab.key"
          type="button"
          class="px-3.5 py-2 rounded-lg text-xs sm:text-sm font-semibold transition-colors cursor-pointer flex items-center gap-1.5"
          :class="activeTab === tab.key ? 'bg-white text-slate-900 shadow-xs' : 'text-slate-600 hover:text-slate-900'"
          @click="activeTab = tab.key"
        >
          <span>{{ tab.label }}</span>
          <UBadge v-if="tab.badge && tab.badge > 0" size="xs" color="warning" variant="solid">{{ tab.badge }}</UBadge>
        </button>
      </div>

      <!-- ================================================================ -->
      <!-- TAB 1: SHARED EXPENSES                                           -->
      <!-- ================================================================ -->
      <div v-if="activeTab === 'expenses'" class="space-y-4">
        <!-- Add / Edit Expense Panel -->
        <div v-if="showExpenseForm" class="bg-white border border-emerald-200 rounded-xl p-5 sm:p-6 shadow-xs space-y-4">
          <div class="flex items-center justify-between">
            <h2 class="font-semibold text-slate-900">
              {{ editingExpenseId ? t.groups.editExpenseTitle : t.groups.addExpenseBtn }}
            </h2>
            <UButton size="xs" color="neutral" variant="ghost" @click="closeExpenseForm">{{ t.accounts.cancel }}</UButton>
          </div>

          <form class="space-y-4" @submit.prevent="submitExpense">
            <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
              <UFormField :label="t.transactions.description" required>
                <UInput v-model="expenseForm.description" placeholder="e.g. Hotel room, Seafood dinner" class="w-full" required />
              </UFormField>

              <UFormField :label="`${t.transactions.amount} (${group.currencyCode})`" required>
                <UInput v-model="expenseForm.amount" type="number" step="0.01" min="0.01" placeholder="120.00" class="w-full" required />
              </UFormField>

              <UFormField :label="t.groups.paidBy" required>
                <select v-model="expenseForm.paidByMemberId" class="w-full h-9 rounded-md border border-slate-300 bg-white px-3 text-sm" required>
                  <option value="" disabled>{{ t.groups.selectPayer }}</option>
                  <option v-for="m in activeMembers" :key="m.id" :value="m.id">
                    {{ m.displayName }}{{ m.memberType === 'GUEST' ? ` (${t.groups.guestBadge})` : '' }}
                  </option>
                </select>
              </UFormField>

              <UFormField :label="t.groups.expenseDate" required>
                <UInput v-model="expenseForm.expenseDate" type="date" class="w-full" required />
              </UFormField>

              <UFormField :label="t.groups.categoryOptional">
                <UInput v-model="expenseForm.categoryName" placeholder="e.g. Food, Hotel, Transport" class="w-full" />
              </UFormField>

              <UFormField :label="t.groups.splitType" required>
                <select v-model="expenseForm.splitType" class="w-full h-9 rounded-md border border-slate-300 bg-white px-3 text-sm">
                  <option value="EQUAL">{{ t.groups.equal }}</option>
                  <option value="CUSTOM">{{ t.groups.custom }}</option>
                  <option value="PERCENTAGE">{{ t.groups.percentage }}</option>
                </select>
              </UFormField>
            </div>

            <!-- Participants & Live Split Allocations -->
            <div class="border-t border-slate-100 pt-4 space-y-3">
              <div class="flex flex-wrap items-center justify-between gap-2">
                <span class="text-xs font-semibold uppercase tracking-wider text-slate-500">{{ t.groups.participants }}</span>
                <div class="flex items-center gap-2 text-xs">
                  <span v-if="expenseForm.splitType === 'EQUAL' && selectedParticipantCount > 0" class="text-emerald-700 font-semibold">
                    ≈ {{ group.currencySymbol }}{{ equalPreview }} / {{ t.groups.perPerson }} ({{ selectedParticipantCount }})
                  </span>
                  <span
                    v-else-if="expenseForm.splitType === 'CUSTOM'"
                    class="font-semibold"
                    :class="Math.abs(customSum - Number(expenseForm.amount || 0)) < 0.005 ? 'text-emerald-700' : 'text-rose-600'"
                  >
                    Sum: {{ group.currencySymbol }}{{ customSum.toFixed(2) }} / {{ group.currencySymbol }}{{ Number(expenseForm.amount || 0).toFixed(2) }}
                  </span>
                  <span
                    v-else-if="expenseForm.splitType === 'PERCENTAGE'"
                    class="font-semibold"
                    :class="Math.abs(percentageSum - 100) < 0.01 ? 'text-emerald-700' : 'text-rose-600'"
                  >
                    Total: {{ percentageSum.toFixed(2) }}% / 100%
                  </span>
                </div>
              </div>

              <div class="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
                <div
                  v-for="row in expenseForm.participants"
                  :key="row.memberId"
                  class="flex items-center justify-between gap-3 p-2.5 rounded-lg border transition-colors"
                  :class="row.included ? 'bg-emerald-50/40 border-emerald-200' : 'bg-slate-50 border-slate-200 opacity-70'"
                >
                  <label class="flex items-center gap-2 text-sm text-slate-800 cursor-pointer min-w-0 flex-1">
                    <input v-model="row.included" type="checkbox" class="rounded border-slate-300">
                    <span class="truncate font-medium">{{ row.displayName }}</span>
                    <UBadge v-if="row.memberType === 'GUEST'" size="xs" color="neutral" variant="subtle">{{ t.groups.guestBadge }}</UBadge>
                  </label>
                  <div v-if="row.included && expenseForm.splitType === 'CUSTOM'" class="w-28 shrink-0">
                    <UInput v-model="row.amount" type="number" step="0.01" min="0" size="xs" placeholder="0.00" />
                  </div>
                  <div v-else-if="row.included && expenseForm.splitType === 'PERCENTAGE'" class="w-24 shrink-0 flex items-center gap-1">
                    <UInput v-model="row.percentage" type="number" step="0.01" min="0" max="100" size="xs" placeholder="0" />
                    <span class="text-xs text-slate-500">%</span>
                  </div>
                </div>
              </div>
            </div>

            <UFormField :label="t.groups.notesOptional">
              <UInput v-model="expenseForm.notes" placeholder="Optional receipt note or details" class="w-full" />
            </UFormField>

            <div class="flex justify-end gap-2">
              <UButton type="button" color="neutral" variant="ghost" @click="closeExpenseForm">{{ t.accounts.cancel }}</UButton>
              <UButton type="submit" color="primary" :loading="saving">
                {{ editingExpenseId ? t.groups.saveChangesBtn : t.groups.saveExpenseBtn }}
              </UButton>
            </div>
          </form>
        </div>

        <!-- Expenses List -->
        <div v-if="group.expenses.length === 0" class="bg-white border border-dashed border-slate-300 rounded-xl p-10 text-center text-sm text-slate-500">
          {{ t.groups.noExpensesYet }}
        </div>

        <div v-else class="space-y-3">
          <div
            v-for="exp in group.expenses"
            :key="exp.id"
            class="bg-white border border-slate-200 rounded-xl p-4 sm:p-5 shadow-xs space-y-3"
            :class="{ 'opacity-60 bg-slate-50': exp.status === 'CANCELLED' }"
          >
            <div class="flex flex-wrap items-start justify-between gap-2">
              <div class="min-w-0">
                <div class="flex flex-wrap items-center gap-2">
                  <span class="font-semibold text-slate-900" :class="{ 'line-through': exp.status === 'CANCELLED' }">
                    {{ exp.description }}
                  </span>
                  <UBadge size="xs" variant="subtle" :color="exp.status === 'CANCELLED' ? 'error' : 'neutral'">
                    {{ exp.status === 'CANCELLED' ? 'CANCELLED' : exp.splitType }}
                  </UBadge>
                  <UBadge v-if="exp.categoryName" size="xs" color="info" variant="subtle">{{ exp.categoryName }}</UBadge>
                </div>
                <div class="text-xs text-slate-500 mt-0.5">
                  {{ exp.expenseDate }} · {{ t.groups.paidBy }} <strong class="text-slate-700">{{ exp.paidByName }}</strong>
                </div>
                <p v-if="exp.notes" class="text-xs text-slate-500 mt-1">{{ exp.notes }}</p>
              </div>
              <div class="text-right shrink-0">
                <div class="text-lg font-bold text-slate-900">{{ exp.currencySymbol }}{{ exp.amount }}</div>
                <div v-if="exp.status === 'POSTED' && group.status === 'ACTIVE' && canEditExpense(exp)" class="flex justify-end gap-1 mt-1">
                  <UButton size="xs" color="neutral" variant="ghost" @click="startEditExpense(exp)">Edit</UButton>
                  <UButton size="xs" color="error" variant="ghost" @click="cancelExpense(exp)">Cancel</UButton>
                </div>
              </div>
            </div>

            <!-- Participant Split Chips -->
            <div class="flex flex-wrap gap-1.5 pt-2 border-t border-slate-100">
              <span
                v-for="sp in exp.splits"
                :key="sp.memberId"
                class="inline-flex items-center gap-1 px-2.5 py-1 rounded-full bg-slate-100 text-xs text-slate-700"
              >
                <span class="font-medium">{{ sp.memberName }}</span>
                <span class="text-slate-500">{{ exp.currencySymbol }}{{ sp.shareAmount }}</span>
                <span v-if="sp.percentage" class="text-[10px] text-slate-400">({{ sp.percentage }}%)</span>
              </span>
            </div>
          </div>
        </div>
      </div>

      <!-- ================================================================ -->
      <!-- TAB 2: BALANCES & SUGGESTED REPAYMENTS                           -->
      <!-- ================================================================ -->
      <div v-else-if="activeTab === 'balances'" class="space-y-6">
        <!-- Suggested Repayments (Greedy Algorithm) -->
        <div class="bg-white border border-slate-200 rounded-xl p-5 shadow-xs space-y-3">
          <div>
            <h2 class="text-base font-semibold text-slate-900">{{ t.groups.suggestionsTitle }}</h2>
            <p class="text-xs text-slate-500 mt-0.5">{{ t.groups.suggestionsSub }}</p>
          </div>

          <div v-if="group.suggestions.length === 0" class="p-4 rounded-lg bg-emerald-50 border border-emerald-200 text-emerald-800 text-sm font-medium">
            {{ t.groups.allSettled }}
          </div>

          <div v-else class="space-y-2.5">
            <div
              v-for="(sug, idx) in group.suggestions"
              :key="idx"
              class="p-3.5 rounded-lg bg-slate-50 border border-slate-200 flex flex-wrap items-center justify-between gap-3"
            >
              <div class="text-sm text-slate-800">
                <strong class="text-rose-700">{{ sug.fromMemberName }}</strong>
                <span class="mx-1.5 text-slate-500">{{ t.groups.pays }}</span>
                <strong class="text-emerald-700">{{ sug.toMemberName }}</strong>
                <span class="ml-2 font-bold text-slate-900">{{ sug.currencySymbol }}{{ sug.amount }}</span>
              </div>
              <UButton
                v-if="group.status === 'ACTIVE'"
                size="xs"
                color="primary"
                variant="soft"
                @click="openSettlementForm(sug)"
              >
                {{ t.groups.recordThisPayment }}
              </UButton>
            </div>
          </div>
        </div>

        <!-- Per-Member Balances (Mobile Cards + Desktop Table) -->
        <div class="bg-white border border-slate-200 rounded-xl overflow-hidden shadow-xs">
          <div class="px-5 py-4 border-b border-slate-100">
            <h2 class="text-base font-semibold text-slate-900">{{ t.groups.memberBalancesTitle }}</h2>
          </div>

          <!-- Mobile Cards -->
          <div class="md:hidden divide-y divide-slate-100">
            <div v-for="b in group.balances" :key="b.memberId" class="p-4 space-y-2">
              <div class="flex items-center justify-between gap-2">
                <div class="flex items-center gap-1.5 min-w-0">
                  <span class="font-semibold text-sm text-slate-900 truncate">{{ b.displayName }}</span>
                  <UBadge v-if="b.memberType === 'GUEST'" size="xs" color="neutral" variant="subtle">{{ t.groups.guestBadge }}</UBadge>
                </div>
                <span
                  class="font-bold text-sm"
                  :class="Number(b.netBalance) > 0 ? 'text-emerald-700' : Number(b.netBalance) < 0 ? 'text-rose-600' : 'text-slate-500'"
                >
                  {{ Number(b.netBalance) > 0 ? '+' : '' }}{{ group.currencySymbol }}{{ b.netBalance }}
                </span>
              </div>
              <div class="grid grid-cols-2 gap-1 text-xs text-slate-500">
                <div>{{ t.groups.colPaid }}: {{ group.currencySymbol }}{{ b.totalPaid }}</div>
                <div>{{ t.groups.colShare }}: {{ group.currencySymbol }}{{ b.totalShare }}</div>
                <div>{{ t.groups.colSent }}: {{ group.currencySymbol }}{{ b.confirmedSent }}</div>
                <div>{{ t.groups.colReceived }}: {{ group.currencySymbol }}{{ b.confirmedReceived }}</div>
              </div>
            </div>
          </div>

          <!-- Desktop Table -->
          <div class="hidden md:block overflow-x-auto">
            <table class="w-full text-sm">
              <thead class="bg-slate-50 border-b border-slate-200 text-xs font-semibold uppercase tracking-wider text-slate-500">
                <tr>
                  <th class="text-left px-4 py-3">{{ t.groups.colMember }}</th>
                  <th class="text-right px-4 py-3">{{ t.groups.colPaid }}</th>
                  <th class="text-right px-4 py-3">{{ t.groups.colShare }}</th>
                  <th class="text-right px-4 py-3">{{ t.groups.colSent }}</th>
                  <th class="text-right px-4 py-3">{{ t.groups.colReceived }}</th>
                  <th class="text-right px-4 py-3">{{ t.groups.colNet }}</th>
                </tr>
              </thead>
              <tbody class="divide-y divide-slate-100">
                <tr v-for="b in group.balances" :key="b.memberId">
                  <td class="px-4 py-3">
                    <div class="flex items-center gap-2">
                      <span class="font-semibold text-slate-900">{{ b.displayName }}</span>
                      <UBadge v-if="b.memberType === 'GUEST'" size="xs" color="neutral" variant="subtle">{{ t.groups.guestBadge }}</UBadge>
                      <UBadge v-if="b.status === 'REMOVED'" size="xs" color="neutral" variant="outline">Removed</UBadge>
                    </div>
                  </td>
                  <td class="px-4 py-3 text-right text-slate-700">{{ group.currencySymbol }}{{ b.totalPaid }}</td>
                  <td class="px-4 py-3 text-right text-slate-700">{{ group.currencySymbol }}{{ b.totalShare }}</td>
                  <td class="px-4 py-3 text-right text-slate-600">{{ group.currencySymbol }}{{ b.confirmedSent }}</td>
                  <td class="px-4 py-3 text-right text-slate-600">{{ group.currencySymbol }}{{ b.confirmedReceived }}</td>
                  <td
                    class="px-4 py-3 text-right font-bold"
                    :class="Number(b.netBalance) > 0 ? 'text-emerald-700' : Number(b.netBalance) < 0 ? 'text-rose-600' : 'text-slate-500'"
                  >
                    {{ Number(b.netBalance) > 0 ? '+' : '' }}{{ group.currencySymbol }}{{ b.netBalance }}
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
        </div>
      </div>

      <!-- ================================================================ -->
      <!-- TAB 3: MANUAL SETTLEMENTS & CONFIRMATIONS                        -->
      <!-- ================================================================ -->
      <div v-else-if="activeTab === 'settlements'" class="space-y-4">
        <div v-if="showSettlementForm" class="bg-white border border-emerald-200 rounded-xl p-5 sm:p-6 shadow-xs space-y-4">
          <div class="flex items-center justify-between">
            <h2 class="font-semibold text-slate-900">{{ t.groups.recordSettlementBtn }}</h2>
            <UButton size="xs" color="neutral" variant="ghost" @click="() => { showSettlementForm = false }">{{ t.accounts.cancel }}</UButton>
          </div>
          <form class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4" @submit.prevent="submitSettlement">
            <UFormField :label="t.groups.fromDebtor" required>
              <select v-model="settlementForm.fromMemberId" class="w-full h-9 rounded-md border border-slate-300 bg-white px-3 text-sm" required>
                <option value="" disabled>{{ t.groups.selectSender }}</option>
                <option v-for="m in group.members" :key="m.id" :value="m.id">
                  {{ m.displayName }}{{ m.memberType === 'GUEST' ? ` (${t.groups.guestBadge})` : '' }}
                </option>
              </select>
            </UFormField>

            <UFormField :label="t.groups.toCreditor" required>
              <select v-model="settlementForm.toMemberId" class="w-full h-9 rounded-md border border-slate-300 bg-white px-3 text-sm" required>
                <option value="" disabled>{{ t.groups.selectReceiver }}</option>
                <option v-for="m in group.members" :key="m.id" :value="m.id">
                  {{ m.displayName }}{{ m.memberType === 'GUEST' ? ` (${t.groups.guestBadge})` : '' }}
                </option>
              </select>
            </UFormField>

            <UFormField :label="`${t.transactions.amount} (${group.currencyCode})`" required>
              <UInput v-model="settlementForm.amount" type="number" step="0.01" min="0.01" class="w-full" required />
            </UFormField>

            <UFormField :label="t.groups.paymentDate" required>
              <UInput v-model="settlementForm.paymentDate" type="date" class="w-full" required />
            </UFormField>

            <UFormField :label="t.groups.paymentMethod">
              <select v-model="settlementForm.paymentMethod" class="w-full h-9 rounded-md border border-slate-300 bg-white px-3 text-sm">
                <option value="CASH">{{ t.groups.methodCash }}</option>
                <option value="BANK_TRANSFER">{{ t.groups.methodBank }}</option>
                <option value="EWALLET">{{ t.groups.methodEwallet }}</option>
                <option value="OTHER">{{ t.groups.methodOther }}</option>
              </select>
            </UFormField>

            <UFormField :label="t.groups.referenceOptional">
              <UInput v-model="settlementForm.referenceNumber" placeholder="e.g. ABA-98123" class="w-full" />
            </UFormField>

            <UFormField :label="t.groups.notesOptional" class="sm:col-span-2 lg:col-span-3">
              <UInput v-model="settlementForm.notes" placeholder="Optional repayment note" class="w-full" />
            </UFormField>

            <div class="sm:col-span-2 lg:col-span-3 flex justify-end gap-2">
              <UButton type="button" color="neutral" variant="ghost" @click="() => { showSettlementForm = false }">{{ t.accounts.cancel }}</UButton>
              <UButton type="submit" color="primary" :loading="saving">{{ t.groups.recordRepaymentBtn }}</UButton>
            </div>
          </form>
        </div>

        <div v-if="group.settlements.length === 0" class="bg-white border border-dashed border-slate-300 rounded-xl p-10 text-center text-sm text-slate-500">
          {{ t.groups.noSettlements }}
        </div>

        <div v-else class="space-y-3">
          <div
            v-for="s in group.settlements"
            :key="s.id"
            class="bg-white border border-slate-200 rounded-xl p-4 sm:p-5 shadow-xs flex flex-wrap items-start justify-between gap-3"
          >
            <div class="space-y-1 min-w-0">
              <div class="flex flex-wrap items-center gap-2 text-sm">
                <strong class="text-slate-900">{{ s.fromMemberName }}</strong>
                <span class="text-slate-400">→</span>
                <strong class="text-slate-900">{{ s.toMemberName }}</strong>
                <UBadge size="xs" variant="subtle" :color="settlementStatusColor(s.status)">
                  {{ s.status }}
                </UBadge>
              </div>
              <div class="text-xs text-slate-500">
                {{ s.paymentDate }}
                <span v-if="s.paymentMethod"> · {{ s.paymentMethod }}</span>
                <span v-if="s.referenceNumber"> · Ref: {{ s.referenceNumber }}</span>
              </div>
              <p v-if="s.notes" class="text-xs text-slate-500">{{ s.notes }}</p>
            </div>

            <div class="flex flex-col items-end gap-2 shrink-0">
              <div class="text-lg font-bold text-slate-900">{{ s.currencySymbol }}{{ s.amount }}</div>
              <div class="flex flex-wrap justify-end gap-1.5">
                <UButton v-if="s.canConfirm" size="xs" color="primary" @click="confirmSettlement(s)">
                  {{ t.groups.confirmBtn }}
                </UButton>
                <UButton v-if="s.canReject" size="xs" color="error" variant="soft" @click="rejectSettlement(s)">
                  {{ t.groups.rejectBtn }}
                </UButton>
                <UButton v-if="s.canCancel" size="xs" color="neutral" variant="outline" @click="cancelSettlement(s)">
                  {{ t.groups.cancelBtn }}
                </UButton>
              </div>
            </div>
          </div>
        </div>
      </div>

      <!-- ================================================================ -->
      <!-- TAB 4: MEMBERS, GUESTS & GROUP SETTINGS                          -->
      <!-- ================================================================ -->
      <div v-else class="space-y-6">
        <!-- Read-Only Guest View Link Card -->
        <div class="bg-white border border-emerald-200 rounded-xl p-5 shadow-xs space-y-3">
          <div class="flex flex-wrap items-start justify-between gap-3">
            <div>
              <h3 class="font-semibold text-sm text-slate-900">{{ t.groups.shareLinkTitle }}</h3>
              <p class="text-xs text-slate-500 mt-0.5">{{ t.groups.shareLinkSub }}</p>
            </div>
            <UButton
              v-if="!group.shareToken && isAdminOrOwner"
              size="xs"
              color="primary"
              :loading="savingShare"
              @click="enableShareLink"
            >
              {{ t.groups.enableShareBtn }}
            </UButton>
          </div>

          <div v-if="group.shareToken" class="space-y-2.5">
            <div class="flex flex-col sm:flex-row gap-2">
              <input
                :value="shareUrl"
                readonly
                class="flex-1 h-9 rounded-lg border border-slate-300 bg-slate-50 px-3 text-xs font-mono text-slate-800"
                @focus="($event.target as HTMLInputElement)?.select()"
              >
              <div class="flex flex-wrap gap-1.5 shrink-0">
                <UButton size="xs" color="primary" @click="copyShareUrl">{{ t.groups.copyShareBtn }}</UButton>
                <a :href="shareUrl" target="_blank" rel="noopener noreferrer">
                  <UButton size="xs" color="neutral" variant="outline">{{ t.groups.openPreviewBtn }}</UButton>
                </a>
                <UButton v-if="isAdminOrOwner" size="xs" color="neutral" variant="ghost" :loading="savingShare" @click="rotateShareLink">
                  {{ t.groups.rotateShareBtn }}
                </UButton>
                <UButton v-if="isAdminOrOwner" size="xs" color="error" variant="ghost" :loading="savingShare" @click="disableShareLink">
                  {{ t.groups.disableShareBtn }}
                </UButton>
              </div>
            </div>
          </div>
        </div>

        <!-- Owner / Admin Management Cards -->
        <div v-if="isAdminOrOwner && group.status === 'ACTIVE'" class="grid grid-cols-1 lg:grid-cols-2 gap-4">
          <!-- Invite Registered User -->
          <div class="bg-white border border-slate-200 rounded-xl p-5 shadow-xs space-y-3">
            <h3 class="font-semibold text-sm text-slate-900">{{ t.groups.inviteMemberTitle }}</h3>
            <form class="space-y-3" @submit.prevent="inviteMember">
              <UFormField :label="t.groups.userEmail" required>
                <UInput v-model="inviteForm.email" type="text" placeholder="friend" minlength="2" maxlength="255" class="w-full" required />
              </UFormField>
              <UFormField :label="t.groups.groupRole">
                <select v-model="inviteForm.role" class="w-full h-9 rounded-md border border-slate-300 bg-white px-3 text-sm">
                  <option value="MEMBER">MEMBER</option>
                  <option value="ADMIN">ADMIN</option>
                </select>
              </UFormField>
              <UButton type="submit" color="primary" size="sm" :loading="saving">{{ t.groups.sendInviteBtn }}</UButton>
            </form>
          </div>

          <!-- Add Guest -->
          <div class="bg-white border border-slate-200 rounded-xl p-5 shadow-xs space-y-3">
            <h3 class="font-semibold text-sm text-slate-900">{{ t.groups.addGuestTitle }}</h3>
            <form class="space-y-3" @submit.prevent="addGuest">
              <UFormField :label="t.groups.guestDisplayName" required>
                <UInput v-model="guestForm.displayName" placeholder="e.g. Dara" class="w-full" required />
              </UFormField>
              <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <UFormField :label="t.groups.guestEmailOptional">
                  <UInput v-model="guestForm.email" type="text" placeholder="dara" maxlength="255" class="w-full" />
                </UFormField>
                <UFormField :label="t.groups.guestPhoneOptional">
                  <UInput v-model="guestForm.phone" placeholder="+855 ..." class="w-full" />
                </UFormField>
              </div>
              <UButton type="submit" color="neutral" variant="outline" size="sm" :loading="saving">{{ t.groups.addGuestBtn }}</UButton>
            </form>
          </div>
        </div>

        <!-- Pending Invitations in this Group -->
        <div v-if="group.invitations.length > 0" class="bg-white border border-slate-200 rounded-xl p-5 shadow-xs space-y-3">
          <h3 class="font-semibold text-sm text-slate-900">{{ t.groups.pendingInvitesSection }}</h3>
          <div class="divide-y divide-slate-100">
            <div v-for="inv in group.invitations" :key="inv.id" class="py-2.5 flex items-center justify-between gap-2 text-sm">
              <div>
                <span class="font-medium text-slate-900">{{ inv.email }}</span>
                <UBadge size="xs" color="warning" variant="subtle" class="ml-2">{{ inv.role }}</UBadge>
              </div>
              <UButton v-if="isAdminOrOwner" size="xs" color="error" variant="ghost" @click="cancelInvitation(inv)">
                {{ t.groups.cancelBtn }}
              </UButton>
            </div>
          </div>
        </div>

        <!-- Members & Guests List -->
        <div class="bg-white border border-slate-200 rounded-xl divide-y divide-slate-100 shadow-xs">
          <div v-for="m in group.members" :key="m.id" class="p-4 flex flex-wrap items-center justify-between gap-3">
            <div class="min-w-0">
              <div class="flex flex-wrap items-center gap-2">
                <span class="font-semibold text-sm text-slate-900">{{ m.displayName }}</span>
                <UBadge size="xs" :color="m.memberType === 'GUEST' ? 'neutral' : 'info'" variant="subtle">
                  {{ m.memberType === 'GUEST' ? t.groups.guestBadge : m.role }}
                </UBadge>
                <UBadge v-if="m.status === 'REMOVED'" size="xs" color="error" variant="subtle">REMOVED</UBadge>
              </div>
              <div class="text-xs text-slate-500 mt-0.5">
                <span v-if="m.email">{{ m.email }}</span>
                <span v-if="m.phone"> · {{ m.phone }}</span>
                <span v-if="m.claimedAt"> · Claimed guest record</span>
              </div>
            </div>

            <div v-if="m.status === 'ACTIVE' && m.role !== 'OWNER'" class="flex items-center gap-1.5">
              <UButton
                v-if="group.myRole === 'OWNER' && m.memberType === 'REGISTERED'"
                size="xs"
                color="neutral"
                variant="outline"
                @click="toggleMemberRole(m)"
              >
                {{ m.role === 'ADMIN' ? 'Set Member' : 'Make Admin' }}
              </UButton>
              <UButton
                v-if="isAdminOrOwner && !(group.myRole === 'ADMIN' && m.role === 'ADMIN')"
                size="xs"
                color="error"
                variant="ghost"
                @click="removeMember(m)"
              >
                Remove
              </UButton>
            </div>
          </div>
        </div>

        <!-- Owner Archive / Reopen Control -->
        <div v-if="group.myRole === 'OWNER' && group.status === 'ACTIVE'" class="bg-white border border-rose-200 rounded-xl p-5 flex flex-wrap items-center justify-between gap-3">
          <div>
            <h3 class="font-semibold text-sm text-rose-700">{{ t.groups.archiveGroupBtn }}</h3>
            <p class="text-xs text-slate-500 mt-0.5">{{ t.feedback.confirmArchiveGroupMsg }}</p>
          </div>
          <UButton size="sm" color="error" variant="soft" @click="archiveGroup">
            {{ t.groups.archiveGroupBtn }}
          </UButton>
        </div>

        <div v-else-if="group.myRole === 'OWNER' && group.status === 'ARCHIVED'" class="bg-white border border-emerald-200 rounded-xl p-5 flex flex-wrap items-center justify-between gap-3">
          <div>
            <h3 class="font-semibold text-sm text-emerald-700">{{ t.groups.unarchiveGroupBtn }}</h3>
            <p class="text-xs text-slate-500 mt-0.5">{{ t.feedback.confirmUnarchiveGroupMsg }}</p>
          </div>
          <UButton size="sm" color="primary" variant="soft" @click="unarchiveGroup">
            {{ t.groups.unarchiveGroupBtn }}
          </UButton>
        </div>
      </div>
    </template>
  </div>
</template>

<script setup lang="ts">
import type {
  GroupDetailResponse,
  GroupExpenseItem,
  GroupInvitationItem,
  GroupMemberItem,
  GroupRole,
  GroupSettlementItem,
  PaymentMethod,
  SettlementStatus,
  SettlementSuggestionItem,
  SplitType,
} from '~/types/group'

definePageMeta({ middleware: 'auth' })

const route = useRoute()
const auth = useAuthStore()
const config = useRuntimeConfig()
const { t } = useI18n()
const { confirm } = useConfirm()
const snackbar = useSnackbar()
const today = new Date().toISOString().slice(0, 10)

const groupId = computed(() => String(route.params.id))
const group = ref<GroupDetailResponse | null>(null)
const loading = ref(true)
const saving = ref(false)
const errorMsg = ref('')

const activeTab = ref<'expenses' | 'balances' | 'settlements' | 'members'>('expenses')
const showExpenseForm = ref(false)
const editingExpenseId = ref<string | null>(null)
const showSettlementForm = ref(false)
const savingShare = ref(false)

const shareUrl = computed(() => {
  if (!group.value?.shareToken) return ''
  const origin = import.meta.client ? window.location.origin : ''
  return `${origin}/share/group/${group.value.shareToken}`
})

interface ParticipantRow {
  memberId: string
  displayName: string
  memberType: 'REGISTERED' | 'GUEST'
  included: boolean
  amount: string
  percentage: string
}

const expenseForm = reactive({
  description: '',
  amount: '',
  paidByMemberId: '',
  expenseDate: today,
  categoryName: '',
  notes: '',
  splitType: 'EQUAL' as SplitType,
  participants: [] as ParticipantRow[],
})

const settlementForm = reactive({
  fromMemberId: '',
  toMemberId: '',
  amount: '',
  paymentDate: today,
  paymentMethod: 'BANK_TRANSFER' as PaymentMethod,
  referenceNumber: '',
  notes: '',
})

const inviteForm = reactive({ email: '', role: 'MEMBER' as GroupRole })
const guestForm = reactive({ displayName: '', email: '', phone: '' })

const activeMembers = computed(() => (group.value?.members || []).filter(m => m.status === 'ACTIVE'))
const isAdminOrOwner = computed(() => group.value?.myRole === 'OWNER' || group.value?.myRole === 'ADMIN')
const myBalance = computed(() => group.value?.balances.find(b => b.memberId === group.value?.myMemberId) || null)
const pendingConfirmCount = computed(() =>
  (group.value?.settlements || []).filter(s => s.status === 'PENDING_CONFIRMATION' && s.canConfirm).length,
)

const tabs = computed(() => [
  { key: 'expenses' as const, label: t.value.groups.tabExpenses, badge: 0 },
  { key: 'balances' as const, label: t.value.groups.tabBalances, badge: 0 },
  { key: 'settlements' as const, label: t.value.groups.tabSettlements, badge: pendingConfirmCount.value },
  { key: 'members' as const, label: t.value.groups.tabMembers, badge: 0 },
])

const selectedParticipantCount = computed(() => expenseForm.participants.filter(p => p.included).length)
const equalPreview = computed(() => {
  const amt = Number(expenseForm.amount || 0)
  const n = selectedParticipantCount.value
  return n > 0 ? (amt / n).toFixed(2) : '0.00'
})
const customSum = computed(() =>
  expenseForm.participants.filter(p => p.included).reduce((s, p) => s + Number(p.amount || 0), 0),
)
const percentageSum = computed(() =>
  expenseForm.participants.filter(p => p.included).reduce((s, p) => s + Number(p.percentage || 0), 0),
)

function settlementStatusColor(status: SettlementStatus) {
  switch (status) {
    case 'CONFIRMED': return 'success'
    case 'PENDING_CONFIRMATION': return 'warning'
    case 'REJECTED': return 'error'
    default: return 'neutral'
  }
}

function canEditExpense(exp: GroupExpenseItem) {
  return isAdminOrOwner.value || exp.createdBy === auth.user?.id
}

function buildDefaultParticipants(): ParticipantRow[] {
  const n = activeMembers.value.length || 1
  const defaultPct = (100 / n).toFixed(2)
  return activeMembers.value.map(m => ({
    memberId: m.id,
    displayName: m.displayName,
    memberType: m.memberType,
    included: true,
    amount: '',
    percentage: defaultPct,
  }))
}

function openNewExpenseForm() {
  activeTab.value = 'expenses'
  editingExpenseId.value = null
  expenseForm.description = ''
  expenseForm.amount = ''
  expenseForm.paidByMemberId = group.value?.myMemberId || activeMembers.value[0]?.id || ''
  expenseForm.expenseDate = today
  expenseForm.categoryName = ''
  expenseForm.notes = ''
  expenseForm.splitType = 'EQUAL'
  expenseForm.participants = buildDefaultParticipants()
  showExpenseForm.value = true
}

function startEditExpense(exp: GroupExpenseItem) {
  activeTab.value = 'expenses'
  editingExpenseId.value = exp.id
  expenseForm.description = exp.description
  expenseForm.amount = exp.amount
  expenseForm.paidByMemberId = exp.paidByMemberId
  expenseForm.expenseDate = exp.expenseDate
  expenseForm.categoryName = exp.categoryName || ''
  expenseForm.notes = exp.notes || ''
  expenseForm.splitType = exp.splitType

  const splitMap = new Map(exp.splits.map(s => [s.memberId, s]))
  expenseForm.participants = activeMembers.value.map((m) => {
    const existing = splitMap.get(m.id)
    return {
      memberId: m.id,
      displayName: m.displayName,
      memberType: m.memberType,
      included: Boolean(existing),
      amount: existing ? existing.shareAmount : '',
      percentage: existing?.percentage || '',
    }
  })
  showExpenseForm.value = true
}

function closeExpenseForm() {
  showExpenseForm.value = false
  editingExpenseId.value = null
}

function openSettlementForm(suggestion?: SettlementSuggestionItem) {
  activeTab.value = 'settlements'
  settlementForm.fromMemberId = suggestion?.fromMemberId || group.value?.myMemberId || ''
  settlementForm.toMemberId = suggestion?.toMemberId || ''
  settlementForm.amount = suggestion?.amount || ''
  settlementForm.paymentDate = today
  settlementForm.referenceNumber = ''
  settlementForm.notes = ''
  showSettlementForm.value = true
}

async function loadGroup() {
  loading.value = true
  errorMsg.value = ''
  try {
    group.value = await auth.authedFetch<GroupDetailResponse>(`${config.public.apiBase}/groups/${groupId.value}`)
  } catch (err: any) {
    errorMsg.value = err?.data?.detail || 'Failed to load group details.'
  } finally {
    loading.value = false
  }
}

async function submitExpense() {
  const included = expenseForm.participants.filter(p => p.included)
  if (included.length === 0) {
    snackbar.error('Select at least one participant.')
    return
  }

  saving.value = true
  errorMsg.value = ''
  try {
    const payload = {
      paidByMemberId: expenseForm.paidByMemberId,
      description: expenseForm.description,
      amount: Number(expenseForm.amount),
      splitType: expenseForm.splitType,
      expenseDate: expenseForm.expenseDate,
      categoryName: expenseForm.categoryName || null,
      notes: expenseForm.notes || null,
      splits: included.map(p => ({
        memberId: p.memberId,
        amount: expenseForm.splitType === 'CUSTOM' ? Number(p.amount || 0) : null,
        percentage: expenseForm.splitType === 'PERCENTAGE' ? Number(p.percentage || 0) : null,
      })),
    }

    if (editingExpenseId.value) {
      group.value = await auth.authedFetch<GroupDetailResponse>(
        `${config.public.apiBase}/groups/${groupId.value}/expenses/${editingExpenseId.value}`,
        { method: 'PUT', body: payload },
      )
      snackbar.success(t.value.feedback.groupExpenseUpdated)
    } else {
      group.value = await auth.authedFetch<GroupDetailResponse>(
        `${config.public.apiBase}/groups/${groupId.value}/expenses`,
        { method: 'POST', body: payload },
      )
      snackbar.success(t.value.feedback.groupExpenseAdded)
    }
    closeExpenseForm()
  } catch (err: any) {
    const msg = err?.data?.detail || 'Failed to save shared expense.'
    errorMsg.value = msg
    snackbar.error(msg)
  } finally {
    saving.value = false
  }
}

async function cancelExpense(exp: GroupExpenseItem) {
  const ok = await confirm({
    title: t.value.feedback.confirmCancelExpenseTitle,
    message: `${exp.description} (${exp.currencySymbol}${exp.amount}) — ${t.value.feedback.confirmCancelExpenseMsg}`,
    confirmLabel: t.value.feedback.deleteBtn,
    tone: 'danger',
  })
  if (!ok) return
  try {
    group.value = await auth.authedFetch<GroupDetailResponse>(
      `${config.public.apiBase}/groups/${groupId.value}/expenses/${exp.id}/cancel`,
      { method: 'POST', body: { reason: 'Cancelled by member' } },
    )
    snackbar.success(t.value.feedback.groupExpenseCancelled, exp.description)
  } catch (err: any) {
    snackbar.error(err?.data?.detail || 'Failed to cancel expense.')
  }
}

async function submitSettlement() {
  saving.value = true
  errorMsg.value = ''
  try {
    group.value = await auth.authedFetch<GroupDetailResponse>(
      `${config.public.apiBase}/groups/${groupId.value}/settlements`,
      {
        method: 'POST',
        body: {
          fromMemberId: settlementForm.fromMemberId,
          toMemberId: settlementForm.toMemberId,
          amount: Number(settlementForm.amount),
          paymentDate: settlementForm.paymentDate,
          paymentMethod: settlementForm.paymentMethod,
          referenceNumber: settlementForm.referenceNumber || null,
          notes: settlementForm.notes || null,
        },
      },
    )
    showSettlementForm.value = false
    snackbar.success(t.value.feedback.settlementRecorded)
  } catch (err: any) {
    const msg = err?.data?.detail || 'Failed to record repayment.'
    errorMsg.value = msg
    snackbar.error(msg)
  } finally {
    saving.value = false
  }
}

async function confirmSettlement(s: GroupSettlementItem) {
  try {
    group.value = await auth.authedFetch<GroupDetailResponse>(
      `${config.public.apiBase}/groups/${groupId.value}/settlements/${s.id}/confirm`,
      { method: 'POST' },
    )
    snackbar.success(t.value.feedback.settlementConfirmed, `${s.currencySymbol}${s.amount}`)
  } catch (err: any) {
    snackbar.error(err?.data?.detail || 'Failed to confirm repayment.')
  }
}

async function rejectSettlement(s: GroupSettlementItem) {
  const ok = await confirm({
    title: t.value.feedback.confirmRejectSettlementTitle,
    message: `${s.fromMemberName} → ${s.toMemberName} (${s.currencySymbol}${s.amount}) — ${t.value.feedback.confirmRejectSettlementMsg}`,
    confirmLabel: t.value.groups.rejectBtn,
    tone: 'danger',
  })
  if (!ok) return
  try {
    group.value = await auth.authedFetch<GroupDetailResponse>(
      `${config.public.apiBase}/groups/${groupId.value}/settlements/${s.id}/reject`,
      { method: 'POST', body: { reason: 'Rejected by receiver' } },
    )
    snackbar.info(t.value.feedback.settlementRejected)
  } catch (err: any) {
    snackbar.error(err?.data?.detail || 'Failed to reject repayment.')
  }
}

async function cancelSettlement(s: GroupSettlementItem) {
  const ok = await confirm({
    title: t.value.feedback.confirmCancelSettlementTitle,
    message: `${s.fromMemberName} → ${s.toMemberName} (${s.currencySymbol}${s.amount}) — ${t.value.feedback.confirmCancelSettlementMsg}`,
    confirmLabel: t.value.groups.cancelBtn,
    tone: 'warning',
  })
  if (!ok) return
  try {
    group.value = await auth.authedFetch<GroupDetailResponse>(
      `${config.public.apiBase}/groups/${groupId.value}/settlements/${s.id}/cancel`,
      { method: 'POST', body: { reason: 'Cancelled' } },
    )
    snackbar.info(t.value.feedback.settlementCancelled)
  } catch (err: any) {
    snackbar.error(err?.data?.detail || 'Failed to cancel repayment.')
  }
}

async function inviteMember() {
  saving.value = true
  try {
    await auth.authedFetch(`${config.public.apiBase}/groups/${groupId.value}/invitations`, {
      method: 'POST',
      body: { email: inviteForm.email, role: inviteForm.role },
    })
    snackbar.success(t.value.feedback.inviteSent, inviteForm.email)
    inviteForm.email = ''
    await loadGroup()
  } catch (err: any) {
    snackbar.error(err?.data?.detail || 'Failed to send invitation.')
  } finally {
    saving.value = false
  }
}

async function cancelInvitation(inv: GroupInvitationItem) {
  try {
    await auth.authedFetch(`${config.public.apiBase}/groups/${groupId.value}/invitations/${inv.id}/cancel`, { method: 'POST' })
    snackbar.info(t.value.feedback.inviteCancelled, inv.email)
    await loadGroup()
  } catch (err: any) {
    snackbar.error(err?.data?.detail || 'Failed to cancel invitation.')
  }
}

async function addGuest() {
  saving.value = true
  try {
    await auth.authedFetch(`${config.public.apiBase}/groups/${groupId.value}/guests`, {
      method: 'POST',
      body: {
        displayName: guestForm.displayName,
        email: guestForm.email || null,
        phone: guestForm.phone || null,
      },
    })
    snackbar.success(t.value.feedback.guestAdded, guestForm.displayName)
    guestForm.displayName = ''
    guestForm.email = ''
    guestForm.phone = ''
    await loadGroup()
  } catch (err: any) {
    snackbar.error(err?.data?.detail || 'Failed to add guest.')
  } finally {
    saving.value = false
  }
}

async function toggleMemberRole(m: GroupMemberItem) {
  const nextRole: GroupRole = m.role === 'ADMIN' ? 'MEMBER' : 'ADMIN'
  try {
    await auth.authedFetch(`${config.public.apiBase}/groups/${groupId.value}/members/${m.id}/role`, {
      method: 'PATCH',
      body: { role: nextRole },
    })
    snackbar.success(t.value.feedback.memberRoleUpdated, `${m.displayName} → ${nextRole}`)
    await loadGroup()
  } catch (err: any) {
    snackbar.error(err?.data?.detail || 'Failed to update role.')
  }
}

async function removeMember(m: GroupMemberItem) {
  const ok = await confirm({
    title: t.value.feedback.confirmRemoveMemberTitle,
    message: `${m.displayName} — ${t.value.feedback.confirmRemoveMemberMsg}`,
    confirmLabel: t.value.feedback.deleteBtn,
    tone: 'danger',
  })
  if (!ok) return
  try {
    await auth.authedFetch(`${config.public.apiBase}/groups/${groupId.value}/members/${m.id}`, { method: 'DELETE' })
    snackbar.success(t.value.feedback.memberRemoved, m.displayName)
    await loadGroup()
  } catch (err: any) {
    snackbar.error(err?.data?.detail || 'Failed to remove member.')
  }
}

async function archiveGroup() {
  if (!group.value) return
  const ok = await confirm({
    title: t.value.feedback.confirmArchiveGroupTitle,
    message: `${group.value.name} — ${t.value.feedback.confirmArchiveGroupMsg}`,
    confirmLabel: t.value.feedback.archiveBtn,
    tone: 'warning',
  })
  if (!ok) return
  try {
    group.value = await auth.authedFetch<GroupDetailResponse>(
      `${config.public.apiBase}/groups/${groupId.value}/archive`,
      { method: 'POST' },
    )
    snackbar.success(t.value.feedback.groupArchived, group.value.name)
  } catch (err: any) {
    snackbar.error(err?.data?.detail || 'Failed to archive group.')
  }
}

async function unarchiveGroup() {
  if (!group.value) return
  const ok = await confirm({
    title: t.value.feedback.confirmUnarchiveGroupTitle,
    message: `${group.value.name} — ${t.value.feedback.confirmUnarchiveGroupMsg}`,
    confirmLabel: t.value.groups.unarchiveGroupBtn,
    tone: 'primary',
  })
  if (!ok) return
  try {
    group.value = await auth.authedFetch<GroupDetailResponse>(
      `${config.public.apiBase}/groups/${groupId.value}/unarchive`,
      { method: 'POST' },
    )
    snackbar.success(t.value.feedback.groupUnarchived, group.value.name)
  } catch (err: any) {
    snackbar.error(err?.data?.detail || 'Failed to reopen group.')
  }
}

async function enableShareLink() {
  savingShare.value = true
  try {
    group.value = await auth.authedFetch<GroupDetailResponse>(
      `${config.public.apiBase}/groups/${groupId.value}/share-link`,
      { method: 'POST' },
    )
    snackbar.success(t.value.feedback.shareLinkEnabled)
  } catch (err: any) {
    snackbar.error(err?.data?.detail || 'Failed to enable share link.')
  } finally {
    savingShare.value = false
  }
}

async function rotateShareLink() {
  const ok = await confirm({
    title: t.value.feedback.confirmRotateShareTitle,
    message: t.value.feedback.confirmRotateShareMsg,
    confirmLabel: t.value.groups.rotateShareBtn,
    tone: 'warning',
  })
  if (!ok) return
  await enableShareLink()
}

async function disableShareLink() {
  const ok = await confirm({
    title: t.value.feedback.confirmDisableShareTitle,
    message: t.value.feedback.confirmDisableShareMsg,
    confirmLabel: t.value.groups.disableShareBtn,
    tone: 'danger',
  })
  if (!ok) return
  savingShare.value = true
  try {
    group.value = await auth.authedFetch<GroupDetailResponse>(
      `${config.public.apiBase}/groups/${groupId.value}/share-link`,
      { method: 'DELETE' },
    )
    snackbar.info(t.value.feedback.shareLinkDisabled)
  } catch (err: any) {
    snackbar.error(err?.data?.detail || 'Failed to disable share link.')
  } finally {
    savingShare.value = false
  }
}

async function copyShareUrl() {
  if (!shareUrl.value) return
  try {
    await navigator.clipboard.writeText(shareUrl.value)
    snackbar.success(t.value.feedback.shareLinkCopied)
  } catch {
    snackbar.info(shareUrl.value)
  }
}

onMounted(loadGroup)
</script>
