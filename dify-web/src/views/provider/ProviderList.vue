<template>
  <div class="page-content">
    <div class="page-header">
      <div class="page-header-wrap">
        <h1 class="page-title">模型提供商管理</h1>
        <p class="page-desc">管理 LLM 提供商配置，支持 OpenAI、Claude、Gemini、Ollama 等</p>
      </div>
      <div class="page-actions">
        <el-button class="btn-gradient" @click="handleAdd">
          <el-icon><Plus /></el-icon>
          新增提供商
        </el-button>
      </div>
    </div>

    <DifyTable
      ref="tableRef"
      :columns="columns"
      :api="getProviderList"
      :page-size="pageSize"
    >
      <template #providerType="{ row }">
        <el-tag
          :type="row.providerType === 'OLLAMA' ? 'warning' : 'primary'"
          size="small"
          effect="plain"
          class="tag-type"
        >
          {{ row.providerType }}
        </el-tag>
      </template>

      <template #healthStatus="{ row }">
        <div class="health-cell">
          <el-tag
            :type="healthTagType(row.healthStatus)"
            size="small"
            effect="light"
          >
            {{ row.healthStatus || 'UNKNOWN' }}
          </el-tag>
          <span v-if="row.latencyMs != null" class="health-latency">
            {{ row.latencyMs }}ms
          </span>
        </div>
      </template>

      <template #modelCount="{ row }">
        <el-popover
          :visible="popoverVisible === row.id"
          placement="right"
          :width="240"
          trigger="manual"
        >
          <template #reference>
            <el-button
              link
              size="small"
              @click="toggleModelPopover(row)"
              :loading="loadingModelId === row.id"
            >
              {{ row.modelCount ?? 0 }}
            </el-button>
          </template>
          <div v-if="popoverModels.length" class="model-popover-list">
            <div v-for="m in popoverModels" :key="m.id" class="model-popover-item">
              <span class="model-name">{{ m.displayName }}</span>
              <span class="model-code">{{ m.modelCode }}</span>
            </div>
          </div>
          <div v-else class="model-popover-empty">暂无模型</div>
        </el-popover>
      </template>

      <template #enabled="{ row }">
        <el-tag
          :type="row.enabled ? 'success' : 'info'"
          size="small"
          :effect="row.enabled ? 'light' : 'plain'"
        >
          {{ row.enabled ? '启用' : '禁用' }}
        </el-tag>
      </template>

      <template #createdAt="{ row }">
        <span class="cell-mono">{{ row.createdAt }}</span>
      </template>

      <template #actions="{ row }">
        <el-button link size="small" @click="handleEdit(row)">编辑</el-button>
        <el-button
          link
          size="small"
          :loading="testingId === row.id"
          @click="handleTestConnection(row)"
        >
          连通性
        </el-button>
        <el-button link size="small" type="danger" @click="handleDelete(row)">删除</el-button>
      </template>
    </DifyTable>

    <DifyFormDialog
      v-model="dialogVisible"
      title="提供商"
      :rules="formRules"
      ref="dialogRef"
      @submit="handleSubmit"
    >
      <template #default="{ form }">
        <el-form-item label="名称" prop="name">
          <el-input v-model="form.name" placeholder="例如：OpenAI GPT-4o" />
        </el-form-item>
        <el-form-item label="类型" prop="type">
          <el-select v-model="form.type" placeholder="选择提供商" style="width: 100%">
            <el-option
              v-for="t in providerTypes"
              :key="t"
              :label="t"
              :value="t"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="API Key" prop="apiKey">
          <el-input
            v-model="form.apiKey"
            type="password"
            show-password
            placeholder="输入 API Key"
          />
        </el-form-item>
        <el-form-item label="Base URL" prop="baseUrl">
          <el-input v-model="form.baseUrl" placeholder="https://api.openai.com/v1" />
        </el-form-item>
        <el-form-item label="启用" prop="enabled">
          <el-switch v-model="form.enabled" />
        </el-form-item>
      </template>
    </DifyFormDialog>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { Plus } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import type { FormRules } from 'element-plus'
import DifyTable from '@/components/DifyTable.vue'
import type { DifyColumn } from '@/components/DifyTable.vue'
import DifyFormDialog from '@/components/DifyFormDialog.vue'
import { useConfirm } from '@/composables/useConfirm'
import { notifySuccess } from '@/utils/notify'
import {
  getProviderList,
  getProviderDetail,
  createProvider,
  updateProvider,
  deleteProvider,
  testConnection,
  type ProviderItem,
} from '@/api/provider'

const providerTypes = ['OPENAI', 'CLAUDE', 'GEMINI', 'OLLAMA', 'DEEPSEEK', 'AZURE_OPENAI']
const pageSize = 10

/* ── Columns ── */

