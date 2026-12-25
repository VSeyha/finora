<template>
  <UApp>
    <NuxtLayout>
      <NuxtPage />
    </NuxtLayout>
    <ConfirmDialog />
    <SnackbarHost />
  </UApp>
</template>

<script setup lang="ts">
// Initialize cookie-backed Dark/Light theme at root for zero-flash SSR & client hydration
const { initThemeRoot } = useTheme()
initThemeRoot()
</script>
