<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useBoard, fmt, pct, total, request, type Comparison } from './api'
const store = useBoard()
const options = computed(() => [
  ...store.orders.map((o) => ({
    key: 'o' + o.id,
    name: '决策 #' + o.id + ' · ' + o.ruleCode,
    n: o.totalQty,
  })),
  ...store.styles.map((s) => ({
    key: 's' + s.detail.styleId,
    name: s.detail.styleCode + ' · 当前建议',
    n: s.diagnosis.suggestedQty,
  })),
])
const choice = ref(options.value[0]?.key),
  shadow = ref<number>(),
  result = ref<Comparison>(),
  loading = ref(false)
const live = computed(() => options.value.find((o) => o.key === choice.value)?.n)
watch([live, shadow, choice], () => (result.value = undefined))
async function compare() {
  const baseline = live.value,
    input = shadow.value
  loading.value = true
  try {
    const c = await request<Comparison>('/workbench/compare?liveQty=' + baseline + '&shadowQty=' + input)
    if (baseline === live.value && input === shadow.value) result.value = c
  } catch (e) {
    store.toast((e as Error).message, true)
  } finally {
    loading.value = false
  }
}
const dispatched = computed(() =>
  store.orders.filter((o) => ['DISPATCHED', 'IN_PRODUCTION', 'ARRIVED', 'CLOSED'].includes(o.status)),
)
</script>
<template>
  <section class="panel rule">
    <h2>决策执行情况</h2>
    <div class="detailgrid">
      <div>
        决策单<b>{{ store.orders.length }} 单</b>
      </div>
      <div>
        已驳回<b>{{ store.orders.filter((o) => o.status === 'REJECTED').length }} 单</b>
      </div>
      <div>
        已下发及后续<b>{{ dispatched.length }} 单</b>
      </div>
      <div>
        累计下发量<b>{{ fmt(total(dispatched.map((o) => o.totalQty))) }} 件</b>
      </div>
    </div>
    <p class="muted">统计当前列表内的正式决策。工厂为模拟服务，暂无实际到仓数据。</p>
  </section>
  <section class="panel rule">
    <h2>影子方案对比</h2>
    <p>
      将假设的返单量与一张决策单或当前建议比较。差异绝对值达到 10%
      时提示复核。本次计算不会创建决策或占用产能。
    </p>
    <form class="form pair" @submit.prevent="compare">
      <label
        >基准方案<select v-model="choice" required>
          <option v-for="o in options" :value="o.key">{{ o.name }}（{{ o.n }} 件）</option>
        </select></label
      >
      <label
        >影子方案（件）<input
          v-model="shadow"
          type="number"
          min="0"
          max="10000000"
          placeholder="输入假设返单量"
          required
      /></label>
      <button class="primary" :disabled="loading || live === undefined">对比方案</button>
    </form>
    <div class="alert summary" v-if="result">
      <b
        >{{
          !result.diffQty
            ? '两种方案相同'
            : '影子方案' + (result.diffQty > 0 ? '多' : '少') + fmt(Math.abs(result.diffQty)) + ' 件'
        }}　差异率 {{ pct(result.diffRate) }}　{{ result.review ? '建议人工复核' : '未达到复核阈值' }}</b
      >
      <p v-if="live === 0">当基准为零时按影子数量作分母，两者为零时差异率为零。</p>
    </div>
  </section>
</template>
