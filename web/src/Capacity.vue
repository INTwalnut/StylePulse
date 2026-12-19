<script setup lang="ts">
import { ref, computed } from 'vue'
import { ChevronRight } from 'lucide-vue-next'
import { request, useBoard, label, held, free, fmt, pct, type Slot } from './api'
import Modal from './Modal.vue'
const store = useBoard(),
  key = ref(''),
  qty = ref<number>(),
  note = ref('')
const slotKey = (s: Slot) => [s.factoryId, s.lineId, s.date].join(':')
const slot = computed(() => store.slots.find((s) => slotKey(s) === key.value))
function reserve(s: Slot) {
  store.perform(
    () =>
      request<{ success: boolean; remainQty: number }>('/capacity/reserve', {
        factoryId: s.factoryId,
        lineId: s.lineId,
        bizDate: s.date,
        qty: qty.value,
      }),
    (d) => {
      note.value = d.success ? '预占成功，请在到期前确认。' : '预占失败，当前剩余 ' + d.remainQty + ' 件'
      qty.value = undefined
    },
  )
}
function confirmHold(id: string) {
  store.perform(
    () => request<{ confirmed: boolean }>('/capacity/confirm', { holdId: id }),
    (d) => (note.value = d.confirmed ? '产能已确认' : '确认失败，请核对凭证状态'),
  )
}
function manage(s: Slot) {
  key.value = slotKey(s)
  qty.value = undefined
  note.value = ''
}
</script>
<template>
  <section class="panel">
    <header class="row section-head">
      <h2>工厂产线日历</h2>
      <div class="legend"><i></i>已确认<i class="teal"></i>已预占</div>
    </header>
    <div class="tablewrap">
      <table>
        <thead>
          <tr>
            <th>排产日期</th>
            <th>工厂 / 产线</th>
            <th>总产能</th>
            <th>已确认</th>
            <th>已预占</th>
            <th>剩余</th>
            <th>占用率</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr
            v-for="s in store.slots"
            :key="slotKey(s)"
            @click="manage(s)"
          >
            <td>
              <b>{{ s.date }}</b>
            </td>
            <td>{{ s.factoryId }} 号厂 / {{ s.lineId }} 号线</td>
            <td>{{ fmt(s.total) }}</td>
            <td>{{ held(s, 'CONFIRMED') }}</td>
            <td>{{ held(s, 'RESERVED') }}</td>
            <td class="accent">{{ free(s) }}</td>
            <td>
              <div class="percent">
                <span class="meter wide"
                  ><i :style="{ width: pct(held(s, 'CONFIRMED') / s.total) }"></i
                  ><i class="teal" :style="{ width: pct(held(s, 'RESERVED') / s.total) }"></i></span
                >{{ pct(1 - free(s) / s.total) }}
              </div>
            </td>
            <td>
              <button class="link">管理<ChevronRight /></button>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
    <div class="tablefoot">单位为件 · 手动预占与返单共用产能。审批默认使用 7 天后的排期。</div>
  </section>
  <Modal v-if="slot" :title="slot.date + ' · 产能管理'" @close="key = ''">
    <h3>{{ slot.factoryId }} 号厂 / {{ slot.lineId }} 号线　可用 {{ free(slot) }} 件</h3>
    <form v-if="free(slot) > 0" class="inline reserve" @submit.prevent="reserve(slot)">
      <input
        type="number"
        aria-label="预占数量"
        v-model="qty"
        placeholder="输入预占件数"
        required
        min="1"
        :max="free(slot)"
      /><button class="primary" :disabled="store.busy">手动预占</button>
    </form>
    <div v-if="note" class="alert">{{ note }}</div>
    <h3 class="subhead">占用凭证</h3>
    <div class="hold row" v-for="h in slot.holds" :key="h.id">
      <div>
        <b>{{ label(h.status) }} · {{ h.qty }} 件</b>　{{
          h.decisionId ? '决策 #' + h.decisionId : '独立凭证'
        }}<small>{{ h.id }}</small>
        <small v-if="h.expireAt && h.status === 'RESERVED'"
          >到期时间 {{ h.expireAt.replace('T', ' ').slice(0, 19) }}</small
        >
      </div>
      <button
        v-if="h.status === 'RESERVED' && !h.decisionId"
        :disabled="store.busy"
        @click="confirmHold(h.id)"
      >
        确认产能
      </button>
    </div>
    <p v-if="!slot.holds.length" class="muted">本排期暂无占用</p>
  </Modal>
</template>
