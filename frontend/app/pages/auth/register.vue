<template>
  <div class="space-y-5">
    <div>
      <h2 class="text-xl font-bold text-slate-900">Create your Finora account</h2>
      <p class="text-sm text-slate-500 mt-1">Default categories and base currency are configured automatically.</p>
    </div>

    <div v-if="errorMsg" class="p-3 rounded-lg bg-rose-50 border border-rose-200 text-rose-700 text-sm">
      {{ errorMsg }}
    </div>

    <form class="space-y-3.5" @submit.prevent="handleRegister">
      <UFormField label="Full name" required>
        <UInput v-model="form.fullName" placeholder="Seyha Vet" class="w-full" required />
      </UFormField>

      <UFormField label="Email address" required>
        <UInput v-model="form.email" type="email" placeholder="you@example.com" class="w-full" required />
      </UFormField>

      <UFormField label="Base reporting currency" required>
        <USelect
          v-model="form.baseCurrencyCode"
          :items="['USD', 'KHR', 'THB', 'EUR', 'JPY']"
          class="w-full"
        />
      </UFormField>

      <UFormField label="Password" hint="Min 8 chars, upper, lower & number" required>
        <UInput v-model="form.password" type="password" placeholder="••••••••" class="w-full" required />
      </UFormField>

      <UFormField label="Confirm password" required>
        <UInput v-model="form.passwordConfirmation" type="password" placeholder="••••••••" class="w-full" required />
      </UFormField>

      <UButton type="submit" color="primary" block :loading="auth.loading">
        Create Account
      </UButton>
    </form>

    <p class="text-center text-sm text-slate-500">
      Already have an account?
      <NuxtLink to="/auth/login" class="font-semibold text-emerald-700 hover:underline">
        Sign in
      </NuxtLink>
    </p>
  </div>
</template>

<script setup lang="ts">
definePageMeta({ layout: 'auth' })

const auth = useAuthStore()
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
