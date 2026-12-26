<template>
  <div class="space-y-5">
    <div>
      <h2 class="text-xl font-bold text-slate-900">{{ t.auth.signInTitle }}</h2>
      <p class="text-sm text-slate-500 mt-1">{{ t.auth.signInSub }}</p>
    </div>

    <div v-if="errorMsg" class="p-3 rounded-lg bg-rose-50 border border-rose-200 text-rose-700 text-sm">
      {{ errorMsg }}
    </div>

    <form class="space-y-4" @submit.prevent="handleLogin">
      <UFormField :label="t.auth.email" required>
        <UInput v-model="email" type="text" autocomplete="username" placeholder="seyha" maxlength="255" class="w-full" required />
      </UFormField>

      <UFormField :label="t.auth.password" required>
        <UInput v-model="password" type="password" placeholder="••••••••" class="w-full" required />
      </UFormField>

      <div class="flex justify-end">
        <NuxtLink to="/auth/forgot-password" class="text-xs font-medium text-emerald-700 hover:underline">
          {{ t.auth.forgotPassword }}
        </NuxtLink>
      </div>

      <UButton type="submit" color="primary" block :loading="auth.loading">
        {{ t.auth.signIn }}
      </UButton>
    </form>

    <p class="text-center text-sm text-slate-500">
      {{ t.auth.newToFinora }}
      <NuxtLink to="/auth/register" class="font-semibold text-emerald-700 hover:underline">
        {{ t.auth.createAccountLink }}
      </NuxtLink>
    </p>
    <p class="text-center text-xs text-slate-400">
      <NuxtLink to="/loan-calculator" class="hover:text-emerald-700 hover:underline">
        {{ t.auth.tryLoanCalculator }}
      </NuxtLink>
    </p>
  </div>
</template>

<script setup lang="ts">
definePageMeta({ layout: 'auth' })

const auth = useAuthStore()
const { t, setLocale } = useI18n()
const email = ref('')
const password = ref('')
const errorMsg = ref('')

async function handleLogin() {
  errorMsg.value = ''
  try {
    const res = await auth.login({ email: email.value, password: password.value })
    if (res.user.preferredLanguage === 'km' || res.user.preferredLanguage === 'en') {
      await setLocale(res.user.preferredLanguage, false)
    }
    await navigateTo('/')
  } catch (err: any) {
    errorMsg.value = err?.data?.detail || 'Invalid username or password.'
  }
}
</script>