const columns: DifyColumn<ProviderItem>[] = [
  { label: '名称', prop: 'name', minWidth: 160 },
  { label: '类型', prop: 'providerType', width: 110, slot: 'providerType' },
  { label: 'Base URL', prop: 'baseUrl', minWidth: 260, mono: true, hideOnNarrow: true },
  { label: '健康状态', prop: 'healthStatus', width: 130, slot: 'healthStatus' },
  { label: '模型数', prop: 'modelCount', width: 80, slot: 'modelCount', align: 'center' },
  { label: '状态', prop: 'enabled', width: 70, slot: 'enabled' },
  { label: '创建时间', prop: 'createdAt', width: 140, slot: 'createdAt', hideOnNarrow: true },
  { label: '操作', prop: 'id', width: 170, slot: 'actions' },
]

function healthTagType(status?: string): string {
  switch (status) {
    case 'UP':
      return 'success'
    case 'DOWN':
      return 'danger'
    case 'DEGRADED':
      return 'warning'
    default:
      return 'info'
  }
}

/* ── Model popover ── */

const popoverVisible = ref<number | null>(null)
const popoverModels = ref<{ id: number; displayName: string; modelCode: string }[]>([])
const loadingModelId = ref<number | null>(null)

async function toggleModelPopover(row: ProviderItem) {
  if (popoverVisible.value === row.id) {
    popoverVisible.value = null
    return
  }
  loadingModelId.value = row.id
  try {
    const detail = await getProviderDetail(row.id)
    popoverModels.value = (detail.models || []).map((m: any) => ({
      id: m.id,
      displayName: m.displayName || m.modelCode,
      modelCode: m.modelCode,
    }))
    popoverVisible.value = row.id
  } catch {
    popoverModels.value = []
  } finally {
    loadingModelId.value = null
  }
}

/* ── Form rules ── */

const formRules: FormRules = {
  name: [{ required: true, message: '请输入名称', trigger: 'blur' }],
  type: [{ required: true, message: '请选择类型', trigger: 'change' }],
}

/* ── Dialog ── */

const dialogVisible = ref(false)
const dialogRef = ref<InstanceType<typeof DifyFormDialog>>()
const tableRef = ref<InstanceType<typeof DifyTable>>()

function handleAdd() {
  dialogRef.value?.open({ enabled: true })
}

function handleEdit(row: ProviderItem) {
  dialogRef.value?.open({
    id: row.id,
    name: row.name,
    type: row.providerType,
    baseUrl: row.baseUrl,
    enabled: row.enabled,
  })
}

async function handleSubmit(formData: Record<string, any>) {
  try {
    const payload: Record<string, any> = {
      name: formData.name,
      type: formData.type,
      baseUrl: formData.baseUrl,
      enabled: formData.enabled ?? true,
    }
    if (formData.apiKey) {
      payload.authConfig = { api_key: formData.apiKey }
    }
    if (formData.id) {
      await updateProvider(formData.id, payload)
      notifySuccess('更新成功')
    } else {
      await createProvider(payload as any)
      notifySuccess('创建成功')
    }
    dialogVisible.value = false
    tableRef.value?.refresh()
  } catch {
    // error handled by axios interceptor
  }
}

/* ── Delete ── */

const { confirmDelete } = useConfirm()

async function handleDelete(row: ProviderItem) {
  await confirmDelete({
    message: `确定要删除「${row.name}」吗？此操作不可撤销`,
    api: () => deleteProvider(row.id),
  })
  tableRef.value?.refresh()
}

/* ── Test connection ── */

const testingId = ref<number | null>(null)

async function handleTestConnection(row: ProviderItem) {
  testingId.value = row.id
  try {
    const res = await testConnection(row.id)
    if (res.success) {
      ElMessage.success(
        `连通成功 - 延迟 ${res.latencyMs}ms，发现 ${res.modelCount} 个模型`,
      )
    } else {
      ElMessage.warning(`连通失败: ${res.errorMessage}`)
    }
  } catch {
    // error handled by interceptor
  } finally {
    testingId.value = null
    tableRef.value?.refresh()
  }
}
</script>

<style scoped>
.tag-type {
  font-family: var(--font-mono);
  font-size: var(--text-xs);
}

.cell-mono {
  font-family: var(--font-mono);
  font-size: var(--text-xs);
  color: var(--color-text-secondary);
}

.health-cell {
  display: flex;
  align-items: center;
  gap: 6px;
}

.health-latency {
  font-family: var(--font-mono);
  font-size: var(--text-xs);
  color: var(--color-text-tertiary);
}

.model-popover-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.model-popover-item {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
}

.model-name {
  font-size: var(--text-sm);
  font-weight: var(--weight-medium);
  color: var(--color-text-primary);
}

.model-code {
  font-family: var(--font-mono);
  font-size: var(--text-xs);
  color: var(--color-text-tertiary);
}

.model-popover-empty {
  text-align: center;
  color: var(--color-text-tertiary);
  font-size: var(--text-sm);
  padding: 12px 0;
}
</style>
