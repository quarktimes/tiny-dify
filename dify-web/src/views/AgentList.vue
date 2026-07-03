<template>
  <div class="page-content">
    <div class="page-header">
      <div class="page-header-wrap">
        <h1 class="page-title">Agent 管理</h1>
        <p class="page-desc">管理和配置 AI Agent，绑定模型与工具</p>
      </div>
      <div class="page-actions">
        <el-button class="btn-gradient" @click="handleAdd">
          <el-icon><Plus /></el-icon>
          新建 Agent
        </el-button>
      </div>
    </div>

    <DifyTable
      ref="tableRef"
      :columns="columns"
      :api="getAgentList"
      :page-size="pageSize"
    >
      <template #modelName="{ row }">
        <span>{{ row.modelName }}</span>
      </template>

      <template #temperature="{ row }">
        <span class="cell-mono">{{ row.temperature?.toFixed(1) }}</span>
      </template>

      <template #toolCount="{ row }">
        <el-tag size="small" effect="plain" type="info">
          {{ row.toolCount }}
        </el-tag>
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
        <el-button link size="small" type="danger" @click="handleDelete(row)">删除</el-button>
      </template>
    </DifyTable>

    <DifyFormDialog
      v-model="dialogVisible"
      title="Agent"
      :rules="formRules"
      ref="dialogRef"
      @submit="handleSubmit"
    >
      <template #default="{ form }">
        <el-tabs v-model="activeTab" class="agent-form-tabs">
          <el-tab-pane label="基本配置" name="basic">
            <el-form-item label="名称" prop="name">
              <el-input v-model="form.name" placeholder="例如：客服助手" />
            </el-form-item>

            <el-form-item label="描述" prop="description">
              <el-input
                v-model="form.description"
                type="textarea"
                :rows="2"
                placeholder="Agent 的用途说明（可选）"
              />
            </el-form-item>

            <el-form-item label="模型" prop="providerModel">
              <el-select
                v-model="form.providerModel"
                placeholder="选择模型"
                filterable
                style="width: 100%"
                :loading="modelsLoading"
                @visible-change="fetchModelsIfNeeded"
              >
                <el-option-group
                  v-for="group in modelGroups"
                  :key="group.providerName"
                  :label="group.providerName"
                >
                  <el-option
                    v-for="m in group.models"
                    :key="m.providerId + ':' + m.modelCode"
                    :label="m.displayName || m.modelCode"
                    :value="m.providerId + ':' + m.modelCode"
                  />
                </el-option-group>
              </el-select>
            </el-form-item>

            <el-form-item label="关联工作流" prop="workflowId">
              <el-select
                v-model="form.workflowId"
                placeholder="选择工作流（可选）"
                clearable
                style="width: 100%"
                :loading="workflowsLoading"
                @visible-change="fetchWorkflowsIfNeeded"
              >
                <el-option
                  v-for="wf in workflows"
                  :key="wf.id"
                  :label="wf.name"
                  :value="wf.id"
                />
              </el-select>
              <div class="form-item-hint">
                绑定后对话将执行工作流而非直接调用 LLM
              </div>
            </el-form-item>

            <el-form-item label="System Prompt" prop="systemPrompt">
              <el-input
                v-model="form.systemPrompt"
                type="textarea"
                :rows="6"
                placeholder="设置 Agent 的角色和行为指令..."
              />
            </el-form-item>

            <el-form-item label="Temperature" prop="temperature">
              <div class="slider-wrapper">
                <el-slider
                  v-model="form.temperature"
                  :min="0"
                  :max="1"
                  :step="0.1"
                  show-input
                  :show-input-controls="false"
                  input-size="small"
                />
              </div>
            </el-form-item>

            <el-row :gutter="16">
              <el-col :span="12">
                <el-form-item label="Max Tokens" prop="maxTokens">
                  <el-input-number
                    v-model="form.maxTokens"
                    :min="64"
                    :max="128000"
                    :step="256"
                    style="width: 100%"
                  />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="上下文轮数" prop="maxContextTurns">
                  <el-input-number
                    v-model="form.maxContextTurns"
                    :min="1"
                    :max="100"
                    :step="1"
                    style="width: 100%"
                  />
                </el-form-item>
              </el-col>
            </el-row>
          </el-tab-pane>

          <el-tab-pane label="工具绑定" name="tools">
            <div class="tools-section">
              <p class="tools-desc">选择 Agent 可调用的 MCP 工具（来自已启用的 MCP Server）</p>
              <el-checkbox-group v-model="form.toolIds" class="tools-checkbox-group">
                <div v-if="mcpTools.length === 0" class="tools-empty">
                  暂无可用工具，请先创建并测试 MCP Server 连通性
                </div>
                <template v-for="group in toolGroups" :key="group.serverId">
                  <div class="tool-group-label">{{ group.serverName }}</div>
                  <div v-for="tool in group.tools" :key="tool.id" class="tool-item">
                    <el-checkbox :label="tool.id" :value="tool.id">
                      <div class="tool-item-content">
                        <span class="tool-item-name">{{ tool.name }}</span>
                        <span v-if="tool.description" class="tool-item-desc">{{ tool.description }}</span>
                      </div>
                    </el-checkbox>
                  </div>
                </template>
              </el-checkbox-group>
            </div>
          </el-tab-pane>
        </el-tabs>
      </template>
    </DifyFormDialog>
  </div>
