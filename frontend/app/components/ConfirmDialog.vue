<template>
  <ClientOnly>
    <Teleport to="body">
      <div
        v-if="state.open"
        role="alertdialog"
        aria-modal="true"
        :aria-label="state.title"
        class="fixed inset-0 z-[120] flex items-center justify-center p-4"
      >
        <div
          class="fixed inset-0 bg-slate-900/50 backdrop-blur-[1px]"
          @click="resolveConfirm(false)"
        />
        <div class="relative z-10 w-full max-w-md rounded-2xl bg-white shadow-2xl border border-slate-200 p-5 sm:p-6 space-y-4">
          <div class="flex items-start gap-3.5">
            <div
              class="w-10 h-10 rounded-full flex items-center justify-center shrink-0"
              :class="state.tone === 'danger'
                ? 'bg-rose-100 text-rose-600'
                : state.tone === 'warning'
                  ? 'bg-amber-100 text-amber-600'
                  : 'bg-emerald-100 text-emerald-600'"
            >
              <svg v-if="state.tone === 'danger'" class="w-5 h-5" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24">
                <path stroke-linecap="round" stroke-linejoin="round" d="M12 9v4m0 4h.01M10.29 3.86L1.82 18a2 2 0 001.71 3h16.94a2 2 0 001.71-3L13.71 3.86a2 2 0 00-3.42 0z" />
              </svg>
              <svg v-else-if="state.tone === 'warning'" class="w-5 h-5" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24">
                <path stroke-linecap="round" stroke-linejoin="round" d="M12 8v4m0 4h.01M21 12a9 9 0 11-18 0 9 9 0 0118 0z" />
              </svg>
              <svg v-else class="w-5 h-5" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24">
                <path stroke-linecap="round" stroke-linejoin="round" d="M13 16h-1v-4h-1m1-4h.01M21 12a9 9 0 11-18 0 9 9 0 0118 0z" />
              </svg>
            </div>
            <div class="min-w-0 flex-1 space-y-1">
              <h3 class="text-base font-semibold text-slate-900 leading-snug">
                {{ state.title }}
              </h3>
              <p class="text-sm text-slate-600 leading-relaxed">
                {{ state.message }}
              </p>
            </div>
          </div>

          <div class="flex flex-col-reverse sm:flex-row sm:justify-end gap-2 pt-2">
            <button
              type="button"
              class="w-full sm:w-auto px-4 py-2.5 sm:py-2 rounded-lg text-sm font-medium text-slate-700 bg-slate-100 hover:bg-slate-200 active:bg-slate-300 transition-colors cursor-pointer touch-manipulation"
              @click="resolveConfirm(false)"
            >
              {{ state.cancelLabel }}
            </button>
            <button
              type="button"
              class="w-full sm:w-auto px-4 py-2.5 sm:py-2 rounded-lg text-sm font-semibold text-white transition-colors cursor-pointer touch-manipulation"
              :class="state.tone === 'danger'
                ? 'bg-rose-600 hover:bg-rose-700 active:bg-rose-800'
                : state.tone === 'warning'
                  ? 'bg-amber-600 hover:bg-amber-700 active:bg-amber-800'
                  : 'bg-emerald-600 hover:bg-emerald-700 active:bg-emerald-800'"
              @click="resolveConfirm(true)"
            >
              {{ state.confirmLabel }}
            </button>
          </div>
        </div>
      </div>
    </Teleport>
  </ClientOnly>
</template>

<script setup lang="ts">
const { state, resolveConfirm } = useConfirm()

function onKeydown(event: KeyboardEvent) {
  if (event.key === 'Escape' && state.value.open) {
    resolveConfirm(false)
  }
}

onMounted(() => {
  window.addEventListener('keydown', onKeydown)
})

onBeforeUnmount(() => {
  window.removeEventListener('keydown', onKeydown)
})
</script>
