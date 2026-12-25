<template>
  <nav class="space-y-3" aria-label="Main navigation">
    <div
      v-for="(section, idx) in sections"
      :key="section.key"
      :class="idx > 0 ? 'pt-3 border-t border-slate-100' : ''"
    >
      <button
        type="button"
        class="w-full flex items-center justify-between px-2.5 py-1.5 rounded-md text-[11px] font-semibold tracking-wider text-slate-400 uppercase hover:text-slate-600 hover:bg-slate-50 transition-colors cursor-pointer select-none"
        :aria-expanded="!isCollapsed(section.key)"
        @click="toggleSection(section.key)"
      >
        <span class="truncate">{{ section.title }}</span>
        <svg
          class="w-3.5 h-3.5 shrink-0 transition-transform duration-150"
          :class="isCollapsed(section.key) ? '-rotate-90' : 'rotate-0'"
          fill="none"
          stroke="currentColor"
          stroke-width="2"
          viewBox="0 0 24 24"
        >
          <path stroke-linecap="round" stroke-linejoin="round" d="M6 9l6 6 6-6" />
        </svg>
      </button>

      <div v-show="!isCollapsed(section.key)" class="mt-1 space-y-0.5">
        <NuxtLink
          v-for="item in section.items"
          :key="item.to"
          :to="item.to"
          class="flex items-center gap-2.5 px-3 py-2 rounded-lg text-sm font-medium transition-colors"
          :class="isActive(item.to)
            ? 'bg-emerald-50 text-emerald-700 font-semibold'
            : 'text-slate-600 hover:bg-slate-100 hover:text-slate-900'"
          @click="emit('navigate')"
        >
          <!-- Dashboard -->
          <svg v-if="item.icon === 'dashboard'" class="w-[18px] h-[18px] shrink-0" :class="iconClass(item.to)" fill="none" stroke="currentColor" stroke-width="1.8" viewBox="0 0 24 24">
            <rect x="3" y="3" width="7" height="9" rx="1.5" /><rect x="14" y="3" width="7" height="5" rx="1.5" /><rect x="14" y="12" width="7" height="9" rx="1.5" /><rect x="3" y="16" width="7" height="5" rx="1.5" />
          </svg>
          <!-- Accounts -->
          <svg v-else-if="item.icon === 'accounts'" class="w-[18px] h-[18px] shrink-0" :class="iconClass(item.to)" fill="none" stroke="currentColor" stroke-width="1.8" viewBox="0 0 24 24">
            <rect x="2" y="5" width="20" height="14" rx="2.5" /><path stroke-linecap="round" d="M2 10h20M6 15h4" />
          </svg>
          <!-- Transactions -->
          <svg v-else-if="item.icon === 'transactions'" class="w-[18px] h-[18px] shrink-0" :class="iconClass(item.to)" fill="none" stroke="currentColor" stroke-width="1.8" viewBox="0 0 24 24">
            <path stroke-linecap="round" stroke-linejoin="round" d="M7 16V4m0 0L3 8m4-4l4 4M17 8v12m0 0l4-4m-4 4l-4-4" />
          </svg>
          <!-- Budgets -->
          <svg v-else-if="item.icon === 'budgets'" class="w-[18px] h-[18px] shrink-0" :class="iconClass(item.to)" fill="none" stroke="currentColor" stroke-width="1.8" viewBox="0 0 24 24">
            <path stroke-linecap="round" d="M21.21 15.89A10 10 0 1 1 8 2.83" /><path stroke-linejoin="round" d="M22 12A10 10 0 0 0 12 2v10z" />
          </svg>
          <!-- Savings Goals -->
          <svg v-else-if="item.icon === 'savings'" class="w-[18px] h-[18px] shrink-0" :class="iconClass(item.to)" fill="none" stroke="currentColor" stroke-width="1.8" viewBox="0 0 24 24">
            <circle cx="12" cy="12" r="9" /><circle cx="12" cy="12" r="5" /><circle cx="12" cy="12" r="1.5" fill="currentColor" />
          </svg>
          <!-- Group Split -->
          <svg v-else-if="item.icon === 'groups'" class="w-[18px] h-[18px] shrink-0" :class="iconClass(item.to)" fill="none" stroke="currentColor" stroke-width="1.8" viewBox="0 0 24 24">
            <path stroke-linecap="round" stroke-linejoin="round" d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2" /><circle cx="9" cy="7" r="4" /><path stroke-linecap="round" stroke-linejoin="round" d="M23 21v-2a4 4 0 0 0-3-3.87M16 3.13a4 4 0 0 1 0 7.75" />
          </svg>
          <!-- Recurring -->
          <svg v-else-if="item.icon === 'recurring'" class="w-[18px] h-[18px] shrink-0" :class="iconClass(item.to)" fill="none" stroke="currentColor" stroke-width="1.8" viewBox="0 0 24 24">
            <path stroke-linecap="round" stroke-linejoin="round" d="M17 1l4 4-4 4" /><path stroke-linecap="round" stroke-linejoin="round" d="M3 11V9a4 4 0 0 1 4-4h14M7 23l-4-4 4-4" /><path stroke-linecap="round" stroke-linejoin="round" d="M21 13v2a4 4 0 0 1-4 4H3" />
          </svg>
          <!-- Reports -->
          <svg v-else-if="item.icon === 'reports'" class="w-[18px] h-[18px] shrink-0" :class="iconClass(item.to)" fill="none" stroke="currentColor" stroke-width="1.8" viewBox="0 0 24 24">
            <path stroke-linecap="round" stroke-linejoin="round" d="M18 20V10M12 20V4M6 20v-6" />
          </svg>
          <!-- Loan Calculator -->
          <svg v-else-if="item.icon === 'loan'" class="w-[18px] h-[18px] shrink-0" :class="iconClass(item.to)" fill="none" stroke="currentColor" stroke-width="1.8" viewBox="0 0 24 24">
            <rect x="4" y="2" width="16" height="20" rx="2" /><path stroke-linecap="round" d="M8 6h8M8 10h2M14 10h2M8 14h2M14 14h2M8 18h2M14 18h2" />
          </svg>
          <!-- Categories -->
          <svg v-else-if="item.icon === 'categories'" class="w-[18px] h-[18px] shrink-0" :class="iconClass(item.to)" fill="none" stroke="currentColor" stroke-width="1.8" viewBox="0 0 24 24">
            <path stroke-linecap="round" stroke-linejoin="round" d="M20.59 13.41l-7.17 7.17a2 2 0 0 1-2.83 0L2 12V2h10l8.59 8.59a2 2 0 0 1 0 2.82z" /><circle cx="7" cy="7" r="1.2" fill="currentColor" />
          </svg>
          <!-- Notifications -->
          <svg v-else-if="item.icon === 'notifications'" class="w-[18px] h-[18px] shrink-0" :class="iconClass(item.to)" fill="none" stroke="currentColor" stroke-width="1.8" viewBox="0 0 24 24">
            <path stroke-linecap="round" stroke-linejoin="round" d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9M13.73 21a2 2 0 0 1-3.46 0" />
          </svg>
          <!-- Settings -->
          <svg v-else-if="item.icon === 'settings'" class="w-[18px] h-[18px] shrink-0" :class="iconClass(item.to)" fill="none" stroke="currentColor" stroke-width="1.8" viewBox="0 0 24 24">
            <circle cx="12" cy="12" r="3" /><path stroke-linecap="round" stroke-linejoin="round" d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9c.26.604.852.997 1.51 1H21a2 2 0 0 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z" />
          </svg>
          <!-- Admin Users -->
          <svg v-else class="w-[18px] h-[18px] shrink-0" :class="iconClass(item.to)" fill="none" stroke="currentColor" stroke-width="1.8" viewBox="0 0 24 24">
            <path stroke-linecap="round" stroke-linejoin="round" d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" /><path stroke-linecap="round" stroke-linejoin="round" d="M9 12l2 2 4-4" />
          </svg>

          <span class="truncate">{{ item.label }}</span>
        </NuxtLink>
      </div>
    </div>
  </nav>
