<template>
  <div class="min-h-screen flex flex-col lg:flex-row bg-slate-50 text-slate-900">
    <!-- Desktop Sidebar (lg and up) -->
    <aside class="hidden lg:flex w-64 bg-white border-r border-slate-200 flex-col justify-between p-4 shrink-0 sticky top-0 h-screen">
      <div class="space-y-5 overflow-y-auto">
        <div class="flex items-center justify-between gap-2 px-1">
          <NuxtLink to="/" class="flex items-center gap-2.5 min-w-0">
            <div class="w-9 h-9 rounded-lg bg-emerald-600 flex items-center justify-center text-white font-bold text-lg shrink-0">
              F
            </div>
            <div class="min-w-0">
              <div class="font-semibold text-slate-900 leading-tight">{{ t.brand.name }}</div>
              <div class="text-xs text-slate-500 truncate">{{ t.brand.subtitle }}</div>
            </div>
          </NuxtLink>
          <LanguageSwitcher class="shrink-0" />
        </div>

        <nav class="space-y-1">
          <p class="px-3 pb-1 text-[11px] font-semibold tracking-wider text-slate-400 uppercase">{{ t.nav.overview }}</p>
          <NuxtLink
            v-for="item in navItems"
            :key="item.to"
            :to="item.to"
            class="flex items-center gap-2.5 px-3 py-2.5 rounded-lg text-sm font-medium transition-colors"
            :class="route.path === item.to
              ? 'bg-emerald-50 text-emerald-700 font-semibold'
              : 'text-slate-600 hover:bg-slate-100'"
          >
            <span>{{ item.label }}</span>
          </NuxtLink>
        </nav>
      </div>

      <div class="space-y-2 border-t border-slate-100 pt-4">
        <div v-if="auth.user" class="flex items-center justify-between gap-2 p-2.5 rounded-lg bg-slate-50 border border-slate-200">
          <div class="min-w-0">
            <div class="text-sm font-semibold text-slate-900 truncate">{{ auth.user.fullName }}</div>
            <div class="text-xs text-slate-500">{{ t.nav.base }}: {{ auth.user.baseCurrencyCode }}</div>
          </div>
          <UButton size="xs" color="neutral" variant="ghost" @click="onLogout">
            {{ t.nav.logout }}
          </UButton>
        </div>
      </div>
    </aside>

    <!-- Mobile / Tablet Sticky Top Bar (< lg) -->
    <header class="lg:hidden sticky top-0 z-30 bg-white/95 backdrop-blur border-b border-slate-200 px-3 sm:px-4 h-14 flex items-center justify-between gap-2">
      <div class="flex items-center gap-2 min-w-0">
        <button
          type="button"
          aria-label="Open navigation menu"
          class="w-10 h-10 -ml-1.5 rounded-lg flex items-center justify-center text-slate-700 hover:bg-slate-100 active:bg-slate-200 shrink-0"
          @click="drawerOpen = true"
        >
          <svg class="w-5 h-5" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24">
            <path stroke-linecap="round" stroke-linejoin="round" d="M4 6h16M4 12h16M4 18h16" />
          </svg>
        </button>
        <NuxtLink to="/" class="flex items-center gap-2 min-w-0">
          <div class="w-7 h-7 rounded-md bg-emerald-600 flex items-center justify-center text-white font-bold text-sm shrink-0">
            F
          </div>
          <span class="font-semibold text-sm sm:text-base text-slate-900 truncate">{{ currentPageTitle }}</span>
        </NuxtLink>
      </div>

      <div class="flex items-center gap-1.5 shrink-0">
        <LanguageSwitcher />
        <NuxtLink to="/transactions">
          <UButton size="xs" color="primary">{{ t.nav.addShort }}</UButton>
        </NuxtLink>
      </div>
    </header>

    <!-- Mobile Slide-Over Navigation Drawer -->
    <div v-if="drawerOpen" class="lg:hidden fixed inset-0 z-50 flex">
      <div class="fixed inset-0 bg-slate-900/40 backdrop-blur-[1px]" @click="drawerOpen = false" />
      <aside class="relative w-72 max-w-[85vw] bg-white h-full shadow-xl flex flex-col justify-between p-4 z-10">
        <div class="space-y-4 overflow-y-auto">
          <div class="flex items-center justify-between px-1">
            <div class="flex items-center gap-2.5">
              <div class="w-8 h-8 rounded-lg bg-emerald-600 flex items-center justify-center text-white font-bold">
                F
              </div>
              <div>
                <div class="font-semibold text-slate-900 leading-tight">{{ t.brand.name }}</div>
                <div class="text-xs text-slate-500">{{ t.brand.subtitle }}</div>
              </div>
            </div>
            <button
              type="button"
              aria-label="Close navigation menu"
              class="w-9 h-9 rounded-lg flex items-center justify-center text-slate-500 hover:bg-slate-100"
              @click="drawerOpen = false"
            >
              <svg class="w-5 h-5" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24">
                <path stroke-linecap="round" stroke-linejoin="round" d="M6 18L18 6M6 6l12 12" />
              </svg>
            </button>
          </div>

          <nav class="space-y-1">
            <NuxtLink
              v-for="item in navItems"
              :key="item.to"
              :to="item.to"
              class="flex items-center gap-3 px-3 py-2.5 rounded-lg text-sm font-medium transition-colors"
              :class="route.path === item.to
                ? 'bg-emerald-50 text-emerald-700 font-semibold'
                : 'text-slate-700 hover:bg-slate-100'"
              @click="drawerOpen = false"
            >
              <span>{{ item.label }}</span>
            </NuxtLink>
          </nav>
        </div>

        <div v-if="auth.user" class="border-t border-slate-100 pt-3 flex items-center justify-between gap-2">
          <div class="min-w-0">
            <div class="text-sm font-semibold text-slate-900 truncate">{{ auth.user.fullName }}</div>
            <div class="text-xs text-slate-500">{{ t.nav.base }}: {{ auth.user.baseCurrencyCode }}</div>
          </div>
          <UButton size="xs" color="neutral" variant="outline" @click="onLogout">
            {{ t.nav.logout }}
          </UButton>
        </div>
      </aside>
    </div>

    <!-- Main Content Area -->
    <main class="flex-1 min-w-0 px-4 py-5 sm:p-6 lg:p-7 pb-24 lg:pb-8">
      <slot />
    </main>

    <!-- Mobile Sticky Bottom Tab Bar (< lg) -->
    <nav
      aria-label="Mobile quick navigation"
      class="lg:hidden fixed bottom-0 inset-x-0 z-30 bg-white/95 backdrop-blur border-t border-slate-200 px-2 pt-1.5 pb-safe"
    >
      <div class="grid grid-cols-5 gap-1">
        <NuxtLink
          to="/"
          class="flex flex-col items-center justify-center gap-1 py-1.5 rounded-lg text-[10px] font-medium transition-colors min-h-[48px]"
          :class="route.path === '/' ? 'text-emerald-700 font-semibold bg-emerald-50/70' : 'text-slate-500'"
        >
          <svg class="w-4 h-4" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24">
            <rect x="3" y="3" width="7" height="9" rx="1.5" /><rect x="14" y="3" width="7" height="5" rx="1.5" /><rect x="14" y="12" width="7" height="9" rx="1.5" /><rect x="3" y="16" width="7" height="5" rx="1.5" />
          </svg>
          <span class="leading-none truncate max-w-full">{{ t.nav.homeShort }}</span>
        </NuxtLink>

        <NuxtLink
          to="/accounts"
          class="flex flex-col items-center justify-center gap-1 py-1.5 rounded-lg text-[10px] font-medium transition-colors min-h-[48px]"
          :class="route.path === '/accounts' ? 'text-emerald-700 font-semibold bg-emerald-50/70' : 'text-slate-500'"
        >
          <svg class="w-4 h-4" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24">
            <rect x="2" y="5" width="20" height="14" rx="2.5" /><path d="M2 10h20" />
          </svg>
          <span class="leading-none truncate max-w-full">{{ t.nav.accounts }}</span>
        </NuxtLink>

        <NuxtLink
          to="/transactions"
          class="flex flex-col items-center justify-center gap-1 py-1.5 rounded-lg text-[10px] font-medium transition-colors min-h-[48px]"
          :class="route.path === '/transactions' ? 'text-emerald-700 font-semibold bg-emerald-50/70' : 'text-slate-500'"
        >
          <svg class="w-4 h-4" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24">
            <path stroke-linecap="round" stroke-linejoin="round" d="M7 16V4m0 0L3 8m4-4l4 4M17 8v12m0 0l4-4m-4 4l-4-4" />
          </svg>
          <span class="leading-none truncate max-w-full">{{ t.nav.ledgerShort }}</span>
        </NuxtLink>

        <NuxtLink
          to="/budgets"
          class="flex flex-col items-center justify-center gap-1 py-1.5 rounded-lg text-[10px] font-medium transition-colors min-h-[48px]"
          :class="route.path === '/budgets' ? 'text-emerald-700 font-semibold bg-emerald-50/70' : 'text-slate-500'"
        >
          <svg class="w-4 h-4" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24">
            <path stroke-linecap="round" d="M21.21 15.89A10 10 0 1 1 8 2.83" /><path stroke-linejoin="round" d="M22 12A10 10 0 0 0 12 2v10z" />
          </svg>
          <span class="leading-none truncate max-w-full">{{ t.nav.budgets }}</span>
        </NuxtLink>

        <button
          type="button"
          class="flex flex-col items-center justify-center gap-1 py-1.5 rounded-lg text-[10px] font-medium text-slate-500 min-h-[48px]"
          @click="drawerOpen = true"
        >
          <svg class="w-4 h-4" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24">
            <path stroke-linecap="round" stroke-linejoin="round" d="M4 6h16M4 12h16M4 18h16" />
          </svg>
          <span class="leading-none">{{ t.nav.moreShort }}</span>
        </button>
      </div>
    </nav>
  </div>
