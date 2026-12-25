<template>
  <div class="animate-pulse space-y-6" aria-busy="true" aria-label="Loading content">
    <!-- Dashboard Skeleton -->
    <template v-if="variant === 'dashboard'">
      <div class="grid grid-cols-2 lg:grid-cols-4 gap-3 sm:gap-4">
        <div v-for="i in 4" :key="i" class="bg-white border border-slate-200 rounded-xl p-3.5 sm:p-5 space-y-3">
          <div class="flex items-center justify-between gap-2">
            <div class="h-3.5 w-20 rounded bg-slate-200" />
            <div class="h-4 w-10 rounded-full bg-slate-100" />
          </div>
          <div class="h-7 w-28 rounded bg-slate-200" />
          <div class="h-3 w-3/4 rounded bg-slate-100" />
        </div>
      </div>

      <div class="grid grid-cols-1 lg:grid-cols-12 gap-4">
        <div class="lg:col-span-8 bg-white border border-slate-200 rounded-xl p-5 space-y-4">
          <div class="space-y-1.5">
            <div class="h-4 w-40 rounded bg-slate-200" />
            <div class="h-3 w-28 rounded bg-slate-100" />
          </div>
          <div class="h-[230px] flex items-end gap-3 pt-6 px-2">
            <div v-for="b in [55, 78, 62, 90, 70, 84]" :key="b" class="flex-1 rounded-t-md bg-slate-100" :style="{ height: `${b}%` }" />
          </div>
        </div>
        <div class="lg:col-span-4 bg-white border border-slate-200 rounded-xl p-5 space-y-4">
          <div class="h-4 w-36 rounded bg-slate-200" />
          <div class="h-[230px] flex items-center justify-center">
            <div class="w-40 h-40 rounded-full border-[18px] border-slate-100" />
          </div>
        </div>
      </div>

      <div class="grid grid-cols-1 lg:grid-cols-2 gap-4">
        <div v-for="c in 2" :key="c" class="bg-white border border-slate-200 rounded-xl p-6 space-y-4">
          <div class="flex justify-between">
            <div class="h-4 w-32 rounded bg-slate-200" />
            <div class="h-4 w-20 rounded bg-slate-100" />
          </div>
          <div v-for="r in 3" :key="r" class="space-y-2">
            <div class="flex justify-between">
              <div class="h-3 w-28 rounded bg-slate-200" />
              <div class="h-3 w-20 rounded bg-slate-100" />
            </div>
            <div class="h-2 w-full rounded-full bg-slate-100" />
          </div>
        </div>
      </div>

      <div class="bg-white border border-slate-200 rounded-xl p-6 space-y-4">
        <div class="h-4 w-40 rounded bg-slate-200" />
        <div class="divide-y divide-slate-100">
          <div v-for="r in 5" :key="r" class="py-3 flex items-center justify-between gap-3">
            <div class="space-y-1.5 flex-1">
              <div class="h-3.5 w-44 rounded bg-slate-200" />
              <div class="h-3 w-32 rounded bg-slate-100" />
            </div>
            <div class="h-4 w-16 rounded bg-slate-200" />
          </div>
        </div>
      </div>
    </template>

    <!-- Accounts Skeleton -->
    <template v-else-if="variant === 'accounts'">
      <div class="grid grid-cols-1 sm:grid-cols-3 gap-4">
        <div v-for="i in 3" :key="i" class="bg-white border border-slate-200 rounded-xl p-5 space-y-2.5">
          <div class="h-3.5 w-28 rounded bg-slate-200" />
          <div class="h-7 w-32 rounded bg-slate-200" />
          <div class="h-3 w-40 rounded bg-slate-100" />
        </div>
      </div>
      <div class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
        <div v-for="i in 6" :key="i" class="bg-white border border-slate-200 rounded-xl p-5 space-y-4">
          <div class="flex items-start justify-between">
            <div class="space-y-1.5">
              <div class="h-4 w-32 rounded bg-slate-200" />
              <div class="h-3 w-20 rounded bg-slate-100" />
            </div>
            <div class="h-5 w-14 rounded-full bg-slate-100" />
          </div>
          <div class="h-7 w-28 rounded bg-slate-200" />
          <div class="flex justify-end gap-2 pt-2 border-t border-slate-100">
            <div class="h-6 w-14 rounded bg-slate-100" />
            <div class="h-6 w-14 rounded bg-slate-100" />
          </div>
        </div>
      </div>
    </template>

    <!-- Transactions / Table Skeleton -->
    <template v-else-if="variant === 'table'">
      <div class="bg-white border border-slate-200 rounded-xl overflow-hidden">
        <div class="md:hidden divide-y divide-slate-100">
          <div v-for="i in 6" :key="i" class="p-4 space-y-2.5">
            <div class="flex items-start justify-between gap-3">
              <div class="space-y-1.5 flex-1">
                <div class="h-4 w-40 rounded bg-slate-200" />
                <div class="h-3 w-28 rounded bg-slate-100" />
              </div>
              <div class="h-4 w-16 rounded bg-slate-200" />
            </div>
            <div class="flex items-center justify-between pt-1">
              <div class="h-5 w-20 rounded-full bg-slate-100" />
              <div class="h-5 w-12 rounded bg-slate-100" />
            </div>
          </div>
        </div>
        <div class="hidden md:block p-4 space-y-3">
          <div class="grid grid-cols-6 gap-4 pb-2 border-b border-slate-100">
            <div v-for="c in 6" :key="c" class="h-3 rounded bg-slate-200" />
          </div>
          <div v-for="r in 7" :key="r" class="grid grid-cols-6 gap-4 py-2.5 border-b border-slate-50">
            <div class="h-3.5 w-20 rounded bg-slate-100" />
            <div class="h-3.5 w-32 rounded bg-slate-200" />
            <div class="h-3.5 w-24 rounded bg-slate-100" />
            <div class="h-3.5 w-24 rounded bg-slate-100" />
            <div class="h-5 w-16 rounded-full bg-slate-100" />
            <div class="h-3.5 w-16 rounded bg-slate-200 ml-auto" />
          </div>
        </div>
      </div>
    </template>

    <!-- Budgets / Savings Progress Cards Skeleton -->
    <template v-else-if="variant === 'cards'">
      <div class="grid grid-cols-1 lg:grid-cols-2 gap-4">
        <div v-for="i in 4" :key="i" class="bg-white border border-slate-200 rounded-xl p-5 space-y-4">
          <div class="flex items-start justify-between">
            <div class="space-y-1.5">
              <div class="h-4 w-36 rounded bg-slate-200" />
              <div class="h-3 w-28 rounded bg-slate-100" />
            </div>
            <div class="h-5 w-14 rounded-full bg-slate-100" />
          </div>
          <div class="space-y-2">
            <div class="flex justify-between">
              <div class="h-3.5 w-24 rounded bg-slate-200" />
              <div class="h-3.5 w-28 rounded bg-slate-100" />
            </div>
            <div class="h-2.5 w-full rounded-full bg-slate-100" />
          </div>
          <div class="flex justify-end pt-1">
            <div class="h-7 w-28 rounded-lg bg-slate-100" />
          </div>
        </div>
      </div>
    </template>

    <!-- Categories Grid Skeleton -->
    <template v-else-if="variant === 'categories'">
      <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3.5">
        <div v-for="i in 9" :key="i" class="bg-white border border-slate-200 rounded-xl p-4 flex items-center justify-between gap-3">
          <div class="flex items-center gap-3">
            <div class="w-4 h-4 rounded-full bg-slate-200 shrink-0" />
            <div class="space-y-1.5">
              <div class="h-3.5 w-28 rounded bg-slate-200" />
              <div class="h-3 w-20 rounded bg-slate-100" />
            </div>
          </div>
          <div class="h-6 w-14 rounded bg-slate-100" />
        </div>
      </div>
    </template>

    <!-- Reports Skeleton -->
    <template v-else-if="variant === 'reports'">
      <div class="grid grid-cols-1 sm:grid-cols-3 gap-4">
        <div v-for="i in 3" :key="i" class="bg-white border border-slate-200 rounded-xl p-5 space-y-2.5">
          <div class="h-3 w-24 rounded bg-slate-200" />
          <div class="h-7 w-32 rounded bg-slate-200" />
        </div>
      </div>
      <div class="bg-white border border-slate-200 rounded-xl p-6 space-y-4">
        <div class="h-4 w-40 rounded bg-slate-200" />
        <div class="h-[240px] flex items-end gap-4 pt-6 px-2">
          <div v-for="b in [45, 72, 60, 88, 66, 80]" :key="b" class="flex-1 rounded-t-md bg-slate-100" :style="{ height: `${b}%` }" />
        </div>
      </div>
      <div class="grid grid-cols-1 lg:grid-cols-2 gap-4">
        <div v-for="c in 2" :key="c" class="bg-white border border-slate-200 rounded-xl p-6 space-y-3">
          <div class="flex justify-between">
            <div class="h-4 w-36 rounded bg-slate-200" />
            <div class="h-4 w-20 rounded bg-slate-200" />
          </div>
          <div v-for="r in 4" :key="r" class="py-2 flex justify-between border-t border-slate-50">
            <div class="h-3.5 w-32 rounded bg-slate-100" />
            <div class="h-3.5 w-20 rounded bg-slate-200" />
          </div>
        </div>
      </div>
    </template>

    <!-- Settings Skeleton -->
    <template v-else-if="variant === 'settings'">
      <div class="bg-white border border-slate-200 rounded-xl p-6 space-y-5">
        <div class="h-4 w-40 rounded bg-slate-200" />
        <div class="grid grid-cols-1 sm:grid-cols-2 gap-4">
          <div v-for="i in 5" :key="i" class="space-y-2">
            <div class="h-3 w-24 rounded bg-slate-200" />
            <div class="h-9 w-full rounded-md bg-slate-100" />
          </div>
        </div>
        <div class="flex justify-end">
          <div class="h-9 w-32 rounded-lg bg-slate-200" />
        </div>
      </div>
      <div class="bg-white border border-slate-200 rounded-xl p-6 flex items-center justify-between gap-4">
        <div class="space-y-2 flex-1">
          <div class="h-4 w-36 rounded bg-slate-200" />
          <div class="h-3 w-3/4 rounded bg-slate-100" />
        </div>
        <div class="h-9 w-36 rounded-lg bg-slate-100 shrink-0" />
      </div>
    </template>

    <!-- Admin Users Skeleton -->
    <template v-else-if="variant === 'admin'">
      <div class="grid grid-cols-2 lg:grid-cols-4 gap-3 sm:gap-4">
        <div v-for="i in 4" :key="i" class="bg-white border border-slate-200 rounded-xl p-4 space-y-2">
          <div class="h-3 w-20 rounded bg-slate-200" />
          <div class="h-7 w-14 rounded bg-slate-200" />
        </div>
      </div>
      <div class="bg-white border border-slate-200 rounded-xl divide-y divide-slate-100">
        <div v-for="i in 5" :key="i" class="p-4 flex items-center justify-between gap-4">
          <div class="space-y-1.5 flex-1">
            <div class="h-4 w-36 rounded bg-slate-200" />
            <div class="h-3 w-48 rounded bg-slate-100" />
          </div>
          <div class="flex items-center gap-2">
            <div class="h-5 w-14 rounded-full bg-slate-100" />
            <div class="h-7 w-20 rounded-lg bg-slate-100" />
          </div>
        </div>
      </div>
    </template>

    <!-- Generic List Skeleton (Recurring, Notifications) -->
    <template v-else>
      <div class="space-y-3">
        <div v-for="i in 4" :key="i" class="bg-white border border-slate-200 rounded-xl p-5 space-y-3">
          <div class="flex items-start justify-between gap-3">
            <div class="space-y-2 flex-1">
              <div class="h-4 w-44 rounded bg-slate-200" />
              <div class="h-3 w-3/4 rounded bg-slate-100" />
            </div>
            <div class="h-5 w-20 rounded bg-slate-200 shrink-0" />
          </div>
        </div>
      </div>
    </template>
  </div>
</template>

<script setup lang="ts">
defineProps<{
  variant?: 'dashboard' | 'accounts' | 'table' | 'cards' | 'categories' | 'list' | 'reports' | 'settings' | 'admin'
}>()
</script>