</template>

<script setup lang="ts">
import { ref, computed } from 'vue'
import { Plus } from '@element-plus/icons-vue'
import type { FormRules } from 'element-plus'
import DifyTable from '@/components/DifyTable.vue'
import type { DifyColumn } from '@/components/DifyTable.vue'
import DifyFormDialog from '@/components/DifyFormDialog.vue'
import { useConfirm } from '@/composables/useConfirm'
import { notifySuccess } from '@/utils/notify'
import {
  getAgentList,
  getAgentDetail,
  createAgent,
  updateAgent,
  deleteAgent,
  putAgentTools,
  getModelOptions,
  getMcpTools,
  type AgentItem,
  type ModelOption,
  type McpToolOption,
} from '@/api/agent'
import { getWorkflowOptions } from '@/api/workflow'
import type { WorkflowItem } from '@/api/workflow'

const pageSize = 10

/* ── Columns ── */

const columns: DifyColumn<AgentItem>[] = [
  { label: '名称', prop: 'name', minWidth: 160 },
  { label: '关联模型', prop: 'modelName', minWidth: 130, slot: 'modelName' },
  { label: '工具数', prop: 'toolCount', width: 80, slot: 'toolCount', align: 'center' },
  { label: 'Temperature', prop: 'temperature', width: 120, slot: 'temperature' },
  { label: '状态', prop: 'enabled', width: 70, slot: 'enabled' },
  { label: '创建时间', prop: 'createdAt', width: 140, slot: 'createdAt' },
  { label: '操作', prop: 'id', width: 120, slot: 'actions' },
]

/* ── Form rules ── */

const formRules: FormRules = {
  name: [{ required: true, message: '请输入 Agent 名称', trigger: 'blur' }],
  providerModel: [{ required: true, message: '请选择模型', trigger: 'change' }],
  systemPrompt: [{ required: true, message: '请输入 System Prompt', trigger: 'blur' }],
}

/* ── Dialog ── */

const dialogVisible = ref(false)
const dialogRef = ref<InstanceType<typeof DifyFormDialog>>()
const tableRef = ref<InstanceType<typeof DifyTable>>()
const activeTab = ref('basic')

/* ── Model options ── */

const models = ref<ModelOption[]>([])
const modelsLoading = ref(false)
let modelsFetched = false

const modelGroups = computed(() => {
  const map = new Map<string, ModelOption[]>()
  for (const m of models.value) {
    const group = map.get(m.providerName) ?? []
    group.push(m)
    map.set(m.providerName, group)
  }
  return Array.from(map.entries()).map(([providerName, list]) => ({
    providerName,
    models: list,
  }))
})

async function fetchModelsIfNeeded(visible?: boolean) {
  if (visible === true && !modelsFetched) {
    modelsLoading.value = true
    try {
      models.value = await getModelOptions()
      modelsFetched = true
    } catch {
      // handled by interceptor
    } finally {
      modelsLoading.value = false
    }
  }
}

/* ── Workflow options ── */

const workflows = ref<WorkflowItem[]>([])
const workflowsLoading = ref(false)
let workflowsFetched = false

async function fetchWorkflowsIfNeeded(visible?: boolean) {
  if (visible === true && !workflowsFetched) {
    workflowsLoading.value = true
    try {
      workflows.value = await getWorkflowOptions()
      workflowsFetched = true
    } catch {
      // handled by interceptor
    } finally {
      workflowsLoading.value = false
    }
  }
}

/* ── MCP tool options ── */

const mcpTools = ref<McpToolOption[]>([])
let mcpToolsFetched = false

