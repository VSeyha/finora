<template>
  <div class="space-y-5">
    <!-- Loading / Verifying token -->
    <div v-if="verifying" class="py-6 text-center space-y-3">
      <div class="w-8 h-8 mx-auto rounded-full border-2 border-emerald-600 border-t-transparent animate-spin" />
      <p class="text-sm text-slate-500">{{ t.auth.validatingResetLink }}</p>
    </div>

    <!-- Completed -->
    <div v-else-if="resetDone" class="space-y-4">
      <div class="p-4 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-900 space-y-1.5">
        <h2 class="text-base font-bold">{{ t.auth.passwordUpdatedTitle }}</h2>
        <p class="text-sm">{{ t.auth.passwordUpdatedSub }}</p>
      </div>
      <NuxtLink to="/auth/login" class="block">
        <UButton color="primary" block>{{ t.auth.signIn }}</UButton>
      </NuxtLink>
    </div>

    <!-- Invalid or Expired token -->
    <div v-else-if="!tokenValid" class="space-y-4">
      <div class="p-4 rounded-xl bg-rose-50 border border-rose-200 text-rose-800 space-y-1.5">
        <h2 class="text-base font-bold">{{ t.auth.invalidResetLinkTitle }}</h2>
        <p class="text-sm">{{ tokenError || t.auth.invalidResetLinkSub }}</p>
      </div>
      <NuxtLink to="/auth/forgot-password" class="block">
        <UButton color="primary" block>{{ t.auth.requestNewResetLink }}</UButton>
      </NuxtLink>
      <p class="text-center text-sm text-slate-500">
        <NuxtLink to="/auth/login" class="font-semibold text-emerald-700 hover:underline">
          {{ t.auth.backToSignIn }}
        </NuxtLink>
      </p>
    </div>

    <!-- Valid token -> New Password Form -->
    <template v-else>
      <div>
        <h2 class="text-xl font-bold text-slate-900">{{ t.auth.newPasswordTitle }}</h2>
        <p class="text-sm text-slate-500 mt-1">{{ t.auth.newPasswordSub }}</p>
      </div>

      <div v-if="errorMsg" class="p-3 rounded-lg bg-rose-50 border border-rose-200 text-rose-700 text-sm">
        {{ errorMsg }}
      </div>

      <form class="space-y-4" @submit.prevent="handleReset">
        <UFormField :label="t.auth.newPassword" :hint="t.auth.passwordHint" required>
          <UInput
            v-model="form.newPassword"
            type="password"
            autocomplete="new-password"
            placeholder="••••••••"
            class="w-full"
            required
          />
        </UFormField>

        <UFormField :label="t.auth.confirmNewPassword" required>
          <UInput
            v-model="form.passwordConfirmation"
            type="password"
            autocomplete="new-password"
            placeholder="••••••••"
            class="w-full"
            required
          />
        </UFormField>

        <UButton type="submit" color="primary" block :loading="submitting">
          {{ t.auth.updatePasswordBtn }}
        </UButton>
      </form>

      <p class="text-center text-sm text-slate-500">
        <NuxtLink to="/auth/login" class="font-semibold text-emerald-700 hover:underline">
          {{ t.auth.backToSignIn }}
        </NuxtLink>
      </p>
    </template>
  </div>
</template>

<script setup lang="ts">
definePageMeta({ layout: 'auth' })

const route = useRoute()
const config = useRuntimeConfig()
const { t } = useI18n()
const snackbar = useSnackbar()

const token = computed(() => String(route.query.token || '').trim())
const verifying = ref(true)
const tokenValid = ref(false)
const tokenError = ref('')
const submitting = ref(false)
const resetDone = ref(false)
const errorMsg = ref('')

const form = reactive({
  newPassword: '',
  passwordConfirmation: '',
})

onMounted(async () => {
  if (!token.value) {
    tokenValid.value = false
    tokenError.value = t.value.auth.invalidResetLinkSub
    verifying.value = false
    return
  }
  try {
    const res = await $fetch<{ valid: boolean; expiresAt: string | null; message: string }>(
      `${config.public.apiBase}/auth/reset-password/${encodeURIComponent(token.value)}`,
    )
    tokenValid.value = res.valid
    if (!res.valid) {
      tokenError.value = res.message || t.value.auth.invalidResetLinkSub
    }
  } catch {
    tokenValid.value = false
    tokenError.value = t.value.auth.invalidResetLinkSub
  } finally {
    verifying.value = false
  }
})

async function handleReset() {
  errorMsg.value = ''
  if (form.newPassword !== form.passwordConfirmation) {
    errorMsg.value = t.value.auth.passwordMismatchError
    return
  }
  submitting.value = true
  try {
    await $fetch(`${config.public.apiBase}/auth/reset-password`, {
      method: 'POST',
      body: {
        token: token.value,
        newPassword: form.newPassword,
        passwordConfirmation: form.passwordConfirmation,
      },
    })
    resetDone.value = true
    snackbar.success(t.value.auth.passwordUpdatedTitle)
  } catch (err: any) {
    const fieldErrors = err?.data?.errors
    if (fieldErrors && typeof fieldErrors === 'object') {
      errorMsg.value = Object.values(fieldErrors).join(' · ')
    } else {
      errorMsg.value = err?.data?.detail || err?.data?.message || 'Unable to reset password.'
    }
    snackbar.error(errorMsg.value)
  } finally {
    submitting.value = false
  }
}
</script>
