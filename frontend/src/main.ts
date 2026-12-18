import { createApp } from 'vue';
import dayjs from 'dayjs';
import 'dayjs/locale/zh-cn';
import 'ant-design-vue/dist/reset.css';
import '@helix/integrated-table/style.css';
import '@helix/user-access/style.css';
import './shared/styles/main.css';
import App from './App.vue';
import { pinia } from './app/pinia';
import { installGuards } from './app/guards';
import { router } from './router';

dayjs.locale('zh-cn');

const app = createApp(App);
app.use(pinia);
installGuards();
app.use(router);
app.mount('#app');
