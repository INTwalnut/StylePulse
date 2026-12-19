<script setup lang="ts">
import { computed } from 'vue'
import { label, type Style } from './api'
const props = defineProps<{ item: Style }>()
const garment = computed(() => {
  const color = props.item.detail.skus[0]?.colorCode
  return (
    (
      {
        BLACK: ['#292b33', '#13151b', '#eeeef1', '圆领短袖 T 恤'],
        BEIGE: ['#dbc4a3', '#b09977', '#f6f0e7', '针织开衫'],
        GREY: ['#9fa6b1', '#757e8d', '#edf1f4', '连帽卫衣'],
      } as Record<string, string[]>
    )[color] || ['#6e67a2', '#524871', '#ebe9fe', label(color)]
  )
})
</script>
<template>
  <span class="garment" :style="{ background: garment[2] }">
    <svg
      viewBox="0 0 64 64"
      :fill="garment[0]"
      :stroke="garment[1]"
      stroke-width=".9"
      stroke-linejoin="round"
      aria-hidden="true"
    >
      <g v-if="item.detail.styleId === 1">
        <path d="M24 9Q32 15 40 9L51 14L61 29L50 35L46 29L47 55Q32 58 17 55L18 29L14 35L3 29L13 14Z" />
        <path d="M23 10Q32 25 41 10M5 27L15 33M49 33L59 27M17 52Q31 55 47 52" fill="none" />
        <path
          d="M13 15L18 28L14 34L18 29L17 52L23 43L19 23Z M47 18L43 31L46 49L46 29L50 34Z"
          fill="#111"
          opacity=".28"
          stroke="none"
        />
      </g>
      <g v-else>
        <path v-if="item.detail.styleId === 3" d="M20 18C17 6 26 4 32 4S47 6 44 18L32 23Z" />
        <path
          d="M23 12L13 16Q8 20 7 34L5 51L13 53L19 33L17 56Q32 59 47 56L45 33L51 53L59 51L57 34Q56 20 51 16L41 12L32 20Z"
        />
        <path d="M6 48L14 50M50 50L58 48M17 52Q32 55 47 52M19 33L18 23M45 33L46 23" fill="none" />
        <g v-if="item.detail.styleId === 2">
          <path d="M23 12L32 31L41 12L32 17Z" fill="#f6f0e7" />
          <path d="M32 31V56" />
          <circle v-for="y in [34, 40, 46, 52]" cx="32" :cy="y" r=".95" fill="#fff" />
        </g>
        <g v-else>
          <path d="M27 37H37L42 46V50H22V46Z" />
          <path d="M26 15L27 30M38 15L37 30" stroke="white" />
        </g>
      </g></svg></span
  ><span class="garment-name"
    ><b>{{ garment[3] }}</b
    ><small>{{ item.detail.styleCode }}</small></span
  >
</template>
