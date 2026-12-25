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

      <ClientOnly>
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
      </ClientOnly>
    </aside>

    <!-- Mobile / Tablet Sticky Top Bar (< lg) -->
    <header class="lg:hidden sticky top-0 z-40 bg-white/95 backdrop-blur border-b border-slate-200 px-3 sm:px-4 h-14 flex items-center justify-between gap-2">
      <div class="flex items-center gap-2 min-w-0">
        <button
          type="button"
          aria-label="Open navigation menu"
          :aria-expanded="drawerOpen"
          class="w-10 h-10 -ml-1.5 rounded-lg flex items-center justify-center text-slate-700 hover:bg-slate-100 active:bg-slate-200 shrink-0 cursor-pointer touch-manipulation select-none"
          @click="openDrawer"
        >
          <svg class="w-5 h-5 pointer-events-none" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24">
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

    <!-- Mobile Slide-Over Navigation Drawer (Teleported above all stacking contexts) -->
    <ClientOnly>
      <Teleport to="body">
        <div
          v-if="drawerOpen"
          role="dialog"
          aria-modal="true"
          aria-label="Navigation menu"
          class="fixed inset-0 z-[100] flex"
        >
          <div
            class="fixed inset-0 bg-slate-900/45 backdrop-blur-[1px]"
            @click="closeDrawer"
          />
          <aside class="relative w-72 max-w-[85vw] bg-white h-dvh shadow-2xl flex flex-col justify-between p-4 z-10 overflow-hidden">
            <div class="space-y-4 overflow-y-auto flex-1 pr-1">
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
                  class="w-9 h-9 rounded-lg flex items-center justify-center text-slate-500 hover:bg-slate-100 active:bg-slate-200 cursor-pointer touch-manipulation"
                  @click="closeDrawer"
                >
                  <svg class="w-5 h-5 pointer-events-none" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24">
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
                    : 'text-slate-700 hover:bg-slate-100 active:bg-slate-200'"
                  @click="closeDrawer"
                >
                  <span>{{ item.label }}</span>
                </NuxtLink>
              </nav>
            </div>

            <div v-if="auth.user" class="border-t border-slate-100 pt-3 pb-safe flex items-center justify-between gap-2 shrink-0">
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
      </Teleport>
    </ClientOnly>

    <!-- Main Content Area -->
    <main class="flex-1 min-w-0 px-4 py-5 sm:p-6 lg:p-7 pb-24 lg:pb-8">
      <slot />
    </main>

    <!-- Mobile Sticky Bottom Tab Bar (< lg) -->
    <nav
      aria-label="Mobile quick navigation"
      class="lg:hidden fixed bottom-0 inset-x-0 z-40 bg-white/95 backdrop-blur border-t border-slate-200 px-2 pt-1.5 pb-safe"
    >
      <div class="grid grid-cols-5 gap-1">
        <NuxtLink
          to="/"
          class="flex flex-col items-center justify-center gap-1 py-1.5 rounded-lg text-[10px] font-medium transition-colors min-h-[48px] touch-manipulation"
          :class="route.path === '/' ? 'text-emerald-700 font-semibold bg-emerald-50/70' : 'text-slate-500'"
        >
          <svg class="w-4 h-4 pointer-events-none" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24">
            <rect x="3" y="3" width="7" height="9" rx="1.5" /><rect x="14" y="3" width="7" height="5" rx="1.5" /><rect x="14" y="12" width="7" height="9" rx="1.5" /><rect x="3" y="16" width="7" height="5" rx="1.5" />
          </svg>
          <span class="leading-none truncate max-w-full">{{ t.nav.homeShort }}</span>
        </NuxtLink>

        <NuxtLink
          to="/accounts"
          class="flex flex-col items-center justify-center gap-1 py-1.5 rounded-lg text-[10px] font-medium transition-colors min-h-[48px] touch-manipulation"
          :class="route.path === '/accounts' ? 'text-emerald-700 font-semibold bg-emerald-50/70' : 'text-slate-500'"
        >
          <svg class="w-4 h-4 pointer-events-none" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24">
            <rect x="2" y="5" width="20" height="14" rx="2.5" /><path d="M2 10h20" />
          </svg>
          <span class="leading-none truncate max-w-full">{{ t.nav.accounts }}</span>
        </NuxtLink>

        <NuxtLink
          to="/transactions"
          class="flex flex-col items-center justify-center gap-1 py-1.5 rounded-lg text-[10px] font-medium transition-colors min-h-[48px] touch-manipulation"
          :class="route.path === '/transactions' ? 'text-emerald-700 font-semibold bg-emerald-50/70' : 'text-slate-500'"
        >
          <svg class="w-4 h-4 pointer-events-none" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24">
            <path stroke-linecap="round" stroke-linejoin="round" d="M7 16V4m0 0L3 8m4-4l4 4M17 8v12m0 0l4-4m-4 4l-4-4" />
          </svg>
          <span class="leading-none truncate max-w-full">{{ t.nav.ledgerShort }}</span>
        </NuxtLink>

        <NuxtLink
          to="/budgets"
          class="flex flex-col items-center justify-center gap-1 py-1.5 rounded-lg text-[10px] font-medium transition-colors min-h-[48px] touch-manipulation"
          :class="route.path === '/budgets' ? 'text-emerald-700 font-semibold bg-emerald-50/70' : 'text-slate-500'"
        >
          <svg class="w-4 h-4 pointer-events-none" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24">
            <path stroke-linecap="round" d="M21.21 15.89A10 10 0 1 1 8 2.83" /><path stroke-linejoin="round" d="M22 12A10 10 0 0 0 12 2v10z" />
          </svg>
          <span class="leading-none truncate max-w-full">{{ t.nav.budgets }}</span>
        </NuxtLink>

        <button
          type="button"
          aria-label="More navigation"
          :aria-expanded="drawerOpen"
          class="flex flex-col items-center justify-center gap-1 py-1.5 rounded-lg text-[10px] font-medium min-h-[48px] cursor-pointer touch-manipulation select-none transition-colors active:bg-slate-100"
          :class="isMoreActive ? 'text-emerald-700 font-semibold bg-emerald-50/70' : 'text-slate-500'"
          @click="openDrawer"
        >
          <svg class="w-4 h-4 pointer-events-none" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24">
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
const isHydrated = ref(false)

