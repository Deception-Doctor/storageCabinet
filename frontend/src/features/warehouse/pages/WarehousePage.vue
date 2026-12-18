<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue';
import type { TablePaginationConfig } from 'ant-design-vue';
import { ExportOutlined, ImportOutlined, PlusOutlined, ProfileOutlined } from '@ant-design/icons-vue';
import {
  INTEGRATED_ACTION_COLUMN_WIDTH, IntegratedActionGroup, IntegratedSearchPanel, IntegratedTable,
  IntegratedToolbarButton, IntegratedToolbarRefresh, SearchSelect, SearchTextInput,
  createIntegratedPagination, updateIntegratedPagination,
  type IntegratedActionItem, type IntegratedTableColumns,
} from '@helix/integrated-table';
import { useAuthStore } from '../../auth/stores/auth';
import { formatDateTime, formatMoney } from '../../../shared/lib/format';
import { getMaterialPage, getMaterialTypes, type MaterialRow } from '../api/materials';
import InboundModal from '../components/InboundModal.vue';
import OutboundModal from '../components/OutboundModal.vue';
import RecordsDrawer from '../components/RecordsDrawer.vue';

const auth = useAuthStore();
const canIn = computed(() => auth.can('warehouse:in'));
const canOut = computed(() => auth.can('warehouse:out'));
const defaultUser = computed(() => auth.user?.name || auth.user?.username || '');

const rows = ref<MaterialRow[]>([]);
const loading = ref(false);
const filters = reactive({ keyword: '', type: undefined as string | undefined });
const typeOptions = ref<{ label: string; value: string }[]>([]);
const pagination = ref(createIntegratedPagination());

const inboundOpen = ref(false);
const outboundOpen = ref(false);
const recordsOpen = ref(false);
const selected = ref<MaterialRow | null>(null);

const columns: IntegratedTableColumns<MaterialRow> = [
  { key: 'name', title: '物料名称', dataIndex: 'name', width: 180, ellipsis: true },
  { key: 'type', title: '类型', dataIndex: 'type', width: 120, ellipsis: true },
  { key: 'quantity', title: '数量', dataIndex: 'quantity', width: 100 },
  { key: 'unitPrice', title: '单价', width: 110 },
  { key: 'lastInTime', title: '入库时间', width: 170 },
  { key: 'lastInUser', title: '入库人', dataIndex: 'lastInUser', width: 120, ellipsis: true },
  { key: 'totalPrice', title: '总价格(元)', width: 130 },
  { key: 'lastOutTime', title: '出库时间', width: 170 },
  { key: 'lastOutUser', title: '出库人', width: 120, ellipsis: true },
  { key: 'location', title: '物料位置', width: 160, ellipsis: true },
  { key: 'supplier', title: '供应商', width: 160, ellipsis: true },
  { fixed: 'right', key: 'action', title: '操作', width: INTEGRATED_ACTION_COLUMN_WIDTH },
];

async function load() {
  loading.value = true;
  try {
    const page = await getMaterialPage({
      keyword: filters.keyword.trim() || undefined,
      type: filters.type || undefined,
      page: Number(pagination.value.current ?? 1),
      pageSize: Number(pagination.value.pageSize ?? 20),
    });
    rows.value = page.records;
    pagination.value = {
      ...pagination.value,
      current: page.pageNum,
      pageSize: page.pageSize,
      total: page.total,
    };
  } catch {
    // 拦截器已统一提示，这里保留上一次列表，避免闪空。
  } finally {
    loading.value = false;
  }
}

async function loadTypes() {
  try {
    typeOptions.value = (await getMaterialTypes()).map((type) => ({ label: type, value: type }));
  } catch {
    // 类型下拉失败不影响主列表。
  }
}

function handleSearch() {
  pagination.value = { ...pagination.value, current: 1 };
  void load();
}

function handleReset() {
  filters.keyword = '';
  filters.type = undefined;
  handleSearch();
}

function handleTableChange(next: TablePaginationConfig) {
  const previous = {
    current: pagination.value.current ?? 1,
    pageSize: pagination.value.pageSize ?? 20,
    total: pagination.value.total ?? 0,
  };
  pagination.value = { ...pagination.value, ...updateIntegratedPagination(previous, next) };
  void load();
}

function openInbound(row?: MaterialRow) {
  selected.value = row ?? null;
  inboundOpen.value = true;
}

function openOutbound(row: MaterialRow) {
  selected.value = row;
  outboundOpen.value = true;
}

function openRecords(row: MaterialRow) {
  selected.value = row;
  recordsOpen.value = true;
}

function onChanged() {
  void load();
  void loadTypes();
}

/** 三个动作全部直接展示；无权限的动作不渲染，权限来自用户权限 SDK 的权限组。 */
function actions(row: MaterialRow): IntegratedActionItem[] {
  const items: IntegratedActionItem[] = [];
  if (canIn.value) {
    items.push({ key: 'in', label: '入库', icon: ImportOutlined, onClick: () => openInbound(row) });
  }
  if (canOut.value) {
    items.push({
      key: 'out', label: '出库', icon: ExportOutlined, disabled: row.quantity <= 0,
      onClick: () => openOutbound(row),
    });
  }
  items.push({ key: 'records', label: '台账', icon: ProfileOutlined, onClick: () => openRecords(row) });
  return items;
}

onMounted(() => {
  void load();
  void loadTypes();
});
</script>

<template>
  <div class="table-page">
    <IntegratedTable
      :columns="columns"
      :data-source="rows"
      :loading="loading"
      :pagination="pagination"
      row-key="id"
      @change="handleTableChange"
    >
      <template #search>
        <IntegratedSearchPanel :loading="loading" @search="handleSearch" @reset="handleReset">
          <SearchTextInput v-model="filters.keyword" label="物料名称" placeholder="输入名称搜索" />
          <SearchSelect v-model="filters.type" label="物料类型" :options="typeOptions" placeholder="全部类型" />
        </IntegratedSearchPanel>
      </template>
      <template #toolbar>
        <IntegratedToolbarButton v-if="canIn" :disabled="loading" @click="openInbound()">
          <template #icon><PlusOutlined /></template>入库
        </IntegratedToolbarButton>
        <IntegratedToolbarRefresh :loading="loading" @refresh="load" />
      </template>
      <template #bodyCell="{ column, record }">
        <template v-if="column.key === 'unitPrice'">{{ formatMoney(record.unitPrice) }}</template>
        <template v-else-if="column.key === 'totalPrice'">{{ formatMoney(record.totalPrice) }}</template>
        <template v-else-if="column.key === 'lastInTime'">{{ formatDateTime(record.lastInTime) }}</template>
        <template v-else-if="column.key === 'lastOutTime'">{{ formatDateTime(record.lastOutTime) }}</template>
        <template v-else-if="column.key === 'lastOutUser'">{{ record.lastOutUser || '—' }}</template>
        <template v-else-if="column.key === 'location'">{{ record.location || '—' }}</template>
        <template v-else-if="column.key === 'supplier'">{{ record.supplier || '—' }}</template>
        <IntegratedActionGroup v-else-if="column.key === 'action'" :actions="actions(record)" />
      </template>
    </IntegratedTable>

    <InboundModal
      v-model:open="inboundOpen"
      :material="selected"
      :default-user="defaultUser"
      @success="onChanged"
    />
    <OutboundModal
      v-model:open="outboundOpen"
      :material="selected"
      :default-user="defaultUser"
      @success="onChanged"
    />
    <RecordsDrawer
      v-model:open="recordsOpen"
      :material-id="selected?.id ?? null"
      :material-name="selected?.name ?? ''"
    />
  </div>
</template>
