import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router';
import { userAccessRoutes } from '@helix/user-access';

const routes: RouteRecordRaw[] = [
  { path: '/', redirect: '/warehouse' },
  {
    path: '/warehouse',
    name: 'warehouse',
    component: () => import('../features/warehouse/pages/WarehousePage.vue'),
    meta: { menuGroup: 'menu:warehouse', title: '仓库管理' },
  },
  {
    path: '/stock-records',
    name: 'stock-records',
    component: () => import('../features/warehouse/pages/StockRecordsPage.vue'),
    meta: { menuGroup: 'menu:stock-records', title: '台账管理' },
  },
  // 登录、改密、禁用页以及人员/角色/权限组页面直接复用用户权限 SDK。
  ...userAccessRoutes,
  { path: '/:pathMatch(.*)*', redirect: '/warehouse' },
];

export const router = createRouter({
  history: createWebHistory(),
  routes,
});
