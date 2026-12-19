<script setup lang="ts">
import { ref } from 'vue'
import { request, saleId, useBoard } from './api'
import Modal from './Modal.vue'
const emit = defineEmits<{ close: [] }>()
const store = useBoard()
const styleId = ref(store.styles[0]?.detail.styleId),
  id = ref(saleId()),
  qty = ref<number>(),
  time = ref(''),
  warning = ref('')
function send() {
  if (!styleId.value || !qty.value || !id.value.trim()) {
    warning.value = '请填写款式、数量和有效的事件编号'
    return
  }
  const t = time.value ? new Date(time.value).getTime() : Date.now()
  if (t > Date.now() + 1000) {
    warning.value = '不能录入未来的销量'
    return
  }
  store.perform(
    () =>
      request<{ accepted: boolean; reason: string; windowSales: number }>('/events/sales', {
        styleId: styleId.value,
        eventId: id.value.trim(),
        qty: qty.value,
        eventTimeMillis: t,
      }),
    (d) => {
      if (!d.accepted) {
        warning.value =
          d.reason === 'DUPLICATED'
            ? '该事件已录入，未重复累计。'
            : '该事件早于该款已处理的销量，已记录为迟到事件，未计入销量。'
        return
      }
      emit('close')
      store.toast('已录入销量，近 24 小时共 ' + d.windowSales + ' 件')
    },
  )
}
</script>
<template>
  <Modal title="录入销量" @close="emit('close')"
    ><form class="form" id="sale-form" @submit.prevent="send">
      <label
        >款式<select v-model="styleId">
          <option v-for="s in store.styles" :value="s.detail.styleId">{{ s.detail.styleCode }}</option>
        </select></label
      >
      <label
        >销量（件）<input
          type="number"
          v-model="qty"
          min="1"
          max="1000000"
          required
          placeholder="请输入本次售出件数"
      /></label>
      <label
        >发生时间（本地时间，留空使用当前时间）<input type="datetime-local" step="1" v-model="time"
      /></label>
      <label
        >事件编号<input v-model="id" required maxlength="80" /><small
          >同一笔销量重复提交时请保留原编号。</small
        ></label
      >
      <div class="alert bad" v-if="warning">{{ warning }}</div>
    </form>
    <template #footer
      ><button @click="emit('close')" :disabled="store.busy">取消</button
      ><button class="primary" form="sale-form" :disabled="store.busy">确认录入</button></template
    >
  </Modal>
</template>
