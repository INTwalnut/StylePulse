<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import {
  LayoutDashboard,
  Shirt,
  ClipboardList,
  Factory,
  SlidersHorizontal,
  ChartPie,
  Menu,
  PanelLeft,
  RefreshCw,
  CircleHelp,
  Plus,
  CheckCircle2,
  CircleAlert,
  ChevronRight,
  BookOpen,
  CalendarDays,
  X,
} from 'lucide-vue-next'
import Modal from './Modal.vue'
import SaleForm from './SaleForm.vue'
import { useBoard } from './api'
const store = useBoard(),
  route = useRoute()
const groups = [
  {
    label: '工作台',
    items: [
      ['/', '运营总览', LayoutDashboard],
      ['/styles', '款式管理', Shirt],
      ['/decisions', '返单决策', ClipboardList],
      ['/capacity', '产能排期', Factory],
    ],
  },
  {
    label: '策略与分析',
    items: [
      ['/rules', '规则配置', SlidersHorizontal],
      ['/review', '决策复盘', ChartPie],
    ],
  },
] as const
const drawer = ref(false),
  compact = ref(false),
  help = ref(false),
  sale = ref(false)
watch(
  () => route.path,
  () => {
    drawer.value = false
  },
)
onMounted(store.refresh)
function openGuide() {
  help.value = true
  drawer.value = false
}
</script>
<template>
  <div class="shell" :class="{ compact, drawer }">
    <div v-if="drawer" class="veil" @click="drawer = false"></div>
    <aside>
      <router-link class="brand" to="/"><img src="/mark.svg" alt="" /><b>StylePulse</b></router-link>
      <nav v-for="group in groups" :key="group.label">
        <small>{{ group.label }}</small>
        <router-link
          v-for="[path, name, Icon] in group.items"
          :key="path"
          :to="path"
          :title="name"
          @click="drawer = false"
        >
          <component :is="Icon" /><span>{{ name }}</span
          ><em v-if="path === '/decisions' && store.pending.length">{{ store.pending.length }}</em>
        </router-link>
      </nav>
      <div class="side-end">
        <button
          class="guide"
          @click="openGuide"
          title="操作指南"
        >
          <BookOpen /><span>操作指南</span><ChevronRight />
        </button>
        <div class="user">
          <b>运</b>
          <div>
            运营工作台<small>{{ store.board?.demo ? '演示环境' : '本地环境' }} · 模拟工厂</small>
          </div>
        </div>
      </div>
    </aside>
    <main>
      <header class="top row">
        <div class="inline">
          <button class="icon mobile" aria-label="展开导航" @click="drawer = true"><Menu /></button>
          <button class="icon desktop" aria-label="收放导航" @click="compact = !compact">
            <PanelLeft />
          </button>
          <span class="crumb">返单决策中心</span><ChevronRight class="crumb" /><strong>{{
            route.meta.title
          }}</strong>
        </div>
        <div class="inline tools">
          <span class="status" :class="{ offline: store.error }"
            ><i></i>{{ store.error ? '连接异常' : store.board ? '服务在线' : '连接中' }}</span
          >
          <button
            class="icon"
            aria-label="刷新数据"
            title="刷新数据"
            :disabled="store.loading || store.busy"
            @click="store.refresh"
          >
            <RefreshCw :class="{ spin: store.loading }" />
          </button>
          <button class="icon" aria-label="使用帮助" title="使用帮助" @click="help = true">
            <CircleHelp />
          </button>
        </div>
      </header>
      <div class="workspace">
        <div class="page-heading row">
          <h1>{{ route.meta.title }}</h1>
          <div class="inline">
            <span class="date" v-if="store.board"><CalendarDays />{{ store.board.today }}</span>
            <button
              v-if="['/', '/styles'].includes(route.path)"
              class="primary"
              :disabled="!store.board || !!store.error"
              @click="sale = true"
            >
              <Plus />录入销量
            </button>
          </div>
        </div>
        <div class="alert bad row" v-if="store.error">
          <span>{{ store.error }} {{ store.board ? '当前为上次读取的数据。' : '' }}</span
          ><button @click="store.refresh">重试</button>
        </div>
        <RouterView v-if="store.board" />
        <div v-else-if="store.loading" class="empty panel">正在加载运营数据…</div>
      </div>
    </main>
    <SaleForm v-if="sale" @close="sale = false" />
    <Modal v-if="help" title="操作指南" @close="help = false"
      ><div class="guidebook">
        <h3>01　查看款式诊断</h3>
        <p>
          进入款式管理，查看近 72 小时销量、库存和返单建议。空环境可给 1 号款录入 550
          件销量。演示环境已预置销量，无须重复录入。
        </p>
        <h3>02　创建与审批</h3>
        <p>
          在款式详情创建决策单，核对尺码分配后批准或驳回。批准后系统尝试预占 7 天后 1 号工厂 1
          号线的产能，并模拟下发指令。
        </p>
        <h3>03　查看排期与复盘</h3>
        <p>
          在产能排期查看凭证或确认预占。规则修改只影响后续计算。决策复盘可对比假设数量，不会实际开单。
        </p>
        <div class="alert">
          本项目用于本地演示，没有登录与权限控制。H2
          重启即重置，演示模式下销量也会重新生成。请勿录入真实生产数据。
        </div>
      </div></Modal
    >
    <div role="status" v-if="store.notice" class="toast" :class="{ bad: store.failed }">
      <component :is="store.failed ? CircleAlert : CheckCircle2" />{{ store.notice
      }}<button class="icon" aria-label="关闭提示" @click="store.notice = ''"><X /></button>
    </div>
  </div>
</template>
