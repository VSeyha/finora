<template>
  <div class="space-y-6">
    <div class="flex flex-wrap items-center justify-between gap-4">
      <div>
        <h1 class="text-2xl font-bold text-slate-900">Financial Overview</h1>
        <p class="text-sm text-slate-500">
          Welcome back, {{ auth.user?.fullName || 'Finora User' }} · Base currency: {{ auth.user?.baseCurrencyCode || 'USD' }}
        </p>
      </div>
      <div class="flex items-center gap-2.5">
        <UBadge color="success" variant="subtle">Phase 1 Ready</UBadge>
        <NuxtLink to="/settings">
          <UButton color="neutral" variant="outline" size="sm">Preferences</UButton>
        </NuxtLink>
      </div>
    </div>

    <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
      <div v-for="card in kpis" :key="card.label" class="bg-white border border-slate-200 rounded-xl p-5 shadow-xs space-y-2">
        <div class="flex items-center justify-between">
          <span class="text-sm font-medium text-slate-600">{{ card.label }}</span>
          <span class="text-xs font-semibold px-2 py-0.5 rounded-full bg-emerald-50 text-emerald-700">{{ card.badge }}</span>
        </div>
        <div class="text-2xl font-bold text-slate-900">{{ card.value }}</div>
        <p class="text-xs text-slate-500">{{ card.sub }}</p>
      </div>
    </div>

    <div class="bg-white border border-slate-200 rounded-xl p-6">
      <h2 class="text-base font-semibold text-slate-900">Next Up — Phase 2: Accounts & Categories</h2>
      <p class="text-sm text-slate-500 mt-1">
        Your authentication, Flyway PostgreSQL schema, and default category seeding are live. Once Phase 2 is wired,
        your Cash, Bank, E-Wallet, and Credit Card balances will populate this dashboard automatically.
      </p>
    </div>
  </div>
</template>

<script setup lang="ts">
definePageMeta({ middleware: 'auth' })

const auth = useAuthStore()

const kpis = [
  { label: 'Net Worth', value: '$0.00', badge: 'Ready', sub: 'Assets $0.00 · Debt $0.00' },
  { label: 'Monthly Income', value: '$0.00', badge: '0 tx', sub: 'No income recorded yet' },
  { label: 'Monthly Expenses', value: '$0.00', badge: '0 tx', sub: '10 default categories seeded' },
  { label: 'Net Cash Flow', value: '$0.00', badge: '0% saved', sub: 'Transfers excluded from P&L' },
]
</script>
