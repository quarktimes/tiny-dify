<template>
  <div class="page-content">
    <div class="page-header">
      <div class="page-header-wrap">
        <h1 class="page-title">知识库管理</h1>
        <p class="page-desc">管理知识库，上传文档并构建向量索引</p>
      </div>
      <div class="page-actions">
        <el-button class="btn-gradient" @click="handleAdd">
          <el-icon><Plus /></el-icon>
          新建知识库
        </el-button>
      </div>
    </div>

    <div class="page-toolbar">
      <el-input
        v-model="searchName"
        placeholder="搜索知识库名称"
        clearable
        style="width: 280px"
        @clear="handleSearch"
        @keyup.enter="handleSearch"
      >
        <template #prefix>
          <el-icon><Search /></el-icon>
        </template>
      </el-input>
      <el-button class="btn-outline" @click="handleSearch">搜索</el-button>
    </div>

    <DifyTable
      ref="tableRef"
      :columns="columns"
      :api="loadList"
      :page-size="pageSize"
      empty-text="暂无知识库，点击右上角新建"
    >
      <template #name="{ row }">
        <el-link
          :underline="false"
          class="kb-name-link"
          @click="gotoDocuments(row)"
        >
          {{ row.name }}
        </el-link>
      </template>

      <template #description="{ row }">
        <span class="cell-desc">{{ row.description || '-' }}</span>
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

      <template #documentCount="{ row }">
        <span>{{ row.documentCount ?? 0 }}</span>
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
      title="知识库"
      :rules="formRules"
      ref="dialogRef"
      @submit="handleSubmit"
    >
      <template #default="{ form }">
        <el-form-item label="名称" prop="name">
          <el-input v-model="form.name" placeholder="例如：产品手册" maxlength="100" />
        </el-form-item>

        <el-form-item label="描述" prop="description">
          <el-input
            v-model="form.description"
            type="textarea"
            :rows="3"
            placeholder="知识库的用途说明（可选）"
            maxlength="500"
          />
        </el-form-item>
      </template>
    </DifyFormDialog>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { Plus, Search } from '@element-plus/icons-vue'
import type { FormRules } from 'element-plus'
import DifyTable from '@/components/DifyTable.vue'
import type { DifyColumn } from '@/components/DifyTable.vue'
import DifyFormDialog from '@/components/DifyFormDialog.vue'
import { useConfirm } from '@/composables/useConfirm'
import { notifySuccess } from '@/utils/notify'
import {
  getKnowledgeBaseList,
  createKnowledgeBase,
  updateKnowledgeBase,
  deleteKnowledgeBase,
  type KnowledgeBaseItem,
} from '@/api/knowledge'

const router = useRouter()
const pageSize = 20

/* ── Search ── */

const searchName = ref('')

function handleSearch() {
  tableRef.value?.refresh()
}

/** 包装 API 调用，注入搜索关键词 */
function loadList(params: { page: number; pageSize: number }) {
  return getKnowledgeBaseList({ ...params, name: searchName.value })
}

/* ── Columns ── */

const columns: DifyColumn<KnowledgeBaseItem>[] = [
  { label: '名称', prop: 'name', minWidth: 160, slot: 'name' },
  { label: '描述', prop: 'description', minWidth: 200, slot: 'description' },
  { label: '状态', prop: 'enabled', width: 70, slot: 'enabled' },
  { label: '文档数量', prop: 'documentCount', width: 90, slot: 'documentCount', align: 'center' },
  { label: '创建时间', prop: 'createdAt', width: 140, slot: 'createdAt' },
  { label: '操作', prop: 'id', width: 120, slot: 'actions' },
]

/* ── Navigate ── */

function gotoDocuments(row: KnowledgeBaseItem) {
  router.push(`/knowledge-bases/${row.id}/documents`)
}

/* ── Form rules ── */

const formRules: FormRules = {
  name: [{ required: true, message: '请输入知识库名称', trigger: 'blur' }],
}

/* ── Dialog ── */

const dialogVisible = ref(false)
const dialogRef = ref<InstanceType<typeof DifyFormDialog>>()
const tableRef = ref<InstanceType<typeof DifyTable>>()

function handleAdd() {
  dialogRef.value?.open({ name: '', description: '' })
}

function handleEdit(row: KnowledgeBaseItem) {
  dialogRef.value?.open({
    id: row.id,
    name: row.name,
    description: row.description,
  })
}

async function handleSubmit(formData: Record<string, any>) {
  try {
    if (formData.id) {
      await updateKnowledgeBase(formData.id, {
        name: formData.name,
        description: formData.description,
      })
      notifySuccess('更新成功')
    } else {
      await createKnowledgeBase({
        name: formData.name,
        description: formData.description,
      })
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

async function handleDelete(row: KnowledgeBaseItem) {
  await confirmDelete({
    message: `确定要删除「${row.name}」吗？知识库下的文档和向量数据将一并删除`,
    api: () => deleteKnowledgeBase(row.id),
  })
  tableRef.value?.refresh()
}
</script>

<style scoped>
.page-toolbar {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 16px;
}

.kb-name-link {
  font-weight: var(--weight-medium);
  color: var(--color-primary-600);
  cursor: pointer;
}

.kb-name-link:hover {
  color: var(--color-primary-500);
}

.cell-desc {
  font-size: var(--text-xs);
  color: var(--color-text-tertiary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  display: block;
  max-width: 300px;
}

.cell-mono {
  font-family: var(--font-mono);
  font-size: var(--text-xs);
  color: var(--color-text-secondary);
}
</style>
