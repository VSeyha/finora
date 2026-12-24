<template>
  <div class="min-h-screen flex bg-slate-50 text-slate-900">
    <aside class="w-64 bg-white border-r border-slate-200 flex flex-col justify-between p-4 shrink-0">
      <div class="space-y-6">
        <NuxtLink to="/" class="flex items-center gap-2.5 px-2">
          <div class="w-9 h-9 rounded-lg bg-emerald-600 flex items-center justify-center text-white font-bold text-lg">
            F
          </div>
          <div>
            <div class="font-semibold text-slate-900 leading-tight">Finora</div>
            <div class="text-xs text-slate-500">Personal Finance</div>
          </div>
        </NuxtLink>

        <nav class="space-y-1">
          <p class="px-3 pb-1 text-[11px] font-semibold tracking-wider text-slate-400 uppercase">Overview</p>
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
        <NuxtLink
          to="/settings"
          class="flex items-center gap-2.5 px-3 py-2 rounded-lg text-sm font-medium text-slate-600 hover:bg-slate-100"
          :class="{ 'bg-emerald-50 text-emerald-700 font-semibold': route.path === '/settings' }"
        >
          Settings & Preferences
        </NuxtLink>

        <div v-if="auth.user" class="flex items-center justify-between gap-2 p-2.5 rounded-lg bg-slate-50 border border-slate-200">
          <div class="min-w-0">
            <div class="text-sm font-semibold text-slate-900 truncate">{{ auth.user.fullName }}</div>
            <div class="text-xs text-slate-500">Base: {{ auth.user.baseCurrencyCode }}</div>
          </div>
          <UButton size="xs" color="neutral" variant="ghost" @click="onLogout">
            Logout
          </UButton>
        </div>
      </div>
    </aside>

    <main class="flex-1 min-w-0 p-7">
      <slot />
    </main>
  </div>
</template>

<script setup lang="ts">
const route = useRoute()
const auth = useAuthStore()

const navItems = [
  { label: 'Dashboard', to: '/' },
  { label: 'Settings', to: '/settings' },
]

async function onLogout() {
  await auth.logout()
  await navigateTo('/auth/login')
}
</script>
