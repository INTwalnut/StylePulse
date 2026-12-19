import axios from 'axios'
import { computed, ref } from 'vue'
import { defineStore } from 'pinia'

export interface Sku {
  skuId: number
  colorCode: string
  sizeCode: string
  availableStock: number
  recentSales: number
}
export interface Diagnosis {
  suggestedQty: number
  matchedRuleCode: string | null
  ruleVersion: number | null
  reason: string | null
  sellThroughRate: number
  dos: number
  brokenSizeRate: number
  healthScore: number
  belowMoq: boolean
}
export interface Style {
  detail: {
    styleId: number
    styleCode: string
    launchDate: string
    stageLabel: string
    stage: string
    skus: Sku[]
    categoryId: number
    priceBand: string
    firstOrderQty: number
    version: number
  }
  diagnosis: Diagnosis
  windowSales: number
  formula: string | null
  moq: number
  canOpen: boolean
  buckets: Record<string, number>
}
export interface Decision {
  id: number
  styleId: number
  round: number
  status: string
  totalQty: number
  ruleCode: string
  ruleVersion: number
  source: string
  items: { skuId: number; color: string; size: string; qty: number }[]
}
export interface Hold {
  id: string
  decisionId: number | null
  qty: number
  status: string
  expireAt: string | null
}
export interface Slot {
  date: string
  factoryId: number
  lineId: number
  total: number
  holds: Hold[]
}
export interface Rule {
  id: number
  code: string
  version: number
  priority: number
  enabled: boolean
  cycle: number
  growth: number
  moq: number
  cap: number
  categories: number[]
  bands: string[]
  ageMin: number
  ageMax: number
  dosMin: number
  dosMax: number
  sellMin: number
  sellMax: number
}
export interface Board {
  asOf: number
  zone: string
  today: string
  demo: boolean
  styles: Style[]
  decisions: Decision[]
  slots: Slot[]
  rules: Rule[]
}
export interface Comparison {
  diffQty: number
  diffRate: number
  review: boolean
}
export const names: Record<string, string> = {
  PENDING_REVIEW: '待审批',
  APPROVED: '已批准',
  PENDING_CAPACITY: '待产能',
  REJECTED: '已驳回',
  DISPATCHED: '已下发',
  IN_PRODUCTION: '生产中',
  ARRIVED: '已到仓',
  CANCELLED: '已撤回',
  CLOSED: '已关闭',
  CONFIRMED: '已确认',
  RESERVED: '已预占',
  RELEASED: '已释放',
  LOW: '低价带',
  MID: '中价带',
  HIGH: '高价带',
  BLACK: '黑色',
  GREY: '灰色',
  BEIGE: '米色',
  'RT-HOT-001': '爆款快追',
  'RT-STD-002': '标准返单',
  'RT-SLOW-003': '慢销控制',
}
export const label = (s: string) => names[s] || s
export const stock = (s: Style) => s.detail.skus.reduce((a, b) => a + b.availableStock, 0)
export const fmt = (n: number) => n.toLocaleString('zh-CN', { maximumFractionDigits: 1 })
export const pct = (n: number) => fmt(100 * n) + '%'
export const sales = (s: Style) => s.windowSales
export const total = (rows: number[]) => rows.reduce((a, b) => a + b, 0)
export const held = (s: Slot, status: string) =>
  total(s.holds.filter((h) => h.status === status).map((h) => h.qty))
export const free = (s: Slot) => s.total - held(s, 'CONFIRMED') - held(s, 'RESERVED')
export const ruleLabel = (s: Style) =>
  s.diagnosis.matchedRuleCode ? label(s.diagnosis.matchedRuleCode) : '未命中'
export const saleId = () => 'web-' + Date.now() + '-' + Math.random().toString(36).slice(2, 10)
export async function request<T>(path: string, body?: unknown, method?: string): Promise<T> {
  try {
    const { data } = await axios.request<{ code: string; msg: string; data: T }>({
      url: '/api' + path,
      method: method || (body ? 'post' : 'get'),
      data: body,
      timeout: 15000,
    })
    if (data.code !== '0') throw Error(data.msg || '服务返回异常，请检查接口')
    return data.data
  } catch (e) {
    if (axios.isAxiosError(e))
      throw Error(e.response?.data?.msg || '连接失败或请求超时，请刷新并核对结果')
    throw e
  }
}

export const useBoard = defineStore('board', () => {
  const board = ref<Board>()
  const busy = ref(false),
    error = ref(''),
    loading = ref(false),
    notice = ref(''),
    failed = ref(false)
  const styles = computed(() => board.value?.styles ?? [])
  const orders = computed(() => board.value?.decisions ?? [])
  const slots = computed(() => board.value?.slots ?? [])
  const pending = computed(() => orders.value.filter((o) => o.status === 'PENDING_REVIEW'))
  const styleBy = (id: number) => styles.value.find((s) => s.detail.styleId === id)
  const active = (id: number) =>
    orders.value.find(
      (o) =>
        o.styleId === id &&
        ['APPROVED', 'DISPATCHED', 'IN_PRODUCTION', 'PENDING_REVIEW', 'PENDING_CAPACITY'].includes(
          o.status,
        ),
    )
  let timer: number,
    sequence = 0
  function toast(msg: string, isError = false) {
    failed.value = isError
    notice.value = msg
    clearTimeout(timer)
    timer = window.setTimeout(() => (notice.value = ''), isError ? 6500 : 3600)
  }
  async function refresh() {
    const version = ++sequence
    loading.value = true
    try {
      const next = await request<Board>('/workbench')
      if (sequence === version) {
        board.value = next
        error.value = ''
      }
    } catch (e) {
      if (sequence === version) error.value = (e as Error).message
    } finally {
      if (sequence === version) loading.value = false
    }
  }
  async function perform<T>(operation: () => Promise<T>, success: (data: T) => void) {
    if (busy.value) return
    if (error.value) {
      toast('连接异常，请刷新数据后再操作', true)
      return
    }
    notice.value = ''
    busy.value = true
    try {
      const data = await operation()
      await refresh()
      success(data)
    } catch (e) {
      toast((e as Error).message, true)
      await refresh()
    } finally {
      busy.value = false
    }
  }
  return {
    board,
    busy,
    error,
    loading,
    notice,
    failed,
    styles,
    orders,
    slots,
    pending,
    styleBy,
    active,
    refresh,
    toast,
    perform,
  }
})
