<script setup lang="ts">
import { ref, onMounted, onBeforeUnmount, watch, computed } from 'vue'
import { use, init, graphic, type ECharts } from 'echarts/core'
import { LineChart } from 'echarts/charts'
import { GridComponent, TooltipComponent } from 'echarts/components'
import { SVGRenderer } from 'echarts/renderers'
import { useBoard, type Style } from './api'
use([LineChart, GridComponent, TooltipComponent, SVGRenderer])
const props = defineProps<{ rows: Style[] }>()
const store = useBoard(),
  el = ref<HTMLElement>(),
  days = ref(7)
let chart: ECharts | undefined
const observer = new ResizeObserver(() => chart?.resize())
const series = computed(() => {
  const board = store.board!
  const n = days.value === 7 ? 7 : days.value === 3 ? 12 : 8
  const dx = (days.value * 86400000) / n
  const stop = Math.floor(board.asOf / 300000) * 300000
  const start = stop - dx * n
  const data: number[] = Array(n).fill(0)
  for (const s of props.rows)
    for (const [time, q] of Object.entries(s.buckets)) {
      const i = Math.min(n - 1, Math.floor((Number(time) - start) / dx))
      if (i >= 0 && Number(time) <= stop) data[i] += q
    }
  const format = new Intl.DateTimeFormat('zh-CN', {
    timeZone: board.zone,
    ...(days.value === 1
      ? { hour: '2-digit', minute: '2-digit', hour12: false }
      : {
          month: '2-digit',
          day: '2-digit',
          ...(days.value === 3 ? { hour: '2-digit', minute: '2-digit', hour12: false } : {}),
        }),
  })
  const ticks = data.map((_, i) => format.format(start + dx * (i + 1)))
  return { data, ticks }
})
function draw() {
  const { data, ticks } = series.value
  chart?.setOption({
    animation: false,
    grid: { left: 4, right: 22, top: 15, bottom: 5, containLabel: true },
    tooltip: { trigger: 'axis', confine: true, valueFormatter: (n: number) => n + ' 件' },
    xAxis: {
      type: 'category',
      boundaryGap: false,
      data: ticks,
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: { color: '#8490a4', margin: 14, hideOverlap: true, fontSize: 11 },
    },
    yAxis: {
      type: 'value',
      minInterval: 1,
      splitNumber: 4,
      axisLabel: { color: '#8490a4', fontSize: 11, margin: 12 },
      splitLine: { lineStyle: { color: '#e7e9f2', type: 'dashed' } },
    },
    series: [
      {
        name: '销量',
        data,
        type: 'line',
        smooth: 0.32,
        symbol: 'circle',
        symbolSize: 7,
        itemStyle: { color: '#fff', borderColor: '#6956e8', borderWidth: 2.5 },
        lineStyle: { width: 3, color: '#6956e8' },
        areaStyle: {
          color: new graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: 'rgba(111,89,232,.31)' },
            { offset: 1, color: 'rgba(111,89,232,.015)' },
          ]),
        },
      },
    ],
  })
}
onMounted(() => {
  chart = init(el.value!, undefined, { renderer: 'svg' })
  observer.observe(el.value!)
  draw()
})
watch(series, draw)
onBeforeUnmount(() => {
  observer.disconnect()
  chart?.dispose()
})
</script>
<template>
  <section class="panel chart-panel">
    <div class="row">
      <h2>销量趋势</h2>
      <div class="seg">
        <button v-for="d in [1, 3, 7]" :class="{ chosen: days === d }" @click="days = d">
          {{ d === 1 ? '24 小时' : '近 ' + d + ' 天' }}
        </button>
      </div>
    </div>
    <div class="legend">
      <i></i>销量（件）<span>每 {{ days === 7 ? 24 : days === 3 ? 6 : 3 }} 小时汇总</span>
    </div>
    <div class="plot" ref="el" role="img" :aria-label="'各时段销量 ' + series.data.join('，')"></div>
  </section>
</template>
