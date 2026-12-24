<template>
  <ClientOnly>
    <VChart :option="option" autoresize :style="{ height }" class="w-full" />
    <template #fallback>
      <div :style="{ height }" class="w-full flex items-center justify-center text-xs text-slate-400">
        Loading chart...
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