const toolGroups = computed(() => {
  const map = new Map<number, { serverId: number; serverName: string; tools: McpToolOption[] }>()
  for (const t of mcpTools.value) {
    const group = map.get(t.mcpServerId) ?? { serverId: t.mcpServerId, serverName: t.mcpServerName, tools: [] }
    group.tools.push(t)
    map.set(t.mcpServerId, group)
  }
  return Array.from(map.values())
})

async function fetchMcpTools() {
  if (mcpToolsFetched) return
  try {
    mcpTools.value = await getMcpTools()
    mcpToolsFetched = true
  } catch {
    // handled by interceptor
  }
}

/* ── Add / Edit ── */

function handleAdd() {
  activeTab.value = 'basic'
  fetchMcpTools()
  dialogRef.value?.open({
    providerModel: '',
    temperature: 0.7,
    topP: 1.0,
    maxTokens: 2048,
    maxContextTurns: 20,
    toolIds: [],
    workflowId: null,
  })
}

async function handleEdit(row: AgentItem) {
  activeTab.value = 'basic'
  fetchMcpTools()
  try {
    const detail = await getAgentDetail(row.id)
    dialogRef.value?.open({
      id: detail.id,
      name: detail.name,
      description: detail.description,
      systemPrompt: detail.systemPrompt,
      providerModel: detail.providerId + ':' + detail.modelName,
      temperature: detail.temperature,
      topP: detail.topP,
      maxTokens: detail.maxTokens,
      maxContextTurns: detail.maxContextTurns,
      toolIds: detail.tools?.map((t) => t.toolId) ?? [],
      workflowId: detail.workflowId ?? null,
    })
  } catch {
    // handled by interceptor
  }
}

async function handleSubmit(formData: Record<string, any>) {
  const [providerId, modelName] = (formData.providerModel ?? '').split(':')
  const payload = {
    name: formData.name,
    description: formData.description,
    systemPrompt: formData.systemPrompt,
    providerId: Number(providerId),
    modelName,
    temperature: formData.temperature,
    maxTokens: formData.maxTokens,
    maxContextTurns: formData.maxContextTurns,
    workflowId: formData.workflowId || null,
  }
  try {
    if (formData.id) {
      await updateAgent(formData.id, payload)
      await putAgentTools(formData.id, formData.toolIds ?? [])
      notifySuccess('更新成功')
    } else {
      const detail = await createAgent(payload)
      if (formData.toolIds?.length > 0) {
        await putAgentTools(detail.id, formData.toolIds)
      }
      notifySuccess('创建成功')
    }
    dialogVisible.value = false
    tableRef.value?.refresh()
  } catch {
    // handled by axios interceptor
  }
}

/* ── Delete ── */

const { confirmDelete } = useConfirm()

async function handleDelete(row: AgentItem) {
  await confirmDelete({
    message: `确定要删除「${row.name}」吗？此操作不可撤销`,
    api: () => deleteAgent(row.id),
  })
  tableRef.value?.refresh()
}
</script>

<style scoped>
.cell-mono {
  font-family: var(--font-mono);
  font-size: var(--text-xs);
  color: var(--color-text-secondary);
}

.agent-form-tabs {
  margin-top: -8px;
}

.slider-wrapper {
  width: 100%;
  padding-right: 8px;
}

.tools-section {
  min-height: 120px;
}

.tools-desc {
  font-size: var(--text-sm);
  color: var(--color-text-tertiary);
  margin: 0 0 12px;
}

.tools-checkbox-group {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.tool-item {
  padding: 8px 12px;
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-md);
  transition: all var(--transition-fast);
}

.tool-item:hover {
  border-color: var(--color-primary-300);
  background: var(--color-primary-50);
}

.tool-item-content {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.tool-item-name {
  font-size: var(--text-sm);
  font-weight: var(--weight-medium);
  color: var(--color-text-primary);
}

.tool-item-desc {
  font-size: var(--text-xs);
  color: var(--color-text-tertiary);
}

.tool-group-label {
  font-size: var(--text-xs);
  font-weight: var(--weight-semibold);
  color: var(--color-text-tertiary);
  text-transform: uppercase;
  letter-spacing: 0.5px;
  padding: 12px 0 4px;
  margin-top: 4px;
  border-top: 1px solid var(--color-border-light);
}

.tool-group-label:first-of-type {
  border-top: none;
  margin-top: 0;
}

.tools-empty {
  text-align: center;
  padding: 40px 0;
  color: var(--color-text-tertiary);
  font-size: var(--text-sm);
}

.form-item-hint {
  font-size: var(--text-xs);
  color: var(--color-text-tertiary);
  line-height: 1.4;
  margin-top: 4px;
}
</style>
