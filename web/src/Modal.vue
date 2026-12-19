<script setup lang="ts">
import { onMounted, ref, onBeforeUnmount } from 'vue'
import { X } from 'lucide-vue-next'
import { useBoard } from './api'
defineProps<{ title: string }>()
const emit = defineEmits<{ close: [] }>()
const el = ref<HTMLDialogElement>()
const store = useBoard()
function close() {
  if (!store.busy) emit('close')
}
onMounted(() => el.value?.showModal())
onBeforeUnmount(() => el.value?.close())
</script>
<template>
  <Teleport to="body">
    <dialog
      ref="el"
      :aria-label="title"
      @keydown.esc.prevent="close"
      @cancel.prevent="close"
      @click.self="close"
    >
      <section class="modal">
        <header class="row">
          <h2>{{ title }}</h2>
          <button aria-label="关闭" class="icon" @click="close"><X /></button>
        </header>
        <div class="modal-body"><slot /></div>
        <div v-if="store.failed && store.notice" class="alert bad" role="alert">{{ store.notice }}</div>
        <footer v-if="$slots.footer"><slot name="footer" /></footer>
      </section>
    </dialog>
  </Teleport>
</template>
