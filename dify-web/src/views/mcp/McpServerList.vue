<template>
  <div class="page-content">
    <div class="page-header">
      <div class="page-header-wrap">
        <h1 class="page-title">MCP Server 管理</h1>
        <p class="page-desc">管理 MCP 工具服务器，配置连接信息和同步工具列表</p>
      </div>
      <div class="page-actions">
        <el-button class="btn-gradient" @click="handleAdd">
          <el-icon><Plus /></el-icon>
          新增 Server
        </el-button>
      </div>
    </div>

    <DifyTable
      ref="tableRef"
      :columns="columns"
      :api="getMcpServerList"
      :page-size="pageSize"
    >
      <template #enabled="{ row }">
        <el-tag
          :type="row.enabled ? 'success' : 'info'"
          size="small"
          :effect="row.enabled ? 'light' : 'plain'"
        >
          {{ row.enabled ? '启用' : '禁用' }}
        </el-tag>
      </template>

      <template #toolCount="{ row }">
        <span class="cell-mono">{{ row.toolCount }}</span>
      </template>

      <template #createdAt="{ row }">
        <span class="cell-mono">{{ row.createdAt }}</span>
      </template>

      <template #actions="{ row }">
        <el-button link size="small" @click="handleDetail(row)">详情</el-button>
        <el-button link size="small" @click="handleEdit(row)">编辑</el-button>
        <el-button
          link
          size="small"
          :loading="testingId === row.id"
          @click="handleTest(row)"
        >
          测试
        </el-button>
        <el-button link size="small" type="danger" @click="handleDelete(row)">删除</el-button>
      </template>
    </DifyTable>

    <DifyFormDialog
      v-model="dialogVisible"
      title="MCP Server"
      :rules="formRules"
      ref="dialogRef"
      @submit="handleSubmit"
    >
      <template #default="{ form }">
        <el-form-item label="名称" prop="name">
          <el-input v-model="form.name" placeholder="例如：退款 MCP Server" />
        </el-form-item>
        <el-form-item label="描述" prop="description">
          <el-input v-model="form.description" type="textarea" :rows="2" placeholder="描述此服务器的用途" />
        </el-form-item>
        <el-form-item label="URL" prop="url">
          <el-input v-model="form.url" placeholder="http://localhost:9001/sse" />
        </el-form-item>
        <el-form-item label="配置" prop="config">
          <el-input v-model="form.config" type="textarea" :rows="3" placeholder="JSON 格式的额外配置（可选）" />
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
import { useRouter } from 'vue-router'
import type { FormRules } from 'element-plus'
import DifyTable from '@/components/DifyTable.vue'
import type { DifyColumn } from '@/components/DifyTable.vue'
import DifyFormDialog from '@/components/DifyFormDialog.vue'
import { useConfirm } from '@/composables/useConfirm'
import { notifySuccess } from '@/utils/notify'
import {
  getMcpServerList,
  createMcpServer,
  updateMcpServer,
  deleteMcpServer,
  testMcpServer,
  type McpServerListVo,
} from '@/api/mcp'

const pageSize = 20

/* ── Router ── */
const router = useRouter()

function handleDetail(row: McpServerListVo) {
  router.push(`/mcp-servers/${row.id}`)
}

/* ── Columns ── */

const columns: DifyColumn<McpServerListVo>[] = [
  { label: '名称', prop: 'name', minWidth: 180 },
  { label: 'URL', prop: 'url', minWidth: 280, mono: true, hideOnNarrow: true },
  { label: '状态', prop: 'enabled', width: 70, slot: 'enabled' },
  { label: '工具数', prop: 'toolCount', width: 80, slot: 'toolCount', align: 'center' },
  { label: '创建时间', prop: 'createdAt', width: 140, slot: 'createdAt', hideOnNarrow: true },
  { label: '操作', prop: 'id', width: 210, slot: 'actions' },
]

/* ── Form rules ── */

const formRules: FormRules = {
  name: [{ required: true, message: '请输入名称', trigger: 'blur' }],
  url: [{ required: true, message: '请输入 SSE URL', trigger: 'blur' }],
}

/* ── Dialog ── */

const dialogVisible = ref(false)
const dialogRef = ref<InstanceType<typeof DifyFormDialog>>()
const tableRef = ref<InstanceType<typeof DifyTable>>()

function handleAdd() {
  dialogRef.value?.open({ enabled: true })
}

function handleEdit(row: McpServerListVo) {
  dialogRef.value?.open({
    id: row.id,
    name: row.name,
    description: row.description,
    url: row.url,
    enabled: row.enabled,
  })
}

async function handleSubmit(formData: Record<string, any>) {
  try {
    const payload = {
      name: formData.name,
      description: formData.description || undefined,
      url: formData.url,
      config: formData.config || undefined,
      enabled: formData.enabled ?? true,
    }
    if (formData.id) {
      await updateMcpServer(formData.id, payload)
      notifySuccess('更新成功')
    } else {
      await createMcpServer(payload)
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

async function handleDelete(row: McpServerListVo) {
  await confirmDelete({
    message: `确定要删除「${row.name}」吗？关联的 Agent 将无法使用此服务器的工具`,
    api: () => deleteMcpServer(row.id),
  })
  tableRef.value?.refresh()
}

/* ── Test connection ── */

const testingId = ref<number | null>(null)

async function handleTest(row: McpServerListVo) {
  testingId.value = row.id
  try {
    const msg = await testMcpServer(row.id)
    notifySuccess(msg || '连接测试完成')
  } catch {
    // error handled by interceptor
  } finally {
    testingId.value = null
    tableRef.value?.refresh()
  }
}
</script>
