<script setup lang="ts">
import { ref } from 'vue'
import { Pencil } from 'lucide-vue-next'
import { useBoard, label, request, type Rule } from './api'
import Modal from './Modal.vue'
const store = useBoard(),
  draft = ref<Rule>()
function save({ id, version, priority, enabled, cycle, growth, moq, cap }: Rule) {
  store.perform(
    () =>
      request('/workbench/rules', { id, version, priority, enabled, cycle, growth, moq, cap }, 'put'),
    () => {
      draft.value = undefined
      store.toast('规则已更新，款式已重新诊断')
    },
  )
}
</script>
<template>
  <div class="alert">
    规则按优先级从高到低匹配。修改后将生成新版本，已创建决策的数量和规则版本保持不变。
  </div>
  <section class="panel rule" v-for="r in store.board?.rules" :key="r.id">
    <header class="row">
      <div class="inline">
        <h2>{{ label(r.code) }}</h2>
        <span class="tag" :class="r.enabled ? 'jade' : 'neutral'">{{
          r.enabled ? '启用中' : '已停用'
        }}</span>
      </div>
      <button @click="draft = { ...r }"><Pencil />编辑规则</button>
    </header>
    <p class="muted">{{ r.code }} · V{{ r.version }}　优先级 {{ r.priority }}</p>
    <p>
      上架 {{ r.ageMin }}–{{ r.ageMax }} 天　可售 {{ r.dosMin }}–{{ r.dosMax }} 天　动销率
      {{ r.sellMin / 100 }}%–{{ r.sellMax / 100 }}%　{{
        r.categories.length ? '品类 ' + r.categories.join(' / ') : '全部品类'
      }}　{{ r.bands.map(label).join(' / ') || '全部价格带' }}
    </p>
    <div class="detailgrid">
      <div>
        周期系数<b>{{ r.cycle }}</b>
      </div>
      <div>
        增长系数<b>{{ r.growth }}</b>
      </div>
      <div>
        起订量<b>{{ r.moq }} 件</b>
      </div>
      <div>
        首单量上限倍数<b>{{ r.cap }}</b>
      </div>
    </div>
  </section>
  <Modal v-if="draft" :title="'编辑规则 · ' + label(draft.code)" @close="draft = undefined">
    <form class="form pair" id="rule" @submit.prevent="save(draft)">
      <label>优先级<input v-model="draft.priority" type="number" min="0" max="9999" required /></label>
      <label
        >规则状态<select v-model="draft.enabled">
          <option :value="true">启用</option>
          <option :value="false">停用</option>
        </select></label
      >
      <label
        >周期系数<input v-model="draft.cycle" type="number" min=".01" max="10" step=".01" required
      /></label>
      <label
        >增长系数<input v-model="draft.growth" type="number" min=".01" max="10" step=".01" required
      /></label>
      <label
        >起订量（件）<input v-model="draft.moq" type="number" min="1" max="100000" required
      /></label>
      <label
        >上限倍数<input v-model="draft.cap" type="number" min=".01" max="10" step=".01" required
      /></label>
    </form>
    <template #footer
      ><button @click="draft = undefined" :disabled="store.busy">取消</button
      ><button class="primary" form="rule" :disabled="store.busy">保存规则</button></template
    ></Modal
  >
</template>
