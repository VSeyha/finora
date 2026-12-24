<template>
  <div class="space-y-5">
    <div>
      <h2 class="text-xl font-bold text-slate-900">{{ t.auth.resetTitle }}</h2>
      <p class="text-sm text-slate-500 mt-1">{{ t.auth.resetSub }}</p>
    </div>

    <div v-if="successMsg" class="p-3 rounded-lg bg-emerald-50 border border-emerald-200 text-emerald-800 text-sm">
      {{ successMsg }}
    </div>

    <form class="space-y-4" @submit.prevent="handleForgot">
      <UFormField :label="t.auth.email" required>
        <UInput v-model="email" type="email" placeholder="you@example.com" class="w-full" required />
      </UFormField>
      <UButton type="submit" color="primary" block :loading="submitting">
        {{ t.auth.sendResetLink }}
      </UButton>
    </form>

    <p class="text-center text-sm text-slate-500">
      <NuxtLink to="/auth/login" class="font-semibold text-emerald-700 hover:underline">
        {{ t.auth.backToSignIn }}
      </NuxtLink>
    </p>
  </div>
</template>

<script setup lang="ts">
definePageMeta({ layout: 'auth' })

const config = useRuntimeConfig()
const { t } = useI18n()
const email = ref('')
const submitting = ref(false)
const successMsg = ref('')

async function handleForgot() {
  submitting.value = true
  try {
    const res = await $fetch<{ message: string }>(`${config.public.apiBase}/auth/forgot-password`, {
      method: 'POST',
      body: { email: email.value },
    })
    successMsg.value = res.message
  } finally {
    submitting.value = false
  }
}
</script>
