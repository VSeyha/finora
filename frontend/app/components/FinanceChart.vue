<template>
  <ClientOnly>
    <Suspense>
      <LazyVChart :option="themedOption" autoresize :style="{ height }" class="w-full" />
      <template #fallback>
        <div :style="{ height: height || '240px' }" class="w-full rounded-xl bg-slate-100/90 animate-pulse flex items-end gap-3 p-5">
          <div v-for="h in [42, 74, 58, 86, 65, 78]" :key="h" class="flex-1 rounded-t-md bg-slate-200/80" :style="{ height: `${h}%` }" />
        </div>
      </template>
    </Suspense>
    <template #fallback>
      <div :style="{ height: height || '240px' }" class="w-full rounded-xl bg-slate-100/90 animate-pulse flex items-end gap-3 p-5">
        <div v-for="h in [42, 74, 58, 86, 65, 78]" :key="h" class="flex-1 rounded-t-md bg-slate-200/80" :style="{ height: `${h}%` }" />
      </div>
    </template>
  </ClientOnly>
</template>

<script lang="ts">
import { defineAsyncComponent } from 'vue'

let chartLoadPromise: Promise<any> | null = null

const LazyVChart = defineAsyncComponent(() => {
  if (!chartLoadPromise) {
    chartLoadPromise = Promise.all([
      import('echarts/core'),
      import('echarts/renderers'),
      import('echarts/charts'),
      import('echarts/components'),
      import('vue-echarts'),
    ]).then(([core, renderers, charts, components, vueEcharts]) => {
      core.use([
        renderers.CanvasRenderer,
        charts.BarChart,
        charts.LineChart,
        charts.PieChart,
        components.GridComponent,
        components.LegendComponent,
        components.TooltipComponent,
      ])
      return vueEcharts.default
    })
  }
  return chartLoadPromise
})
</script>

<script setup lang="ts">

const props = defineProps<{
  option: Record<string, any>
  height?: string
}>()

const { isDark } = useTheme()

const themedOption = computed(() => {
  const opt = props.option || {}
  if (!isDark.value) return opt

  const axisColor = '#94a3b8'
  const gridColor = '#1f2937'

  const next: Record<string, any> = {
    ...opt,
    backgroundColor: 'transparent',
    tooltip: {
      ...(opt.tooltip || {}),
      backgroundColor: '#1e293b',
      borderColor: '#334155',
      textStyle: { color: '#f1f5f9', ...(opt.tooltip?.textStyle || {}) },
    },
  }

  if (opt.legend) {
    next.legend = {
      ...opt.legend,
      textStyle: { ...(opt.legend.textStyle || {}), color: '#cbd5e1' },
    }
  }
  if (opt.xAxis) {
    next.xAxis = {
      ...opt.xAxis,
      axisLine: { ...(opt.xAxis.axisLine || {}), lineStyle: { color: '#334155' } },
      axisLabel: { ...(opt.xAxis.axisLabel || {}), color: axisColor },
    }
  }
  if (opt.yAxis) {
    next.yAxis = {
      ...opt.yAxis,
      splitLine: { ...(opt.yAxis.splitLine || {}), lineStyle: { color: gridColor } },
      axisLabel: { ...(opt.yAxis.axisLabel || {}), color: axisColor },
    }
  }
  if (Array.isArray(opt.series)) {
    next.series = opt.series.map((s: Record<string, any>) =>
      s.type === 'pie'
        ? { ...s, itemStyle: { ...(s.itemStyle || {}), borderColor: '#111827' } }
        : s,
    )
  }

  return next
})
</script>
