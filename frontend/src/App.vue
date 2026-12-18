<script setup lang="ts">
import { computed } from 'vue';
import { RouterView, useRoute } from 'vue-router';
import { ConfigProvider } from 'ant-design-vue';
import zhCN from 'ant-design-vue/es/locale/zh_CN';
import AppLayout from './app/components/AppLayout.vue';

const route = useRoute();
const bare = computed(() => ['login', 'change-password', 'forbidden'].includes(String(route.name)));
</script>

<template>
  <ConfigProvider :locale="zhCN" :auto-insert-space-in-button="false">
    <AppLayout v-if="!bare" />
    <RouterView v-else />
  </ConfigProvider>
</template>
