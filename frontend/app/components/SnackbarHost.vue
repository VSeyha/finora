<template>
  <ClientOnly>
    <Teleport to="body">
      <div
        aria-live="polite"
        aria-atomic="true"
        class="fixed z-[110] bottom-20 inset-x-3 sm:bottom-6 sm:right-6 sm:left-auto sm:w-96 flex flex-col gap-2 pointer-events-none"
      >
        <div
          v-for="item in items"
          :key="item.id"
          role="status"
          class="pointer-events-auto flex items-start gap-3 rounded-xl px-4 py-3 shadow-lg border text-sm transition-all"
          :class="toneClasses(item.tone)"
        >
          <span class="mt-0.5 shrink-0">
            <svg v-if="item.tone === 'success'" class="w-4 h-4" fill="none" stroke="currentColor" stroke-width="2.5" viewBox="0 0 24 24">
              <path stroke-linecap="round" stroke-linejoin="round" d="M5 13l4 4L19 7" />
            </svg>
            <svg v-else-if="item.tone === 'error'" class="w-4 h-4" fill="none" stroke="currentColor" stroke-width="2.5" viewBox="0 0 24 24">
              <path stroke-linecap="round" stroke-linejoin="round" d="M6 18L18 6M6 6l12 12" />
            </svg>
            <svg v-else-if="item.tone === 'warning'" class="w-4 h-4" fill="none" stroke="currentColor" stroke-width="2.5" viewBox="0 0 24 24">
              <path stroke-linecap="round" stroke-linejoin="round" d="M12 9v4m0 4h.01" />
            </svg>
            <svg v-else class="w-4 h-4" fill="none" stroke="currentColor" stroke-width="2.5" viewBox="0 0 24 24">
              <path stroke-linecap="round" stroke-linejoin="round" d="M13 16h-1v-4h-1m1-4h.01" />
            </svg>
          </span>

          <div class="min-w-0 flex-1">
            <div class="font-semibold leading-snug">{{ item.title }}</div>
            <div v-if="item.description" class="text-xs opacity-90 mt-0.5 leading-snug">
              {{ item.description }}
            </div>
          </div>

          <button
            type="button"
            aria-label="Dismiss notification"
            class="shrink-0 opacity-75 hover:opacity-100 p-0.5 rounded cursor-pointer touch-manipulation"
            @click="dismiss(item.id)"
          >
            <svg class="w-4 h-4 pointer-events-none" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24">
              <path stroke-linecap="round" stroke-linejoin="round" d="M6 18L18 6M6 6l12 12" />
            </svg>
          </button>
        </div>
      </div>
    </Teleport>
  </ClientOnly>
</template>

<script setup lang="ts">
import type { SnackbarTone } from '~/composables/useSnackbar'

const { items, dismiss } = useSnackbar()

function toneClasses(tone: SnackbarTone) {
  switch (tone) {
    case 'success':
      return 'bg-emerald-700 text-white border-emerald-600'
    case 'error':
      return 'bg-rose-700 text-white border-rose-600'
    case 'warning':
      return 'bg-amber-600 text-white border-amber-500'
    default:
      return 'bg-slate-900 text-white border-slate-700'
  }
}
</script>
