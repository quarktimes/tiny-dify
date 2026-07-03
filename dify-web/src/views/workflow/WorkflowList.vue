<template>
  <div class="page-content">
    <div class="page-header">
      <div class="page-header-wrap">
        <h1 class="page-title">工作流管理</h1>
        <p class="page-desc">管理和配置 AI 工作流，编排多步骤自动化流程</p>
      </div>
      <div class="page-actions">
        <el-button class="btn-gradient" @click="handleCreate">
          <el-icon><Plus /></el-icon>
          新建工作流
        </el-button>
      </div>
    </div>

    <DifyTable
      ref="tableRef"
      :columns="columns"
      :api="getWorkflowList"
      :page-size="pageSize"
    >
      <template #status="{ row }">
        <el-tag
          :type="row.status === 'published' ? 'success' : 'info'"
          size="small"
          :effect="row.status === 'published' ? 'light' : 'plain'"
        >
          {{ row.status === 'published' ? '已发布' : '草稿' }}
        </el-tag>
      </template>

      <template #createdAt="{ row }">
        <span class="cell-mono">{{ row.createdAt }}</span>
      </template>

      <template #actions="{ row }">
        <el-button link size="small" type="danger" @click="handleDelete(row)">
          删除
        </el-button>
      </template>
    </DifyTable>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { Plus } from '@element-plus/icons-vue'
import DifyTable from '@/components/DifyTable.vue'
import type { DifyColumn } from '@/components/DifyTable.vue'
import { useConfirm } from '@/composables/useConfirm'
import {
  getWorkflowList,
  deleteWorkflow,
  type WorkflowItem,
} from '@/api/workflow'

const router = useRouter()
const pageSize = 10

const columns: DifyColumn<WorkflowItem>[] = [
  { label: '名称', prop: 'name', minWidth: 200 },
  { label: '状态', prop: 'status', width: 90, slot: 'status' },
  { label: '创建时间', prop: 'createdAt', width: 160, slot: 'createdAt' },
  { label: '操作', prop: 'id', width: 80, slot: 'actions' },
]

const tableRef = ref<InstanceType<typeof DifyTable>>()
const { confirmDelete } = useConfirm()

function handleCreate() {
  router.push('/workflows/create')
}

async function handleDelete(row: WorkflowItem) {
  await confirmDelete({
    message: `确定要删除工作流「${row.name}」吗？此操作不可撤销`,
    api: () => deleteWorkflow(row.id),
  })
  tableRef.value?.refresh()
}
</script>
