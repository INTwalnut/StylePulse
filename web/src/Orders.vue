<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Plus, ChevronRight } from 'lucide-vue-next'
import { label, useBoard, request, fmt } from './api'
import Modal from './Modal.vue'
const store = useBoard(),
  route = useRoute(),
  router = useRouter()
const status = ref('')
const statuses = computed(() => [...new Set(store.orders.map((o) => o.status))])
const list = computed(() => store.orders.filter((o) => !status.value || status.value === o.status))
const selected = computed(() => store.orders.find((o) => o.id === Number(route.query.id)))
const holds = computed(() =>
  store.slots.flatMap((s) =>
    s.holds.filter((h) => h.decisionId === selected.value?.id).map((h) => ({ ...h, date: s.date })),
  ),
)
const code = (id: number) => store.styleBy(id)?.detail.styleCode || '款式 ' + id
function close() {
  router.replace('/decisions')
}
function approve(id: number, approved: boolean) {
  store.perform(
    () =>
      request<{ status: string; dispatched: boolean }>('/replenish/decisions/approve', {
        decisionId: id,
        approved,
      }),
    (d) => {
      status.value = ''
      store.toast(d.dispatched ? '已下发到模拟工厂' : '审批结果 · ' + label(d.status))
      close()
    },
  )
}
</script>
<template>
  <section class="panel">
    <header class="toolbar row">
      <div class="inline">
        <h2>决策记录</h2>
        <select aria-label="决策状态" v-model="status">
          <option value="">全部状态</option>
          <option v-for="s in statuses" :value="s">{{ label(s) }}</option>
        </select>
      </div>
      <router-link class="link" to="/styles?filter=ready"><Plus />从款式创建</router-link>
    </header>
    <div class="tablewrap">
      <table>
        <thead>
          <tr>
            <th>决策单号</th>
            <th>款号</th>
            <th>轮次</th>
            <th>规则快照</th>
            <th>返单量</th>
            <th>状态</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="o in list" :key="o.id" @click="router.replace({ query: { id: o.id } })">
            <td>#{{ o.id }}</td>
            <td>{{ code(o.styleId) }}</td>
            <td>第 {{ o.round }} 轮</td>
            <td>{{ label(o.ruleCode) }} · V{{ o.ruleVersion }}</td>
            <td>
              <b>{{ fmt(o.totalQty) }} 件</b>
            </td>
            <td>
              <span
                class="tag"
                :class="
                  o.status.startsWith('PENDING')
                    ? 'orange'
                    : o.status === 'REJECTED'
                      ? 'neutral'
                      : 'jade'
                "
                >{{ label(o.status) }}</span
              >
            </td>
            <td>
              <button class="link">
                {{ o.status === 'PENDING_REVIEW' ? '审批' : '详情' }}<ChevronRight />
              </button>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
    <div v-if="!list.length" class="empty">
      暂无符合条件的决策单<br /><router-link to="/styles" class="link"
        >查看款式诊断 <ChevronRight
      /></router-link>
    </div>
    <div v-else class="tablefoot">共 {{ list.length }} 单 · 展示最近 500 条记录中的正式决策</div>
  </section>
  <Modal v-if="selected" :title="'返单决策 #' + selected.id" @close="close">
    <div class="row">
      <h3>{{ code(selected.styleId) }} · 第 {{ selected.round }} 轮</h3>
      <span class="tag violet">{{ label(selected.status) }}</span>
    </div>
    <div class="alert summary">
      {{ label(selected.ruleCode) }} · V{{ selected.ruleVersion }}　返单合计
      <b>{{ fmt(selected.totalQty) }} 件</b>
    </div>
    <h3 class="subhead">尺码分配</h3>
    <table class="mini">
      <thead>
        <tr>
          <th>SKU</th>
          <th>颜色</th>
          <th>尺码</th>
          <th>返单量</th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="i in selected.items">
          <td>{{ i.skuId }}</td>
          <td>{{ label(i.color) }}</td>
          <td>{{ i.size }}</td>
          <td>{{ fmt(i.qty) }} 件</td>
        </tr>
      </tbody>
    </table>
    <p v-if="selected.status === 'PENDING_REVIEW'">
      批准后将尝试预占 7 天后工厂 1 的 1 号线产能，并向模拟工厂下发指令。
    </p>
    <p v-if="selected.status === 'PENDING_CAPACITY'">可用产能不足，可在产能恢复后重试。</p>
    <p v-for="h in holds" class="muted">
      {{ h.date }} · {{ label(h.status) }} {{ h.qty }} 件<br />凭证 {{ h.id }}
    </p>
    <template #footer>
      <button
        v-if="selected.status === 'PENDING_REVIEW'"
        class="danger"
        @click="approve(selected.id, false)"
        :disabled="store.busy"
      >
        驳回
      </button>
      <button
        class="primary"
        v-if="['PENDING_REVIEW', 'PENDING_CAPACITY'].includes(selected.status)"
        :disabled="store.busy || !!store.error"
        @click="approve(selected.id, true)"
      >
        {{ selected.status === 'PENDING_REVIEW' ? '批准并下发' : '重试预占' }}
      </button>
      <button v-else @click="close">关闭</button>
    </template></Modal
  >
</template>
