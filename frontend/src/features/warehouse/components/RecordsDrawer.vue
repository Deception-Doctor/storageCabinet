<script setup lang="ts">
import { ref, watch } from 'vue';
import { Drawer, Empty, Spin, Tag } from 'ant-design-vue';
import { formatDateTime, formatMoney } from '../../../shared/lib/format';
import { getMaterialRecords, type StockRecordRow } from '../api/materials';

const props = defineProps<{
  open: boolean;
  materialId: number | null;
  materialName: string;
}>();
const emit = defineEmits<{
  'update:open': [value: boolean];
}>();

const records = ref<StockRecordRow[]>([]);
const loading = ref(false);

watch(() => props.open, async (open) => {
  if (!open || props.materialId == null) return;
  loading.value = true;
  try {
    records.value = await getMaterialRecords(props.materialId);
  } catch {
    records.value = [];
  } finally {
    loading.value = false;
  }
});
</script>

<template>
  <Drawer
    :open="open"
    :title="`台账 · ${materialName}`"
    :width="560"
    @close="emit('update:open', false)"
  >
    <Spin :spinning="loading">
      <Empty v-if="!loading && !records.length" description="暂无出入库记录" />
      <div v-else class="record-list">
        <article v-for="record in records" :key="record.id" class="record-item">
          <header class="record-head">
            <Tag :color="record.bizType === 'IN' ? 'green' : 'orange'">
              {{ record.bizType === 'IN' ? '入库' : '出库' }}
            </Tag>
            <span class="record-time">{{ formatDateTime(record.operateTime) }}</span>
            <span class="record-operator">{{ record.operator }}</span>
          </header>
          <div class="record-body">
            <span>数量 {{ record.quantity }}</span>
            <span>单价 {{ formatMoney(record.unitPrice) }}</span>
            <span>金额 {{ formatMoney(record.totalPrice) }}</span>
          </div>
          <div v-if="record.customer || record.supplier || record.location" class="record-meta">
            <span v-if="record.customer">客户：{{ record.customer }}</span>
            <span v-if="record.supplier">供应商：{{ record.supplier }}</span>
            <span v-if="record.location">位置：{{ record.location }}</span>
          </div>
        </article>
      </div>
    </Spin>
  </Drawer>
</template>

<style scoped>
.record-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.record-item {
  padding: 12px 14px;
  background: #fafafa;
  border: 1px solid #f0f0f0;
  border-radius: 8px;
}

.record-head {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  align-items: center;
}

.record-time {
  color: rgba(0, 0, 0, 0.65);
}

.record-operator {
  margin-left: auto;
  color: rgba(0, 0, 0, 0.88);
}

.record-body,
.record-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
  margin-top: 8px;
  font-size: 13px;
  color: rgba(0, 0, 0, 0.65);
}
</style>