</template>

<script setup lang="ts">
export interface NavSectionItem {
  label: string
  to: string
  icon: 'dashboard' | 'accounts' | 'transactions' | 'budgets' | 'savings' | 'groups' | 'recurring' | 'reports' | 'loan' | 'categories' | 'notifications' | 'settings' | 'admin'
}

export interface NavSection {
  key: string
  title: string
  items: NavSectionItem[]
}

const props = defineProps<{
  sections: NavSection[]
}>()

const emit = defineEmits<{
  navigate: []
}>()

const route = useRoute()
const collapsed = useState<Record<string, boolean>>('finora_nav_collapsed', () => ({}))

function isActive(to: string) {
  return route.path === to || (to !== '/' && route.path.startsWith(`${to}/`))
}

function iconClass(to: string) {
  return isActive(to) ? 'text-emerald-600' : 'text-slate-400'
}

function isCollapsed(key: string) {
  return Boolean(collapsed.value[key])
}

function toggleSection(key: string) {
  collapsed.value = {
    ...collapsed.value,
    [key]: !collapsed.value[key],
  }
}

// Automatically expand the category that contains the active route
watch(
  () => route.path,
  () => {
    for (const section of props.sections) {
      if (section.items.some(item => isActive(item.to)) && collapsed.value[section.key]) {
        collapsed.value = { ...collapsed.value, [section.key]: false }
      }
    }
  },
)
</script>
