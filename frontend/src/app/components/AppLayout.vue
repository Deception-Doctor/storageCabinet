<script setup lang="ts">
import { computed, h } from 'vue';
import { RouterView, useRoute, useRouter } from 'vue-router';
import {
  Avatar, Dropdown, Layout, LayoutContent, LayoutHeader, LayoutSider, Menu,
} from 'ant-design-vue';
import { LogoutOutlined, UserOutlined } from '@ant-design/icons-vue';
import { useAuthStore } from '../../features/auth/stores/auth';
import { filterNavigation } from '../navigation';

const auth = useAuthStore();
const route = useRoute();
const router = useRouter();

const menus = computed(() => filterNavigation(auth.user?.groups ?? []));

const menuItems = computed(() => menus.value.flatMap((group) => {
  if (group.children.length === 1) {
    const child = group.children[0];
    return [{ key: child.to, label: child.label, icon: () => h(group.icon) }];
  }
  return [{
    key: group.id,
    label: group.label,
    icon: () => h(group.icon),
    children: group.children.map((child) => ({ key: child.to, label: child.label })),
  }];
}));

const userMenuItems = [{ key: 'logout', label: '退出登录', icon: () => h(LogoutOutlined) }];
const selectedKeys = computed(() => [route.path]);
const currentTitle = computed(() => String(route.meta.title ?? ''));
const userIcon = UserOutlined;

function handleMenuClick({ key }: { key: string | number }) {
  const path = String(key);
  if (path.startsWith('/')) void router.push(path);
}

async function logout() {
  await auth.logout();
  await router.replace({ name: 'login' });
}
</script>

<template>
  <Layout class="app-shell">
    <LayoutSider :width="216" class="app-sider" theme="light">
      <div class="app-brand">仓库管理</div>
      <Menu
        class="app-menu"
        mode="inline"
        :items="menuItems"
        :selected-keys="selectedKeys"
        @click="handleMenuClick"
      />
    </LayoutSider>
    <Layout>
      <LayoutHeader class="app-header">
        <span class="app-title">{{ currentTitle }}</span>
        <Dropdown :trigger="['click']">
          <button class="app-user" type="button">
            <Avatar :icon="userIcon" size="small" />
            <span>{{ auth.user?.name || auth.user?.username || '' }}</span>
          </button>
          <template #overlay>
            <Menu :items="userMenuItems" @click="logout" />
          </template>
        </Dropdown>
      </LayoutHeader>
      <LayoutContent class="app-content">
        <RouterView />
      </LayoutContent>
    </Layout>
  </Layout>
</template>
