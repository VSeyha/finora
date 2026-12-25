<template>
  <div class="min-h-screen bg-slate-50 flex items-center justify-center p-4 sm:p-6">
    <div class="w-full max-w-md bg-white border border-slate-200 rounded-2xl shadow-sm p-5 sm:p-8 space-y-6">
      <div class="flex items-center justify-between gap-3">
        <div class="flex items-center gap-3 min-w-0">
          <div class="w-10 h-10 rounded-xl bg-emerald-600 flex items-center justify-center text-white font-bold text-lg shrink-0">
            F
          </div>
          <div class="min-w-0">
            <h1 class="text-lg font-bold text-slate-900 leading-tight">{{ t.brand.name }}</h1>
            <p class="text-xs text-slate-500 truncate">{{ t.brand.tagline }}</p>
          </div>
        </div>
        <div class="flex items-center gap-1.5 shrink-0">
          <ThemeSwitcher />
          <LanguageSwitcher />
        </div>
      </div>
      <slot />
    </div>
  </div>
</template>

<script setup lang="ts">
const { t } = useI18n()
</script>
