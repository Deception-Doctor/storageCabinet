<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue';
import {
  DatePicker, Form, FormItem, Input, InputNumber, Modal, message, type FormInstance,
} from 'ant-design-vue';
import dayjs from 'dayjs';
import { attempt } from '../../../shared/lib/attempt';
import { stockIn, type MaterialRow } from '../api/materials';

const props = defineProps<{
  open: boolean;
  material?: MaterialRow | null;
  defaultUser: string;
}>();
const emit = defineEmits<{
  'update:open': [value: boolean];
  success: [];
}>();

const formRef = ref<FormInstance>();
const saving = ref(false);
const locked = computed(() => Boolean(props.material));
const form = reactive({
  name: '',
  type: '',
  quantity: 1 as number | undefined,
  unitPrice: undefined as number | undefined,
  lastInTime: '',
  lastInUser: '',
  location: '',
  supplier: '',
});

/** 行内入库时名称和类型预填并锁定，避免把已存在物料当成新建。 */
function reset() {
  Object.assign(form, {
    name: props.material?.name ?? '',
    type: props.material?.type ?? '',
    quantity: 1,
    unitPrice: props.material?.unitPrice ?? undefined,
    lastInTime: dayjs().format('YYYY-MM-DDTHH:mm:ss'),
    lastInUser: props.defaultUser,
    location: props.material?.location ?? '',
    supplier: props.material?.supplier ?? '',
  });
}

watch(() => props.open, (open) => {
  if (open) {
    reset();
    void formRef.value?.clearValidate();
  }
});

/** 总价格由单价与数量实时计算，只读展示。 */
const totalPrice = computed(() => {
  if (form.unitPrice == null || !Number.isFinite(form.unitPrice)) return '—';
  return (form.unitPrice * (form.quantity || 0)).toFixed(2);
});

async function submit() {
  if (saving.value) return;
  try {
    await formRef.value?.validate();
  } catch {
    return;
  }
  saving.value = true;
  const ok = await attempt(stockIn({
    name: form.name.trim(),
    type: form.type.trim(),
    quantity: form.quantity ?? 1,
    unitPrice: form.unitPrice ?? null,
    lastInTime: form.lastInTime,
    lastInUser: form.lastInUser.trim(),
    location: form.location.trim() || null,
    supplier: form.supplier.trim() || null,
  }));
  saving.value = false;
  if (!ok) return;
  message.success('入库成功');
  emit('update:open', false);
  emit('success');
}

function cancel() {
  if (!saving.value) emit('update:open', false);
}
</script>

<template>
  <Modal
    :open="open"
    :title="locked ? '物料入库' : '新增入库'"
    :width="640"
    :confirm-loading="saving"
    :closable="!saving"
    :cancel-button-props="{ disabled: saving }"
    :mask-closable="false"
    :keyboard="!saving"
    destroy-on-close
    ok-text="确认入库"
    cancel-text="取消"
    @ok="submit"
    @cancel="cancel"
  >
    <Form ref="formRef" :model="form" layout="vertical">
      <FormItem
        label="物料名称"
        name="name"
        :rules="[{ required: true, whitespace: true, message: '请输入物料名称' }, { max: 128, message: '名称最多128个字符' }]"
      >
        <Input v-model:value="form.name" :disabled="locked || saving" :maxlength="128" placeholder="请输入物料名称" />
      </FormItem>
      <FormItem
        label="物料类型"
        name="type"
        :rules="[{ required: true, whitespace: true, message: '请输入物料类型' }, { max: 64, message: '类型最多64个字符' }]"
      >
        <Input v-model:value="form.type" :disabled="locked || saving" :maxlength="64" placeholder="名称与类型共同确定唯一物料" />
      </FormItem>
      <FormItem
        label="入库数量"
        name="quantity"
        :rules="[{ required: true, message: '请输入入库数量' }]"
      >
        <InputNumber v-model:value="form.quantity" :min="1" :precision="0" :disabled="saving" style="width: 100%" />
      </FormItem>
      <FormItem label="单价（元）" name="unitPrice" extra="留空表示不维护单价，总价格同步为空。">
        <InputNumber v-model:value="form.unitPrice" :min="0" :precision="2" :disabled="saving" style="width: 100%" />
      </FormItem>
      <FormItem label="总价格（元）">
        <Input :value="totalPrice" disabled />
      </FormItem>
      <FormItem
        label="入库时间"
        name="lastInTime"
        :rules="[{ required: true, message: '请选择入库时间' }]"
      >
        <DatePicker
          v-model:value="form.lastInTime"
          show-time
          value-format="YYYY-MM-DDTHH:mm:ss"
          :disabled="saving"
          style="width: 100%"
        />
      </FormItem>
      <FormItem
        label="入库人"
        name="lastInUser"
        :rules="[{ required: true, whitespace: true, message: '请输入入库人' }, { max: 64, message: '入库人最多64个字符' }]"
      >
        <Input v-model:value="form.lastInUser" :disabled="saving" :maxlength="64" />
      </FormItem>
      <FormItem label="物料位置" name="location">
        <Input v-model:value="form.location" :disabled="saving" :maxlength="255" />
      </FormItem>
      <FormItem label="供应商" name="supplier">
        <Input v-model:value="form.supplier" :disabled="saving" :maxlength="255" />
      </FormItem>
    </Form>
  </Modal>
</template>
