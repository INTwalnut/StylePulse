<script setup lang="ts">
import { computed } from 'vue'
import {
  ArrowUpRight,
  ArrowRight,
  ShoppingBag,
  Boxes,
  Layers3,
  ClipboardCheck,
  ChevronRight,
} from 'lucide-vue-next'
import { useBoard, stock, fmt, sales, total, held, pct } from './api'
import Trend from './Trend.vue'
import Catalog from './Catalog.vue'
const store = useBoard()
const metrics = computed(() => {
  const styles = store.styles
  const suggested = styles.filter(
    (s) => s.canOpen && !store.active(s.detail.styleId) && s.diagnosis.suggestedQty > 0,
  )
  return [
    {
      label: '近 3 天销量',
      value: total(styles.map(sales)),
      unit: '件',
      icon: ShoppingBag,
      sub: '统计 ' + styles.length + ' 个款式',
      color: 'violet',
      to: '/styles',
    },
    {
      label: '可售库存',
      value: total(styles.map(stock)),
      unit: '件',
      icon: Boxes,
      sub: '共 ' + total(styles.map((s) => s.detail.skus.length)) + ' 个 SKU',
      color: 'jade',
      to: '/styles',
    },
    {
      label: '建议返单量',
      value: total(suggested.map((s) => s.diagnosis.suggestedQty)),
      unit: '件',
      icon: Layers3,
      sub: suggested.length + ' 款可发起返单',
      color: 'blue',
      to: '/styles?filter=ready',
    },
    {
      label: '待审批决策',
      value: store.pending.length,
      unit: '单',
      icon: ClipboardCheck,
      sub: '查看决策列表',
      color: 'orange',
      to: '/decisions',
    },
  ]
})
const capacity = computed(() => {
  const confirmed = total(store.slots.map((s) => held(s, 'CONFIRMED'))),
    reserved = total(store.slots.map((s) => held(s, 'RESERVED'))),
    all = total(store.slots.map((s) => s.total))
  const parts = [
    { n: '已确认', v: confirmed, c: '#6554e9' },
    { n: '已预占', v: reserved, c: '#30c2aa' },
    { n: '可用产能', v: Math.max(0, all - confirmed - reserved), c: '#e2e6f3' },
  ]
  let offset = 0
  const arcs = parts.map((p) => {
    const start = offset
    offset += (p.v / (all || 1)) * 100
    return { ...p, start, len: offset - start }
  })
  return { all, arcs, rate: all ? pct((confirmed + reserved) / all) : '—' }
})
</script>
<template>
  <div class="metrics">
    <router-link v-for="m in metrics" :to="m.to" class="panel metric" :class="m.color">
      <div class="tile"><component :is="m.icon" /></div>
      <span>{{ m.label }}</span>
      <div class="value">
        {{ fmt(m.value) }} <small>{{ m.unit }}</small>
      </div>
      <div class="metric-note">{{ m.sub }}<ArrowUpRight v-if="m.color === 'orange'" /></div>
    </router-link>
  </div>
  <div class="charts">
    <Trend :rows="store.styles" />
    <section class="panel chart-panel capacity-chart">
      <div class="row">
        <h2>产能使用情况</h2>
        <router-link class="link" to="/capacity">查看排期 <ChevronRight /></router-link>
      </div>
      <div class="donut-layout">
        <div class="ring">
          <svg viewBox="0 0 120 120" aria-hidden="true">
            <circle
              v-for="a in capacity.arcs"
              :key="a.n"
              fill="none"
              cx="60"
              cy="60"
              r="51"
              pathLength="100"
              stroke-width="14"
              :stroke="a.c"
              :stroke-dasharray="[Math.max(0, a.len - (a.len === 100 ? 0 : 0.55)), 100].join(' ')"
              :stroke-dashoffset="-a.start"
              transform="rotate(-90 60 60)"
            />
          </svg>
          <div>
            <b>{{ capacity.rate }}</b
            ><small>占用率</small>
          </div>
        </div>
        <div class="ring-info">
          <div v-for="a in capacity.arcs" class="row">
            <span><i :style="{ background: a.c }"></i>{{ a.n }}</span
            ><b>{{ fmt(a.v) }}</b>
          </div>
        </div>
      </div>
      <div class="row foot">
        <span>{{ store.slots.length }} 个排期 · 总产能</span><strong>{{ fmt(capacity.all) }} 件</strong>
      </div>
    </section>
  </div>
  <section class="panel">
    <header class="row section-head">
      <h2>款式诊断</h2>
      <router-link class="link" to="/styles">全部款式 <ArrowRight /></router-link>
    </header>
    <Catalog overview />
  </section>
</template>
