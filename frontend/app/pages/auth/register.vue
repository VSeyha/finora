<template>
  <div class="space-y-5">
    <div>
      <h2 class="text-xl font-bold text-slate-900">{{ t.auth.registerTitle }}</h2>
      <p class="text-sm text-slate-500 mt-1">{{ t.auth.registerSub }}</p>
    </div>

    <div v-if="errorMsg" class="p-3 rounded-lg bg-rose-50 border border-rose-200 text-rose-700 text-sm">
      {{ errorMsg }}
    </div>

    <form class="space-y-3.5" @submit.prevent="handleRegister">
      <UFormField :label="t.auth.fullName" required>
        <UInput v-model="form.fullName" placeholder="Seyha Vet" class="w-full" required />
      </UFormField>

      <UFormField :label="t.auth.email" required>
        <UInput v-model="form.email" type="email" placeholder="you@example.com" class="w-full" required />
      </UFormField>

      <UFormField :label="t.auth.baseCurrency" required>
        <USelect
          v-model="form.baseCurrencyCode"
          :items="['USD', 'KHR', 'THB', 'EUR', 'JPY']"
          class="w-full"
        />
      </UFormField>

      <UFormField :label="t.auth.password" :hint="t.auth.passwordHint" required>
        <UInput v-model="form.password" type="password" placeholder="••••••••" class="w-full" required />
      </UFormField>

      <UFormField :label="t.auth.confirmPassword" required>
        <UInput v-model="form.passwordConfirmation" type="password" placeholder="••••••••" class="w-full" required />
      </UFormField>

      <UButton type="submit" color="primary" block :loading="auth.loading">
        {{ t.auth.createAccountBtn }}
      </UButton>
    </form>

    <p class="text-center text-sm text-slate-500">
      {{ t.auth.haveAccount }}
      <NuxtLink to="/auth/login" class="font-semibold text-emerald-700 hover:underline">
        {{ t.auth.signInLink }}
      </NuxtLink>
    </p>
  </div>
</template>

<script setup lang="ts">
definePageMeta({ layout: 'auth' })

const auth = useAuthStore()
const { t } = useI18n()
const errorMsg = ref('')
const form = reactive({
  fullName: '',
  email: '',
  baseCurrencyCode: 'USD',
  password: '',
  passwordConfirmation: '',
})

async function handleRegister() {
  errorMsg.value = ''
  if (form.password !== form.passwordConfirmation) {
    errorMsg.value = 'Password and confirmation do not match.'
    return
  }
  try {
    await auth.register({ ...form })
    await navigateTo('/')
  } catch (err: any) {
    errorMsg.value = err?.data?.detail || 'Registration failed. Please check your input.'
  }
}
</script>
