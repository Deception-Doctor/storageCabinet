<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue';
import type { TablePaginationConfig } from 'ant-design-vue';
import { Tag } from 'ant-design-vue';
import {
  IntegratedSearchPanel, IntegratedTable, IntegratedToolbarRefresh, SearchSelect, SearchTextInput,
  createIntegratedPagination, updateIntegratedPagination,
  type IntegratedTableColumns,
} from '@helix/integrated-table';
import { formatDateTime, formatMoney } from '../../../shared/lib/format';
import { getStockRecordPage, type StockRecordRow } from '../api/materials';

const rows = ref<StockRecordRow[]>([]);
const loading = ref(false);
const filters = reactive({ keyword: '', bizType: undefined as string | undefined });
const pagination = ref(createIntegratedPagination());

const bizTypeOptions = [
  { label: '入库', value: 'IN' },
  { label: '出库', value: 'OUT' },
];

const columns: IntegratedTableColumns<StockRecordRow> = [
  { key: 'operateTime', title: '操作时间', width: 170 },
  { key: 'bizType', title: '类型', width: 90 },
  { key: 'materialName', title: '物料名称', dataIndex: 'materialName', width: 180, ellipsis: true },
  { key: 'materialType', title: '物料类型', dataIndex: 'materialType', width: 120, ellipsis: true },
  { key: 'quantity', title: '数量', dataIndex: 'quantity', width: 100 },
  { key: 'unitPrice', title: '单价', width: 110 },
  { key: 'totalPrice', title: '金额(元)', width: 130 },
  { key: 'operator', title: '操作人', dataIndex: 'operator', width: 120, ellipsis: true },
  { key: 'customer', title: '客户', width: 160, ellipsis: true },
  { key: 'supplier', title: '供应商', width: 160, ellipsis: true },
  { key: 'location', title: '物料位置', width: 160, ellipsis: true },
];

async function load() {
  loading.value = true;
  try {
    const page = await getStockRecordPage({
      keyword: filters.keyword.trim() || undefined,
      bizType: filters.bizType || undefined,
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
    // 拦截器已统一提示，这里保留上一次列表。
  } finally {
    loading.value = false;
  }
}

function handleSearch() {
  pagination.value = { ...pagination.value, current: 1 };
  void load();
}

function handleReset() {
  filters.keyword = '';
  filters.bizType = undefined;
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

onMounted(() => {
  void load();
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
          <SearchSelect v-model="filters.bizType" label="业务类型" :options="bizTypeOptions" placeholder="全部" />
        </IntegratedSearchPanel>
      </template>
      <template #toolbar>
        <IntegratedToolbarRefresh :loading="loading" @refresh="load" />
      </template>
      <template #bodyCell="{ column, record }">
        <template v-if="column.key === 'operateTime'">{{ formatDateTime(record.operateTime) }}</template>
        <template v-else-if="column.key === 'bizType'">
          <Tag :color="record.bizType === 'IN' ? 'green' : 'orange'">
            {{ record.bizType === 'IN' ? '入库' : '出库' }}
          </Tag>
        </template>
        <template v-else-if="column.key === 'unitPrice'">{{ formatMoney(record.unitPrice) }}</template>
        <template v-else-if="column.key === 'totalPrice'">{{ formatMoney(record.totalPrice) }}</template>
        <template v-else-if="column.key === 'customer'">{{ record.customer || '—' }}</template>
        <template v-else-if="column.key === 'supplier'">{{ record.supplier || '—' }}</template>
        <template v-else-if="column.key === 'location'">{{ record.location || '—' }}</template>
      </template>
    </IntegratedTable>
  </div>
</template>
