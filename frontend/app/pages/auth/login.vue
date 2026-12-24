<template>
  <div class="space-y-5">
    <div>
      <h2 class="text-xl font-bold text-slate-900">Sign in to your account</h2>
      <p class="text-sm text-slate-500 mt-1">Manage your accounts, budgets, and cash flow.</p>
    </div>

    <div v-if="errorMsg" class="p-3 rounded-lg bg-rose-50 border border-rose-200 text-rose-700 text-sm">
      {{ errorMsg }}
    </div>

    <form class="space-y-4" @submit.prevent="handleLogin">
      <UFormField label="Email address" required>
        <UInput v-model="email" type="email" placeholder="you@example.com" class="w-full" required />
      </UFormField>

      <UFormField label="Password" required>
        <UInput v-model="password" type="password" placeholder="••••••••" class="w-full" required />
      </UFormField>

      <div class="flex justify-end">
        <NuxtLink to="/auth/forgot-password" class="text-xs font-medium text-emerald-700 hover:underline">
          Forgot password?
        </NuxtLink>
      </div>

      <UButton type="submit" color="primary" block :loading="auth.loading">
        Sign In
      </UButton>
    </form>

    <p class="text-center text-sm text-slate-500">
      New to Finora?
      <NuxtLink to="/auth/register" class="font-semibold text-emerald-700 hover:underline">
        Create an account
      </NuxtLink>
    </p>
    <p class="text-center text-xs text-slate-400">
      <NuxtLink to="/loan-calculator" class="hover:text-emerald-700 hover:underline">
        Try the free Loan Calculator →
      </NuxtLink>
    </p>
  </div>
</template>

<script setup lang="ts">
definePageMeta({ layout: 'auth' })

const auth = useAuthStore()
const email = ref('')
const password = ref('')
const errorMsg = ref('')

async function handleLogin() {
  errorMsg.value = ''
  try {
    await auth.login({ email: email.value, password: password.value })
    await navigateTo('/')
  } catch (err: any) {
    errorMsg.value = err?.data?.detail || 'Invalid email or password.'
  }
}
</script>
