import { fileURLToPath, URL } from 'node:url';
import vue from '@vitejs/plugin-vue';
import { defineConfig } from 'vite';

/**
 * 直接引用 helix 仓库里的 SDK 源码。
 * 不走 npm 的 file: 依赖：user-access 的 package.json 在 devDependencies 里写了 workspace:*，
 * npm 会把 file: 链接包当工作区展开，遇到该协议直接 EUNSUPPORTEDPROTOCOL。
 */
const sdk = (name: string) => fileURLToPath(new URL(`../../helix/SDK/FRONTEND/${name}`, import.meta.url));

const backend = () => ({
  target: 'http://127.0.0.1:8081',
  changeOrigin: true,
  timeout: 60_000,
  proxyTimeout: 60_000,
});

export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@helix/integrated-table': sdk('integrated-table'),
      '@helix/user-access': sdk('user-access'),
    },
    // SDK 位于工程之外，固定用本应用的依赖，避免加载到第二份 Vue。
    dedupe: ['vue', 'pinia', 'vue-router', 'ant-design-vue', '@ant-design/icons-vue', 'dayjs'],
  },
  // SDK 直接提供 Vue 源码，由 Vue 插件处理，不参与依赖预打包。
  optimizeDeps: { exclude: ['@helix/integrated-table', '@helix/user-access'] },
  server: {
    host: '127.0.0.1',
    port: 5174,
    fs: {
      // 开发服务器默认只允许工程根目录，SDK 在仓库外需显式放行。
      allow: [fileURLToPath(new URL('.', import.meta.url)), sdk('')],
    },
    proxy: {
      '/ui': backend(),
      '/api': backend(),
    },
  },
});
