<template>
  <div class="space-y-5">
    <div>
      <h2 class="text-xl font-bold text-slate-900">{{ t.auth.resetTitle }}</h2>
      <p class="text-sm text-slate-500 mt-1">{{ t.auth.resetSub }}</p>
    </div>

    <div v-if="errorMsg" class="p-3 rounded-lg bg-rose-50 border border-rose-200 text-rose-700 text-sm">
      {{ errorMsg }}
    </div>

    <div v-if="successMsg" class="p-4 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-900 text-sm space-y-2">
      <div class="font-semibold">{{ t.auth.resetEmailSentTitle }}</div>
      <p>{{ successMsg }}</p>
      <p class="text-xs text-emerald-700">{{ t.auth.resetEmailSentHint }}</p>
    </div>

    <form class="space-y-4" @submit.prevent="handleForgot">
      <UFormField :label="t.auth.email" required>
        <UInput v-model="email" type="text" autocomplete="username" placeholder="seyha" maxlength="255" class="w-full" required />
      </UFormField>
      <UButton type="submit" color="primary" block :loading="submitting">
        {{ successMsg ? t.auth.resendResetLink : t.auth.sendResetLink }}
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
const snackbar = useSnackbar()

const email = ref('')
const submitting = ref(false)
const successMsg = ref('')
const errorMsg = ref('')

async function handleForgot() {
  submitting.value = true
  errorMsg.value = ''
  try {
    const res = await $fetch<{ message: string }>(`${config.public.apiBase}/auth/forgot-password`, {
      method: 'POST',
      body: { email: email.value.trim() },
    })
    successMsg.value = res.message
    snackbar.success(t.value.auth.resetEmailSentTitle)
  } catch (err: any) {
    errorMsg.value = err?.data?.detail || err?.data?.message || 'Unable to send password reset email. Please try again.'
    snackbar.error(errorMsg.value)
  } finally {
    submitting.value = false
  }
}
</script>