const primaryMobilePaths = new Set(['/', '/accounts', '/transactions', '/budgets'])

const navItems = computed(() => {
  const base = [
    { label: t.value.nav.dashboard, to: '/' },
    { label: t.value.nav.accounts, to: '/accounts' },
    { label: t.value.nav.transactions, to: '/transactions' },
    { label: t.value.nav.budgets, to: '/budgets' },
    { label: t.value.nav.savings, to: '/savings' },
    { label: t.value.nav.groups, to: '/groups' },
    { label: t.value.nav.recurring, to: '/recurring' },
    { label: t.value.nav.reports, to: '/reports' },
    { label: t.value.nav.loanCalculator, to: '/loan-calculator' },
    { label: t.value.nav.categories, to: '/categories' },
    { label: t.value.nav.notifications, to: '/notifications' },
    { label: t.value.nav.settings, to: '/settings' },
  ]
  // Only append role-gated links after hydration so SSR and initial client DOM match identically
  if (isHydrated.value && auth.user?.role === 'ADMIN') {
    base.push({ label: t.value.nav.adminUsers, to: '/admin/users' })
  }
  return base
})

const currentPageTitle = computed(() => {
  const match = navItems.value.find(i => i.to === route.path || (i.to !== '/' && route.path.startsWith(`${i.to}/`)))
  return match ? match.label : t.value.brand.name
})

const isMoreActive = computed(() =>
  drawerOpen.value || !primaryMobilePaths.has(route.path),
)

function openDrawer() {
  drawerOpen.value = true
}

function closeDrawer() {
  drawerOpen.value = false
}

function onKeydown(event: KeyboardEvent) {
  if (event.key === 'Escape' && drawerOpen.value) {
    closeDrawer()
  }
}

onMounted(() => {
  isHydrated.value = true
  window.addEventListener('keydown', onKeydown)
})

onBeforeUnmount(() => {
  window.removeEventListener('keydown', onKeydown)
  if (import.meta.client) {
    document.body.style.overflow = ''
  }
})

watch(drawerOpen, (open) => {
  if (import.meta.client) {
    document.body.style.overflow = open ? 'hidden' : ''
  }
})

watch(() => route.path, () => {
  closeDrawer()
})

async function onLogout() {
  closeDrawer()
  await auth.logout()
  await navigateTo('/auth/login')
}
</script>
