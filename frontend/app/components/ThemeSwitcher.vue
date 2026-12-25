<template>
  <ClientOnly>
    <button
      type="button"
      :aria-label="isDark ? 'Switch to light mode' : 'Switch to dark mode'"
      :title="isDark ? t.theme.switchToLight : t.theme.switchToDark"
      class="w-8 h-8 rounded-lg inline-flex items-center justify-center border border-slate-200 bg-slate-100 text-slate-600 hover:bg-slate-200 hover:text-slate-900 transition-colors cursor-pointer touch-manipulation shrink-0"
      @click="toggleTheme"
    >
      <!-- Sun icon (shown in Dark Mode to switch to Light) -->
      <svg v-if="isDark" class="w-4 h-4 text-amber-400 pointer-events-none" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24">
        <circle cx="12" cy="12" r="4" />
        <path stroke-linecap="round" d="M12 2v2m0 16v2M4.93 4.93l1.41 1.41m11.32 11.32l1.41 1.41M2 12h2m16 0h2M4.93 19.07l1.41-1.41m11.32-11.32l1.41-1.41" />
      </svg>
      <!-- Moon icon (shown in Light Mode to switch to Dark) -->
      <svg v-else class="w-4 h-4 text-slate-600 pointer-events-none" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24">
        <path stroke-linecap="round" stroke-linejoin="round" d="M21 12.79A9 9 0 1 1 11.21 3 7 7 0 0 0 21 12.79z" />
      </svg>
    </button>
    <template #fallback>
      <div class="w-8 h-8 rounded-lg border border-slate-200 bg-slate-100 shrink-0" />
    </template>
  </ClientOnly>
</template>

<script setup lang="ts">
const { isDark, toggleTheme } = useTheme()
const { t } = useI18n()
</script>
