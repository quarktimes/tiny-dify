<template>
  <el-dialog
    v-model="visible"
    :title="isEdit ? ('编辑' + ' ' + title) : ('新建' + ' ' + title)"
    :width="width"
    :close-on-click-modal="false"
    :destroy-on-close="true"
    @closed="handleClosed"
  >
    <el-form
      ref="formRef"
      :model="formData"
      :rules="rules"
      label-width="100px"
      @submit.prevent="handleSubmit"
    >
      <slot :form="formData" :is-edit="isEdit" />
    </el-form>

    <template #footer>
      <el-button class="btn-outline" @click="visible = false">取消</el-button>
      <el-button class="btn-gradient" :loading="loading" @click="handleSubmit">
        确定{{ loading ? '' : '' }}
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { ref, computed, watch } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'

const props = withDefaults(defineProps<{
  title: string
  width?: string | number
  rules?: FormRules
  modelValue: boolean
}>(), {
  width: '520px',
})

const emit = defineEmits<{
  'update:modelValue': [value: boolean]
  submit: [data: Record<string, any>]
}>()

const formRef = ref<FormInstance>()
const formData = ref<Record<string, any>>({})
const loading = ref(false)
const isEdit = ref(false)

const visible = computed({
  get: () => props.modelValue,
  set: (val) => emit('update:modelValue', val),
})

watch(visible, (val) => {
  if (val) return
  // dialog closing — reset after animation completes
  setTimeout(() => {
    if (!visible.value) {
      loading.value = false
      isEdit.value = false
    }
  }, 200)
})

function handleClosed() {
  formData.value = {}
  formRef.value?.resetFields()
}

function open(data?: Record<string, any>) {
  isEdit.value = !!data
  formData.value = data ? { ...data } : {}
  loading.value = false
  visible.value = true
}

async function handleSubmit() {
  if (loading.value) return
  try {
    await formRef.value?.validate()
  } catch {
    return
  }
  loading.value = true
  emit('submit', formData.value)
}

defineExpose({ open })
</script>

<style scoped>
.el-dialog :deep(.el-dialog__header) {
  margin-right: 0;
  padding: 20px 24px 0;
  font-weight: var(--weight-semibold);
}

.el-dialog :deep(.el-dialog__body) {
  padding: 20px 24px;
}

.el-dialog :deep(.el-dialog__footer) {
  padding: 0 24px 20px;
  border-top: none;
}
</style>