</template>

<script setup lang="ts">
const route = useRoute()
const auth = useAuthStore()
const { t } = useI18n()
const drawerOpen = ref(false)

const navItems = computed(() => {
  const base = [
    { label: t.value.nav.dashboard, to: '/' },
    { label: t.value.nav.accounts, to: '/accounts' },
    { label: t.value.nav.transactions, to: '/transactions' },
    { label: t.value.nav.budgets, to: '/budgets' },
    { label: t.value.nav.savings, to: '/savings' },
    { label: t.value.nav.recurring, to: '/recurring' },
    { label: t.value.nav.reports, to: '/reports' },
    { label: t.value.nav.loanCalculator, to: '/loan-calculator' },
    { label: t.value.nav.categories, to: '/categories' },
    { label: t.value.nav.notifications, to: '/notifications' },
    { label: t.value.nav.settings, to: '/settings' },
  ]
  if (auth.user?.role === 'ADMIN') {
    base.push({ label: t.value.nav.adminUsers, to: '/admin/users' })
  }
  return base
})

const currentPageTitle = computed(() => {
  const match = navItems.value.find(i => i.to === route.path)
  return match ? match.label : t.value.brand.name
})

watch(() => route.path, () => {
  drawerOpen.value = false
})

async function onLogout() {
  drawerOpen.value = false
  await auth.logout()
  await navigateTo('/auth/login')
}
</script>
