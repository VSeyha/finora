<template>
  <div class="space-y-6">
    <div class="flex flex-wrap items-center justify-between gap-4">
      <div>
        <h1 class="text-2xl font-bold text-slate-900">{{ t.categories.title }}</h1>
        <p class="text-sm text-slate-500">
          {{ t.categories.subtitle }}
        </p>
      </div>
      <UButton color="primary" @click="() => { showCreate = !showCreate }">
        {{ showCreate ? t.categories.closeForm : t.categories.newCategory }}
      </UButton>
    </div>

    <div v-if="errorMsg" class="p-3 rounded-lg bg-rose-50 border border-rose-200 text-rose-700 text-sm">
      {{ errorMsg }}
    </div>

    <!-- Create Custom Category -->
    <div v-if="showCreate" class="bg-white border border-emerald-200 rounded-xl p-6 shadow-xs space-y-4">
      <h2 class="font-semibold text-slate-900">{{ t.categories.createTitle }}</h2>
      <form class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4" @submit.prevent="createCategory">
        <UFormField :label="t.categories.name" required>
          <UInput v-model="form.name" placeholder="e.g. Coffee & Tea" class="w-full" required />
        </UFormField>

        <UFormField :label="t.categories.type" required>
          <USelect v-model="form.type" :items="['EXPENSE', 'INCOME']" class="w-full" />
        </UFormField>

        <UFormField :label="t.categories.icon" required>
          <UInput v-model="form.icon" placeholder="tag" class="w-full" required />
        </UFormField>

        <UFormField :label="t.categories.color" required>
          <div class="flex items-center gap-2">
            <input v-model="form.color" type="color" class="h-9 w-12 rounded border border-slate-200 cursor-pointer">
            <UInput v-model="form.color" class="w-full" required />
          </div>
        </UFormField>

        <div class="sm:col-span-2 lg:col-span-4 flex justify-end gap-2">
          <UButton color="neutral" variant="ghost" @click="() => { showCreate = false }">{{ t.accounts.cancel }}</UButton>
          <UButton type="submit" color="primary" :loading="saving">{{ t.categories.saveBtn }}</UButton>
        </div>
      </form>
    </div>

    <!-- Type Filter Tabs -->
    <div class="flex items-center gap-2">
      <UButton
        :color="activeTab === 'EXPENSE' ? 'primary' : 'neutral'"
        :variant="activeTab === 'EXPENSE' ? 'solid' : 'outline'"
        size="sm"
        @click="() => { activeTab = 'EXPENSE' }"
      >
        {{ t.categories.expenseTabs }} ({{ expenseCategories.length }})
      </UButton>
      <UButton
        :color="activeTab === 'INCOME' ? 'primary' : 'neutral'"
        :variant="activeTab === 'INCOME' ? 'solid' : 'outline'"
        size="sm"
        @click="() => { activeTab = 'INCOME' }"
      >
        {{ t.categories.incomeTabs }} ({{ incomeCategories.length }})
      </UButton>
    </div>

    <PageSkeleton v-if="loading" variant="categories" />

    <div v-else class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3.5">
      <div
        v-for="cat in displayedCategories"
        :key="cat.id"
        class="bg-white border border-slate-200 rounded-xl p-4 flex items-center justify-between gap-3 shadow-xs"
      >
        <div class="flex items-center gap-3 min-w-0">
          <span class="w-3.5 h-3.5 rounded-full shrink-0" :style="{ backgroundColor: cat.color }" />
          <div class="min-w-0">
            <div class="font-semibold text-sm text-slate-900 truncate">{{ cat.name }}</div>
            <div class="text-xs text-slate-500">
              {{ cat.defaultCategory ? t.categories.defaultLabel : t.categories.customLabel }} · {{ cat.icon }}
            </div>
          </div>
        </div>
        <div class="flex items-center gap-1">
          <UButton size="xs" color="neutral" variant="ghost" @click="archiveCategory(cat)">
            {{ t.accounts.archive }}
          </UButton>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import type { CategoryItem, CategoryType } from '~/types/finance'

definePageMeta({ middleware: 'auth' })

const auth = useAuthStore()
const config = useRuntimeConfig()
const { t } = useI18n()
const { confirm } = useConfirm()
const snackbar = useSnackbar()
const cache = useApiCache()

const categories = ref<CategoryItem[]>([])
const loading = ref(true)
const activeTab = ref<CategoryType>('EXPENSE')
const showCreate = ref(false)
const saving = ref(false)
const errorMsg = ref('')

const form = reactive({
  name: '',
  type: 'EXPENSE' as CategoryType,
  icon: 'tag',
  color: '#059669',
})

const expenseCategories = computed(() => categories.value.filter(c => c.type === 'EXPENSE'))
const incomeCategories = computed(() => categories.value.filter(c => c.type === 'INCOME'))
const displayedCategories = computed(() =>
  activeTab.value === 'EXPENSE' ? expenseCategories.value : incomeCategories.value,
)

async function loadCategories(forceFresh = false) {
  const cached = forceFresh !== true ? cache.getCached<CategoryItem[]>('categories:all') : undefined
  if (cached) {
    categories.value = cached
    loading.value = false
  } else {
    loading.value = true
  }
  errorMsg.value = ''
  try {
    const fresh = await auth.authedFetch<CategoryItem[]>(`${config.public.apiBase}/categories`)
    categories.value = fresh
    cache.setCached('categories:all', fresh)
  } catch (err: any) {
    errorMsg.value = err?.data?.detail || 'Failed to load categories.'
  } finally {
    loading.value = false
  }
}

async function createCategory() {
  saving.value = true
  errorMsg.value = ''
  const createdName = form.name
  try {
    await $fetch(`${config.public.apiBase}/categories`, {
      method: 'POST',
      headers: auth.authHeaders(),
      credentials: 'include',
      body: { ...form },
    })
    form.name = ''
    showCreate.value = false
    activeTab.value = form.type
    snackbar.success(t.value.feedback.categoryCreated, createdName)
    cache.invalidate(['categories:', 'budgets', 'dashboard:'])
    await loadCategories(true)
  } catch (err: any) {
    const msg = err?.data?.detail || 'Failed to create category.'
    errorMsg.value = msg
    snackbar.error(msg)
  } finally {
    saving.value = false
  }
}

async function archiveCategory(cat: CategoryItem) {
  const ok = await confirm({
    title: t.value.feedback.confirmArchiveCategoryTitle,
    message: `${cat.name} — ${t.value.feedback.confirmArchiveCategoryMsg}`,
    confirmLabel: t.value.feedback.archiveBtn,
    tone: 'warning',
  })
  if (!ok) return
  errorMsg.value = ''
  try {
    await $fetch(`${config.public.apiBase}/categories/${cat.id}/archive`, {
      method: 'POST',
      headers: auth.authHeaders(),
      credentials: 'include',
    })
    snackbar.success(t.value.feedback.categoryArchived, cat.name)
    cache.invalidate(['categories:', 'budgets', 'dashboard:'])
    await loadCategories(true)
  } catch (err: any) {
    const msg = err?.data?.detail || 'Failed to archive category.'
    errorMsg.value = msg
    snackbar.error(msg)
  }
}

onMounted(loadCategories)
</script>
