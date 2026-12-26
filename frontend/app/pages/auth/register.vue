<template>
  <div class="space-y-5">
    <!-- Pending Approval Confirmation State (Option 3) -->
    <div v-if="requestSubmitted" class="text-center space-y-4 py-3">
      <div class="w-12 h-12 mx-auto rounded-full bg-amber-100 text-amber-700 flex items-center justify-center">
        <svg class="w-6 h-6" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24">
          <path stroke-linecap="round" stroke-linejoin="round" d="M12 8v4l3 3m6-3a9 9 0 11-18 0 9 9 0 0118 0z" />
        </svg>
      </div>
      <div class="space-y-1.5">
        <h2 class="text-xl font-bold text-slate-900">{{ t.auth.requestSubmittedTitle }}</h2>
        <p class="text-sm text-slate-600 leading-relaxed">
          {{ t.auth.requestSubmittedBody }}
        </p>
      </div>
      <NuxtLink to="/auth/login" class="block pt-1">
        <UButton color="primary" block>{{ t.auth.backToSignIn }}</UButton>
      </NuxtLink>
    </div>

    <!-- Invite Registration or Access Request Form -->
    <template v-else>
      <div>
        <h2 class="text-xl font-bold text-slate-900">
          {{ hasValidInvite ? t.auth.inviteModeTitle : t.auth.registerTitle }}
        </h2>
        <p class="text-sm text-slate-500 mt-1">
          {{ hasValidInvite ? t.auth.inviteModeSub : t.auth.registerSub }}
        </p>
      </div>

      <!-- Invite Verification Banner -->
      <div v-if="checkingInvite" class="p-3 rounded-lg bg-slate-100 animate-pulse h-11" />
      <div
        v-else-if="hasValidInvite"
        class="p-3 rounded-lg bg-emerald-50 border border-emerald-200 text-emerald-800 text-xs font-medium flex items-center gap-2"
      >
        <svg class="w-4 h-4 shrink-0" fill="none" stroke="currentColor" stroke-width="2.5" viewBox="0 0 24 24">
          <path stroke-linecap="round" stroke-linejoin="round" d="M5 13l4 4L19 7" />
        </svg>
        <span>{{ t.auth.inviteVerified }}</span>
      </div>
      <div
        v-else-if="inviteError"
        class="p-3 rounded-lg bg-amber-50 border border-amber-200 text-amber-800 text-xs leading-relaxed"
      >
        {{ inviteError }}
      </div>

      <div v-if="errorMsg" class="p-3 rounded-lg bg-rose-50 border border-rose-200 text-rose-700 text-sm">
        {{ errorMsg }}
      </div>

      <form class="space-y-3.5" @submit.prevent="handleRegister">
        <UFormField :label="t.auth.fullName" required>
          <UInput v-model="form.fullName" placeholder="Seyha Vet" class="w-full" required />
        </UFormField>

        <UFormField
          :label="t.auth.email"
          :hint="lockedEmail ? t.auth.inviteLockedEmail : undefined"
          required
        >
          <UInput
            v-model="form.email"
            type="text"
            autocomplete="username"
            placeholder="seyha"
            minlength="2"
            maxlength="255"
            class="w-full"
            :disabled="Boolean(lockedEmail)"
            required
          />
        </UFormField>

        <UFormField :label="t.auth.baseCurrency" required>
          <USelect
            v-model="form.baseCurrencyCode"
            :items="['USD', 'KHR']"
            class="w-full"
          />
        </UFormField>

        <UFormField :label="t.auth.password" :hint="t.auth.passwordHint" required>
          <UInput v-model="form.password" type="password" placeholder="••••••••" class="w-full" required />
        </UFormField>

        <UFormField :label="t.auth.confirmPassword" required>
          <UInput v-model="form.passwordConfirmation" type="password" placeholder="••••••••" class="w-full" required />
        </UFormField>

        <UFormField v-if="!hasValidInvite" :label="t.auth.requestNoteLabel">
          <UInput
            v-model="form.requestNote"
            :placeholder="t.auth.requestNotePlaceholder"
            maxlength="300"
            class="w-full"
          />
        </UFormField>

        <UButton type="submit" color="primary" block :loading="auth.loading" :disabled="checkingInvite">
          {{ hasValidInvite ? t.auth.createAccountBtn : t.auth.submitRequestBtn }}
        </UButton>
      </form>

      <p class="text-center text-sm text-slate-500">
        {{ t.auth.haveAccount }}
        <NuxtLink to="/auth/login" class="font-semibold text-emerald-700 hover:underline">
          {{ t.auth.signInLink }}
        </NuxtLink>
      </p>
    </template>
  </div>
</template>

<script setup lang="ts">
import type { InviteValidationResponse } from '~/types/auth'

definePageMeta({ layout: 'auth' })

const route = useRoute()
const config = useRuntimeConfig()
const auth = useAuthStore()
const { t } = useI18n()
const snackbar = useSnackbar()

const errorMsg = ref('')
const checkingInvite = ref(false)
const inviteToken = ref<string | null>(null)
const hasValidInvite = ref(false)
const lockedEmail = ref<string | null>(null)
const inviteError = ref('')
const requestSubmitted = ref(false)

const form = reactive({
  fullName: '',
  email: '',
  baseCurrencyCode: 'USD',
  password: '',
  passwordConfirmation: '',
  requestNote: '',
})

async function validateInviteFromQuery() {
  const raw = typeof route.query.invite === 'string' ? route.query.invite.trim() : ''
  if (!raw) return

  checkingInvite.value = true
  inviteError.value = ''
  try {
    const res = await $fetch<InviteValidationResponse>(
      `${config.public.apiBase}/auth/invites/${encodeURIComponent(raw)}`,
    )
    if (res.valid) {
      inviteToken.value = raw
      hasValidInvite.value = true
      if (res.email) {
        lockedEmail.value = res.email
        form.email = res.email
      }
    } else {
      inviteError.value = res.message || t.value.auth.inviteInvalid
    }
  } catch {
    inviteError.value = t.value.auth.inviteInvalid
  } finally {
    checkingInvite.value = false
  }
}

async function handleRegister() {
  errorMsg.value = ''
  if (form.password !== form.passwordConfirmation) {
    errorMsg.value = 'Password and confirmation do not match.'
    return
  }
  try {
    const res = await auth.register({
      fullName: form.fullName,
      email: form.email,
      baseCurrencyCode: form.baseCurrencyCode,
      password: form.password,
      passwordConfirmation: form.passwordConfirmation,
      inviteToken: hasValidInvite.value ? inviteToken.value : null,
      requestNote: hasValidInvite.value ? null : (form.requestNote.trim() || null),
    })

    if (res.status === 'ACTIVE') {
      snackbar.success(t.value.feedback.accountCreated)
      await navigateTo('/')
    } else {
      requestSubmitted.value = true
      snackbar.info(t.value.feedback.accessRequested)
    }
  } catch (err: any) {
    errorMsg.value = err?.data?.detail || 'Registration failed. Please check your input.'
  }
}

onMounted(validateInviteFromQuery)
</script>
