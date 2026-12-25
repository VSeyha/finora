<template>
  <div class="min-h-screen bg-slate-50 text-slate-900">
    <!-- Clean Public Header -->
    <header class="sticky top-0 z-30 bg-white/95 backdrop-blur border-b border-slate-200 px-4 h-14 flex items-center justify-between gap-2">
      <div class="flex items-center gap-2.5 min-w-0">
        <div class="w-8 h-8 rounded-lg bg-emerald-600 flex items-center justify-center text-white font-bold text-base shrink-0">
          F
        </div>
        <div class="min-w-0">
          <div class="font-semibold text-sm text-slate-900 leading-tight truncate">{{ t.brand.name }}</div>
          <div class="text-[11px] text-emerald-700 font-medium truncate">{{ t.groups.publicReadOnlyBadge }}</div>
        </div>
      </div>

      <div class="flex items-center gap-1.5 shrink-0">
        <ThemeSwitcher />
        <LanguageSwitcher />
        <NuxtLink to="/auth/login">
          <UButton size="xs" color="neutral" variant="outline">{{ t.auth.signIn }}</UButton>
        </NuxtLink>
      </div>
    </header>

    <main class="max-w-4xl mx-auto px-4 py-6 sm:py-8 space-y-6">
      <PageSkeleton v-if="loading" variant="dashboard" />

      <div v-else-if="notFound" class="bg-white border border-slate-200 rounded-2xl p-8 text-center space-y-3 shadow-xs">
        <h1 class="text-xl font-bold text-slate-900">{{ t.groups.publicUnavailableTitle }}</h1>
        <p class="text-sm text-slate-500">{{ t.groups.publicUnavailableSub }}</p>
        <NuxtLink to="/auth/login" class="inline-block pt-1">
          <UButton color="primary" size="sm">{{ t.auth.signIn }}</UButton>
        </NuxtLink>
      </div>

      <template v-else-if="group">
        <!-- Group Title Banner -->
        <div class="bg-white border border-slate-200 rounded-2xl p-5 sm:p-6 shadow-xs space-y-2">
          <div class="flex flex-wrap items-center justify-between gap-2">
            <h1 class="text-2xl font-bold text-slate-900">{{ group.name }}</h1>
            <UBadge size="xs" :color="group.status === 'ARCHIVED' ? 'neutral' : 'success'" variant="subtle">
              {{ group.currencyCode }} · {{ group.status }}
            </UBadge>
          </div>
          <p v-if="group.description" class="text-sm text-slate-600">{{ group.description }}</p>
          <p v-if="group.startDate || group.endDate" class="text-xs text-slate-400">
            {{ group.startDate || '—' }} → {{ group.endDate || '—' }}
          </p>
        </div>

        <!-- KPI Strip -->
        <div class="grid grid-cols-2 sm:grid-cols-3 gap-3 sm:gap-4">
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
          <div class="bg-white border border-slate-200 rounded-xl p-4 shadow-xs space-y-1 col-span-2 sm:col-span-1">
            <div class="text-xs text-slate-500">{{ t.groups.tabMembers }}</div>
            <div class="text-xl sm:text-2xl font-bold text-slate-900">{{ group.activeMemberCount + group.guestCount }}</div>
            <div class="text-[11px] text-slate-400">
              {{ group.activeMemberCount }} {{ t.groups.membersWord }} · {{ group.guestCount }} {{ t.groups.guestsWord }}
            </div>
          </div>
        </div>

        <!-- Suggested Repayments -->
        <div class="bg-white border border-slate-200 rounded-xl p-5 shadow-xs space-y-3">
          <div>
            <h2 class="text-base font-semibold text-slate-900">{{ t.groups.suggestionsTitle }}</h2>
            <p class="text-xs text-slate-500 mt-0.5">{{ t.groups.suggestionsSub }}</p>
          </div>
          <div v-if="group.suggestions.length === 0" class="p-3.5 rounded-lg bg-emerald-50 border border-emerald-200 text-emerald-800 text-sm font-medium">
            {{ t.groups.allSettled }}
          </div>
          <div v-else class="space-y-2">
            <div
              v-for="(sug, idx) in group.suggestions"
              :key="idx"
              class="p-3.5 rounded-lg bg-slate-50 border border-slate-200 text-sm text-slate-800 flex flex-wrap items-center justify-between gap-2"
            >
              <div>
                <strong class="text-rose-700">{{ sug.fromMemberName }}</strong>
                <span class="mx-1.5 text-slate-500">{{ t.groups.pays }}</span>
                <strong class="text-emerald-700">{{ sug.toMemberName }}</strong>
              </div>
              <span class="font-bold text-slate-900">{{ sug.currencySymbol }}{{ sug.amount }}</span>
            </div>
          </div>
        </div>

        <!-- Member Balances -->
        <div class="bg-white border border-slate-200 rounded-xl overflow-hidden shadow-xs">
          <div class="px-5 py-4 border-b border-slate-100">
            <h2 class="text-base font-semibold text-slate-900">{{ t.groups.memberBalancesTitle }}</h2>
          </div>

          <!-- Mobile Cards -->
          <div class="md:hidden divide-y divide-slate-100">
            <div v-for="(b, idx) in group.balances" :key="idx" class="p-4 space-y-1.5">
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
                <tr v-for="(b, idx) in group.balances" :key="idx">
                  <td class="px-4 py-3">
                    <span class="font-semibold text-slate-900">{{ b.displayName }}</span>
                    <UBadge v-if="b.memberType === 'GUEST'" size="xs" color="neutral" variant="subtle" class="ml-2">{{ t.groups.guestBadge }}</UBadge>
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

        <!-- Shared Expenses -->
        <div class="space-y-3">
          <h2 class="text-base font-semibold text-slate-900 px-1">{{ t.groups.tabExpenses }}</h2>
          <div v-if="group.expenses.length === 0" class="bg-white border border-dashed border-slate-300 rounded-xl p-8 text-center text-sm text-slate-500">
            No shared expenses recorded yet.
          </div>
          <div
            v-for="(exp, idx) in group.expenses"
            :key="idx"
            class="bg-white border border-slate-200 rounded-xl p-4 sm:p-5 shadow-xs space-y-2.5"
            :class="{ 'opacity-60': exp.status === 'CANCELLED' }"
          >
            <div class="flex items-start justify-between gap-3">
              <div class="min-w-0">
                <div class="flex flex-wrap items-center gap-2">
                  <span class="font-semibold text-slate-900" :class="{ 'line-through': exp.status === 'CANCELLED' }">{{ exp.description }}</span>
                  <UBadge size="xs" variant="subtle" :color="exp.status === 'CANCELLED' ? 'error' : 'neutral'">
                    {{ exp.status === 'CANCELLED' ? 'CANCELLED' : exp.splitType }}
                  </UBadge>
                </div>
                <div class="text-xs text-slate-500 mt-0.5">
                  {{ exp.expenseDate }} · {{ t.groups.paidBy }} <strong class="text-slate-700">{{ exp.paidByName }}</strong>
                </div>
              </div>
              <div class="text-base sm:text-lg font-bold text-slate-900 shrink-0">{{ exp.currencySymbol }}{{ exp.amount }}</div>
            </div>
            <div class="flex flex-wrap gap-1.5 pt-2 border-t border-slate-100">
              <span
                v-for="(sp, sIdx) in exp.splits"
                :key="sIdx"
                class="inline-flex items-center gap-1 px-2.5 py-1 rounded-full bg-slate-100 text-xs text-slate-700"
              >
                <span class="font-medium">{{ sp.memberName }}</span>
                <span class="text-slate-500">{{ exp.currencySymbol }}{{ sp.shareAmount }}</span>
              </span>
            </div>
          </div>
        </div>

        <!-- Settlements -->
        <div v-if="group.settlements.length > 0" class="space-y-3">
          <h2 class="text-base font-semibold text-slate-900 px-1">{{ t.groups.settlementsTitle }}</h2>
          <div
            v-for="(s, idx) in group.settlements"
            :key="idx"
            class="bg-white border border-slate-200 rounded-xl p-4 shadow-xs flex flex-wrap items-center justify-between gap-2"
          >
            <div class="space-y-0.5">
              <div class="flex flex-wrap items-center gap-2 text-sm">
                <strong class="text-slate-900">{{ s.fromMemberName }}</strong>
                <span class="text-slate-400">→</span>
                <strong class="text-slate-900">{{ s.toMemberName }}</strong>
                <UBadge size="xs" variant="subtle" :color="s.status === 'CONFIRMED' ? 'success' : s.status === 'PENDING_CONFIRMATION' ? 'warning' : 'neutral'">
                  {{ s.status }}
                </UBadge>
              </div>
              <div class="text-xs text-slate-500">{{ s.paymentDate }}{{ s.paymentMethod ? ` · ${s.paymentMethod}` : '' }}</div>
            </div>
            <div class="font-bold text-slate-900">{{ s.currencySymbol }}{{ s.amount }}</div>
          </div>
        </div>
      </template>
    </main>
  </div>
</template>

<script setup lang="ts">
import type { PublicGroupShareResponse } from '~/types/group'

definePageMeta({ layout: false })

const route = useRoute()
const config = useRuntimeConfig()
const { t } = useI18n()

const loading = ref(true)
const notFound = ref(false)
const group = ref<PublicGroupShareResponse | null>(null)

async function loadPublicGroup() {
  loading.value = true
  notFound.value = false
  try {
    const token = encodeURIComponent(String(route.params.token || ''))
    group.value = await $fetch<PublicGroupShareResponse>(`${config.public.apiBase}/public/groups/${token}`)
  } catch {
    notFound.value = true
  } finally {
    loading.value = false
  }
}

onMounted(loadPublicGroup)
</script>
