<template>
  <ClientOnly>
    <div class="inline-flex items-center rounded-lg bg-slate-100 p-0.5 text-xs font-semibold border border-slate-200">
      <button
        type="button"
        class="px-2 py-1 rounded-md transition-colors cursor-pointer"
        :class="locale === 'en' ? 'bg-white text-emerald-700 shadow-2xs' : 'text-slate-500 hover:text-slate-700'"
        @click="setLocale('en')"
      >
        EN
      </button>
      <button
        type="button"
        class="px-2 py-1 rounded-md transition-colors cursor-pointer"
        :class="locale === 'km' ? 'bg-white text-emerald-700 shadow-2xs' : 'text-slate-500 hover:text-slate-700'"
        @click="setLocale('km')"
      >
        ខ្មែរ
      </button>
    </div>
    <template #fallback>
      <div class="inline-flex items-center rounded-lg bg-slate-100 p-0.5 text-xs font-semibold border border-slate-200 text-slate-500">
        <span class="px-2 py-1">EN</span>
        <span class="px-2 py-1">ខ្មែរ</span>
      </div>
    </template>
  </ClientOnly>
</template>

<script setup lang="ts">
const { locale, setLocale } = useI18n()
</script>
