<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Search, ChevronRight, Download } from 'lucide-vue-next'
import { useBoard, request, fmt, pct, sales, stock, ruleLabel, label, type Style } from './api'
import Garment from './Garment.vue'
import Modal from './Modal.vue'
import Trend from './Trend.vue'
const props = defineProps<{ overview?: boolean }>()
const store = useBoard(),
  router = useRouter(),
  route = useRoute()
const search = ref(''),
  filter = ref(route.query.filter === 'ready' ? 'ready' : 'all'),
  current = ref<number>()
const selected = computed(() => store.styles.find((s) => s.detail.styleId === current.value))
const selectedOrder = computed(() => current.value && store.active(current.value))
const editing = ref(false),
  stocks = ref<Record<string, number>>({}),
  version = ref(0)
function ready(s: Style) {
  return s.canOpen && s.diagnosis.suggestedQty > 0 && !store.active(s.detail.styleId)
}
const list = computed(() =>
  store.styles
    .filter((s) => {
      const text =
        s.detail.styleCode +
        ' ' +
        s.detail.skus.map((sku) => label(sku.colorCode)).join(' ') +
        ' ' +
        ruleLabel(s)
      return (
        text.toLowerCase().includes(search.value.toLowerCase().trim()) &&
        (filter.value === 'all' ||
          (filter.value === 'ready' && ready(s)) ||
          (filter.value === 'broken' && s.diagnosis.brokenSizeRate > 0) ||
          (filter.value === 'active' && store.active(s.detail.styleId)))
      )
    })
    .slice(0, props.overview ? 5 : undefined),
)
function adjust(s: Style) {
  version.value = s.detail.version
  stocks.value = Object.fromEntries(s.detail.skus.map((k) => [k.skuId, k.availableStock]))
  editing.value = true
}
function save(s: Style) {
  store.perform(
    () =>
      request(
        '/workbench/stock',
        { styleId: s.detail.styleId, version: version.value, stocks: stocks.value },
        'put',
      ),
    () => {
      editing.value = false
      store.toast('库存已更新，返单建议已重新计算')
    },
  )
}
function decision(id: number) {
  current.value = undefined
  router.push({ path: '/decisions', query: { id } })
}
function open(s: Style) {
  store.perform(
    () =>
      request<{ decisionId: number; duplicated: boolean }>('/replenish/decisions', {
        styleId: s.detail.styleId,
        triggerSource: 'MANUAL',
      }),
    (d) => {
      store.toast(d.duplicated ? '已打开该款现有决策单' : '决策单已创建，请核对尺码明细')
      decision(d.decisionId)
    },
  )
}
function download() {
  const rows = [
    ['款号', '阶段', '近3天销量', '库存', '动销率', '可售天数', '命中规则', '建议量'],
    ...list.value.map((s) => [
      s.detail.styleCode,
      s.detail.stageLabel,
      sales(s),
      stock(s),
      pct(s.diagnosis.sellThroughRate),
      s.diagnosis.dos.toFixed(2),
      ruleLabel(s),
      s.diagnosis.suggestedQty,
    ]),
  ]
  const csv = rows
    .map((row) =>
      row
        .map(
          (c) =>
            '"' +
            String(c)
              .replace(/^[=+@-]/, "'$&")
              .replaceAll('"', '""') +
            '"',
        )
        .join(','),
    )
    .join('\r\n')
  const url = URL.createObjectURL(new Blob(['\ufeff' + csv], { type: 'text/csv;charset=utf-8' }))
  const a = document.createElement('a')
  a.href = url
  a.download = '款式诊断-' + store.board?.today + '.csv'
  a.click()
  setTimeout(() => URL.revokeObjectURL(url), 1000)
}
function showDetail(s: Style) {
  current.value = s.detail.styleId
  editing.value = false
}
</script>
<template>
  <div class="catalog" :class="{ panel: !overview }">
    <div v-if="!overview" class="toolbar row">
      <div class="inline">
        <label class="search"
          ><Search /><input aria-label="搜索款号" placeholder="搜索款号、颜色或规则" v-model="search"
        /></label>
        <select v-model="filter" aria-label="筛选款式">
          <option value="all">全部款式</option>
          <option value="ready">可返单</option>
          <option value="broken">存在断码</option>
          <option value="active">已有决策</option>
        </select>
      </div>
      <button @click="download"><Download />导出 CSV</button>
    </div>
    <div class="tablewrap">
      <table>
        <thead>
          <tr>
            <th>款式信息</th>
            <th>当前阶段</th>
            <th>近 3 天销量</th>
            <th>可售库存</th>
            <th>动销率</th>
            <th v-if="!overview">可售天数</th>
            <th>命中规则</th>
            <th>建议返单</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr
            v-for="s in list"
            :key="s.detail.styleId"
            @click="showDetail(s)"
          >
            <td>
              <div class="inline"><Garment :item="s" /></div>
            </td>
            <td>
              <span
                class="tag"
                :class="
                  s.detail.stage === 'TESTING'
                    ? 'orange'
                    : s.detail.stage === 'REPLENISHING'
                      ? 'violet'
                      : 'blue'
                "
                >{{ s.detail.stageLabel }}</span
              >
            </td>
            <td>{{ fmt(sales(s)) }}</td>
            <td>{{ fmt(stock(s)) }}</td>
            <td>
              <span class="percent"
                >{{ pct(s.diagnosis.sellThroughRate)
                }}<span class="meter"
                  ><i
                    :style="{ width: Math.min(100, s.diagnosis.sellThroughRate * 100) + '%' }"
                  ></i></span
              ></span>
            </td>
            <td v-if="!overview">{{ s.diagnosis.dos === 999 ? '—' : fmt(s.diagnosis.dos) + ' 天' }}</td>
            <td :class="{ muted: !s.diagnosis.matchedRuleCode }">{{ ruleLabel(s) }}</td>
            <td>
              <b v-if="s.diagnosis.suggestedQty" class="accent">{{ fmt(s.diagnosis.suggestedQty) }} 件</b
              ><span v-else class="muted">—</span>
            </td>
            <td>
              <button class="link" :aria-label="s.detail.styleCode + ' 详情'">
                详情<ChevronRight />
              </button>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
    <div v-if="!list.length" class="empty">没有符合条件的款式</div>
    <div v-if="!overview" class="tablefoot">
      共 {{ list.length }} 款 · 按当前销量与库存重新计算，已有决策的数量保持不变
    </div>
  </div>
  <Modal v-if="selected" :title="editing ? '调整库存' : '款式诊断'" @close="current = undefined">
    <div class="row">
      <div class="inline"><Garment :item="selected" /></div>
      <span class="tag blue">{{ selected.detail.stageLabel }}</span>
    </div>
    <div v-if="!editing" class="detailgrid">
      <div>
        近 3 天销量<b>{{ sales(selected) }} 件</b>
      </div>
      <div>
        可售天数<b>{{ selected.diagnosis.dos === 999 ? '—' : selected.diagnosis.dos.toFixed(2) }}</b>
      </div>
      <div>
        断码率<b>{{ pct(selected.diagnosis.brokenSizeRate) }}</b>
      </div>
      <div>
        健康分<b>{{ selected.diagnosis.healthScore }}</b>
      </div>
    </div>
    <div v-if="!editing" class="alert summary">
      <b
        >{{ ruleLabel(selected) }}
        {{ selected.diagnosis.ruleVersion ? '· V' + selected.diagnosis.ruleVersion : '' }}</b
      >
      <p v-if="selected.formula">
        {{
          selected.formula
            .replace(/×([0-9.]+)×/, ' × ' + pct(selected.diagnosis.sellThroughRate) + ' × ')
            .replace(', cap=', '，上限 ')
            .replace(', moq=', '，起订量 ')
            .replace('=', ' ≈ ')
        }}
      </p>
      <p>
        {{ selected.diagnosis.reason || '建议返单 ' + selected.diagnosis.suggestedQty + ' 件'
        }}{{ !selected.canOpen ? ' · 当前阶段不允许开单' : '' }}
      </p>
    </div>
    <div class="row subhead">
      <h3>颜色与尺码</h3>
      <button v-if="!editing" class="link" @click="adjust(selected)">调整库存</button>
    </div>
    <form @submit.prevent="save(selected)" id="stock-form">
      <div class="tablewrap">
        <table class="mini">
          <thead>
            <tr>
              <th>颜色</th>
              <th>尺码</th>
              <th>近期销量</th>
              <th>可售库存</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="k in selected.detail.skus">
              <td>{{ label(k.colorCode) }}</td>
              <td>{{ k.sizeCode }}</td>
              <td>{{ k.recentSales }}</td>
              <td>
                <input
                  v-if="editing"
                  :aria-label="k.sizeCode + ' 库存'"
                  v-model="stocks[k.skuId]"
                  type="number"
                  required
                  min="0"
                  max="1000000"
                />
                <span v-else :class="{ danger: !k.availableStock }"
                  >{{ k.availableStock }}{{ !k.availableStock ? ' · 缺货' : '' }}</span
                >
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </form>
    <p class="muted">SKU 近期销量取自款式快照，独立于按款录入的销量事件。</p>
    <Trend v-if="!editing" :rows="[selected]" />
    <template #footer
      ><button @click="editing ? (editing = false) : (current = undefined)" :disabled="store.busy">
        {{ editing ? '取消' : '关闭' }}
      </button>
      <button class="primary" v-if="editing" form="stock-form" :disabled="store.busy">保存库存</button>
      <button class="primary" v-else-if="selectedOrder" @click="decision(selectedOrder.id)">
        查看已有决策
      </button>
      <button
        class="primary"
        v-else
        :disabled="store.busy || !ready(selected) || !!store.error"
        @click="open(selected)"
      >
        创建决策单
      </button></template
    >
  </Modal>
</template>
