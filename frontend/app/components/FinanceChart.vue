<template>
  <ClientOnly>
    <VChart :option="option" autoresize :style="{ height }" class="w-full" />
    <template #fallback>
      <div :style="{ height: height || '240px' }" class="w-full rounded-xl bg-slate-100/90 animate-pulse flex items-end gap-3 p-5">
        <div v-for="h in [42, 74, 58, 86, 65, 78]" :key="h" class="flex-1 rounded-t-md bg-slate-200/80" :style="{ height: `${h}%` }" />
      </div>
    </template>
  </ClientOnly>
</template>

<script setup lang="ts">
import { use } from 'echarts/core'
import { CanvasRenderer } from 'echarts/renderers'
import { BarChart, LineChart, PieChart } from 'echarts/charts'
import { GridComponent, LegendComponent, TooltipComponent } from 'echarts/components'
import VChart from 'vue-echarts'

use([CanvasRenderer, BarChart, LineChart, PieChart, GridComponent, LegendComponent, TooltipComponent])

defineProps<{
  option: Record<string, any>
  height?: string
}>()
</script>
