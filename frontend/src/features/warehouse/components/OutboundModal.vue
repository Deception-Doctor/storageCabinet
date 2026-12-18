<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue';
import {
  DatePicker, Form, FormItem, Input, InputNumber, Modal, message, type FormInstance,
} from 'ant-design-vue';
import dayjs from 'dayjs';
import { attempt } from '../../../shared/lib/attempt';
import { stockOut, type MaterialRow } from '../api/materials';

const props = defineProps<{
  open: boolean;
  material: MaterialRow | null;
  defaultUser: string;
}>();
const emit = defineEmits<{
  'update:open': [value: boolean];
  success: [];
}>();

const formRef = ref<FormInstance>();
const saving = ref(false);
const stock = computed(() => props.material?.quantity ?? 0);
const form = reactive({
  quantity: undefined as number | undefined,
  lastOutTime: '',
  lastOutUser: '',
  customer: '',
});

/** 数量超过当前库存时即时提示，提交前就拦住。 */
const exceeded = computed(() => form.quantity != null && form.quantity > stock.value);

function reset() {
  Object.assign(form, {
    quantity: null,
    lastOutTime: dayjs().format('YYYY-MM-DDTHH:mm:ss'),
    lastOutUser: props.defaultUser,
    customer: '',
  });
}

watch(() => props.open, (open) => {
  if (open) {
    reset();
    void formRef.value?.clearValidate();
  }
});

async function submit() {
  if (saving.value || !props.material) return;
  try {
    await formRef.value?.validate();
  } catch {
    return;
  }
  if (exceeded.value) return;
  saving.value = true;
  const ok = await attempt(stockOut(props.material.id, {
    quantity: form.quantity ?? 0,
    lastOutTime: form.lastOutTime,
    lastOutUser: form.lastOutUser.trim(),
    customer: form.customer.trim() || null,
  }));
  saving.value = false;
  if (!ok) return;
  message.success('出库成功');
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
    title="物料出库"
    :width="600"
    :confirm-loading="saving"
    :closable="!saving"
    :cancel-button-props="{ disabled: saving }"
    :mask-closable="false"
    :keyboard="!saving"
    destroy-on-close
    ok-text="确认出库"
    cancel-text="取消"
    @ok="submit"
    @cancel="cancel"
  >
    <Form ref="formRef" :model="form" layout="vertical">
      <FormItem label="物料名称">
        <Input :value="material?.name ?? ''" disabled />
      </FormItem>
      <FormItem label="当前库存">
        <Input :value="`${stock} ${material?.type ?? ''}`.trim()" disabled />
      </FormItem>
      <FormItem
        label="出库数量"
        name="quantity"
        :validate-status="exceeded ? 'error' : undefined"
        :help="exceeded ? `出库数量不能超过当前库存 ${stock}` : undefined"
        :rules="[{ required: true, message: '请输入出库数量' }]"
      >
        <InputNumber v-model:value="form.quantity" :min="1" :precision="0" :disabled="saving" style="width: 100%" />
      </FormItem>
      <FormItem
        label="出库时间"
        name="lastOutTime"
        :rules="[{ required: true, message: '请选择出库时间' }]"
      >
        <DatePicker
          v-model:value="form.lastOutTime"
          show-time
          value-format="YYYY-MM-DDTHH:mm:ss"
          :disabled="saving"
          style="width: 100%"
        />
      </FormItem>
      <FormItem
        label="出库人"
        name="lastOutUser"
        :rules="[{ required: true, whitespace: true, message: '请输入出库人' }, { max: 64, message: '出库人最多64个字符' }]"
      >
        <Input v-model:value="form.lastOutUser" :disabled="saving" :maxlength="64" />
      </FormItem>
      <FormItem label="客户" name="customer">
        <Input v-model:value="form.customer" :disabled="saving" :maxlength="255" placeholder="出库客户，记入台账" />
      </FormItem>
    </Form>
  </Modal>
</template>
