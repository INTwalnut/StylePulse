import { createApp } from 'vue'
import { createPinia } from 'pinia'
import { createRouter, createWebHashHistory } from 'vue-router'
import App from './App.vue'
import Overview from './Overview.vue'
import Catalog from './Catalog.vue'
import Orders from './Orders.vue'
import Capacity from './Capacity.vue'
import Rules from './Rules.vue'
import Review from './Review.vue'
import './style.css'

const router = createRouter({
  history: createWebHashHistory(),
  routes: [
    { path: '/', component: Overview, meta: { title: '运营总览' } },
    { path: '/styles', component: Catalog, meta: { title: '款式管理' } },
    { path: '/decisions', component: Orders, meta: { title: '返单决策' } },
    { path: '/capacity', component: Capacity, meta: { title: '产能排期' } },
    { path: '/rules', component: Rules, meta: { title: '规则配置' } },
    { path: '/review', component: Review, meta: { title: '决策复盘' } },
    { path: '/:pathMatch(.*)*', redirect: '/' },
  ],
  scrollBehavior: () => ({ top: 0 }),
})
router.afterEach((to) => (document.title = String(to.meta.title) + ' · StylePulse'))
createApp(App).use(createPinia()).use(router).mount('#app')
