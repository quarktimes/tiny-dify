<template>
  <div class="page-content">
    <div class="page-header">
      <div class="page-header-wrap">
        <el-button class="btn-outline" @click="goBack" style="margin-bottom: 8px">
          <el-icon><ArrowLeft /></el-icon>
          返回知识库列表
        </el-button>
        <h1 class="page-title">文档管理</h1>
        <p class="page-desc" v-if="kbName">知识库：{{ kbName }}</p>
      </div>
      <div class="page-actions">
        <el-button class="btn-gradient" @click="uploadVisible = true">
          <el-icon><Upload /></el-icon>
          上传文档
        </el-button>
      </div>
    </div>

    <!-- 文档列表 -->
    <DifyTable
      ref="tableRef"
      :columns="columns"
      :api="loadList"
      :page-size="pageSize"
      empty-text="暂无文档，点击右上角上传"
    >
      <template #fileName="{ row }">
        <span class="cell-file-name">{{ row.fileName }}</span>
      </template>

      <template #fileType="{ row }">
        <span class="cell-type">{{ row.fileType?.toUpperCase() || '-' }}</span>
      </template>

      <template #fileSize="{ row }">
        <span class="cell-mono">{{ formatSize(row.fileSize) }}</span>
      </template>

      <template #chunkCount="{ row }">
        <span>{{ row.chunkCount ?? '-' }}</span>
      </template>

      <template #status="{ row }">
        <el-tag
          :type="statusTagType(row.status)"
          size="small"
          :effect="row.status === 'DONE' ? 'light' : 'plain'"
        >
          <el-icon v-if="row.status === 'PROCESSING'" class="loading-icon" style="margin-right: 4px">
            <Loading />
          </el-icon>
          {{ statusLabel(row.status) }}
        </el-tag>
        <el-tooltip
          v-if="row.status === 'FAILED' && row.errorMessage"
          :content="row.errorMessage"
          placement="top"
          :show-after="300"
        >
          <el-icon class="error-icon" style="margin-left: 4px; cursor: help; vertical-align: middle;">
            <WarningFilled />
          </el-icon>
        </el-tooltip>
      </template>

      <template #createdAt="{ row }">
        <span class="cell-mono">{{ row.createdAt }}</span>
      </template>

      <template #actions="{ row }">
        <el-button link size="small" @click="viewChunks(row)">查看分块</el-button>
        <el-button
          link
          size="small"
          type="danger"
          :disabled="row.status === 'PROCESSING'"
          @click="handleDelete(row)"
        >
          删除
        </el-button>
      </template>
    </DifyTable>

    <!-- 上传弹窗 -->
    <el-dialog
      v-model="uploadVisible"
      title="上传文档"
      width="480px"
      :close-on-click-modal="false"
      :destroy-on-close="true"
    >
      <el-upload
        ref="uploadRef"
        drag
        :accept="acceptTypes"
        :auto-upload="false"
        :limit="1"
        :on-exceed="handleExceed"
        :http-request="handleUploadRequest"
      >
        <el-icon class="upload-icon" :size="40"><UploadFilled /></el-icon>
        <div class="upload-text">
          将文件拖拽到此处，或<em>点击选择</em>
        </div>
        <template #tip>
          <div class="upload-tip">
            支持 txt、md、PDF 格式，单个文件不超过 10MB
          </div>
        </template>
      </el-upload>

      <template #footer>
        <el-button class="btn-outline" @click="uploadVisible = false">取消</el-button>
        <el-button class="btn-gradient" :loading="uploading" @click="submitUpload">
          开始上传
        </el-button>
      </template>
    </el-dialog>

    <!-- 查看分块弹窗 -->
    <el-dialog
      v-model="chunksVisible"
      :title="`分块列表 - ${chunksDocName}`"
      width="680px"
      :close-on-click-modal="false"
      destroy-on-close
    >
      <!-- loading -->
      <div v-if="chunksLoading" class="chunks-loading">
        <el-icon class="loading-icon"><Loading /></el-icon>
        加载中...
      </div>

      <!-- empty -->
      <div v-else-if="!chunks.length" class="chunks-empty">
        暂无分块数据
      </div>

      <!-- data -->
      <div v-else class="chunks-list">
        <div
          v-for="item in chunks"
          :key="item.chunkIndex"
          class="chunk-item"
        >
          <div class="chunk-header">
            <span class="chunk-index">#{{ item.chunkIndex }}</span>
            <span class="chunk-tokens">{{ item.tokenCount }} tokens</span>
          </div>
          <div class="chunk-body">
            <div v-if="!item.expanded && item.content.length > 200" class="chunk-preview">
              <span>{{ item.content.slice(0, 200) }}...</span>
              <el-button link size="small" @click="item.expanded = true">展开全文</el-button>
            </div>
            <div v-else style="white-space: pre-wrap">
              <span>{{ item.content }}</span>
              <el-button v-if="item.content.length > 200" link size="small" @click="item.expanded = false">收起</el-button>
            </div>
          </div>
        </div>
      </div>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ArrowLeft,
  Upload,
  UploadFilled,
  Loading,
  WarningFilled,
} from '@element-plus/icons-vue'
import type { UploadInstance, UploadRequestOptions } from 'element-plus'
import { ElMessage } from 'element-plus'
import DifyTable from '@/components/DifyTable.vue'
import type { DifyColumn } from '@/components/DifyTable.vue'
import { useConfirm } from '@/composables/useConfirm'
import { notifySuccess } from '@/utils/notify'
import {
  getKnowledgeBaseDetail,
  getDocumentList,
  getDocument,
  getDocumentChunks,
  deleteDocument,
  type DocumentItem,
  type ChunkItem,
} from '@/api/knowledge'
import { instance } from '@/api/request'

const route = useRoute()
const router = useRouter()
const kbId = Number(route.params.id)
const pageSize = 20

/* ── KB info ── */

const kbName = ref('')

async function loadKbName() {
  try {
    const kb = await getKnowledgeBaseDetail(kbId)
    kbName.value = kb.name
  } catch {
    kbName.value = '未知知识库'
  }
}
loadKbName()

function goBack() {
  router.push('/knowledge-bases')
}

/* ── Columns ── */

const columns: DifyColumn<DocumentItem>[] = [
  { label: '文件名', prop: 'fileName', minWidth: 200, slot: 'fileName' },
  { label: '类型', prop: 'fileType', width: 80, slot: 'fileType', align: 'center' },
  { label: '大小', prop: 'fileSize', width: 90, slot: 'fileSize' },
  { label: '分块数', prop: 'chunkCount', width: 80, slot: 'chunkCount', align: 'center' },
  { label: '状态', prop: 'status', width: 120, slot: 'status' },
  { label: '创建时间', prop: 'createdAt', width: 140, slot: 'createdAt' },
  { label: '操作', prop: 'id', width: 160, slot: 'actions' },
]

/* ── Status helpers ── */

function statusTagType(status: string): string {
  switch (status) {
    case 'PENDING': return 'info'
    case 'PROCESSING': return 'primary'
    case 'DONE': return 'success'
    case 'FAILED': return 'danger'
    default: return 'info'
  }
}

function statusLabel(status: string): string {
  switch (status) {
    case 'PENDING': return '待处理'
    case 'PROCESSING': return '处理中'
    case 'DONE': return '已完成'
    case 'FAILED': return '失败'
    default: return status
  }
}

/* ── Format ── */

function formatSize(bytes: number): string {
  if (!bytes || bytes === 0) return '-'
  if (bytes < 1024) return bytes + ' B'
  if (bytes < 1024 * 1024) return (bytes / 1024).toFixed(1) + ' KB'
  return (bytes / (1024 * 1024)).toFixed(1) + ' MB'
}

const acceptTypes = '.txt,.md,.pdf'

/* ── Table ── */

const tableRef = ref<InstanceType<typeof DifyTable>>()

function loadList(params: { page: number; pageSize: number }) {
  return getDocumentList(kbId, params)
}

/* ── Polling（自动跟踪 PROCESSING 文档） ── */

const pollingTimers = new Map<number, ReturnType<typeof setInterval>>()

function startPolling(docId: number) {
  if (pollingTimers.has(docId)) return
  const timer = setInterval(async () => {
    try {
      const doc = await getDocument(docId)
      if (doc.status === 'DONE' || doc.status === 'FAILED') {
        stopPolling(docId)
        tableRef.value?.refresh()
      }
    } catch {
      stopPolling(docId)
    }
  }, 3000)
  pollingTimers.set(docId, timer)
}

function stopPolling(docId: number) {
  const timer = pollingTimers.get(docId)
  if (timer) {
    clearInterval(timer)
    pollingTimers.delete(docId)
  }
}

function clearAllPolling() {
  pollingTimers.forEach((timer) => clearInterval(timer))
  pollingTimers.clear()
}

/** 在文档列表中找出 PROCESSING 的文档并启动轮询 */
async function pollProcessingDocs() {
  try {
    const result = await getDocumentList(kbId, { page: 1, pageSize: 100 })
    for (const doc of result.records) {
      if (doc.status === 'PROCESSING') {
        startPolling(doc.id)
      }
    }
  } catch {
    // silent
  }
}

onMounted(() => {
  pollProcessingDocs()
})

onUnmounted(() => {
  clearAllPolling()
})

/* ── Upload ── */

const uploadVisible = ref(false)
const uploadRef = ref<UploadInstance>()
const uploading = ref(false)

function handleExceed() {
  ElMessage.warning('每次只能上传一个文件')
}

function submitUpload() {
  uploadRef.value?.submit()
}

async function handleUploadRequest(options: UploadRequestOptions) {
  uploading.value = true
  try {
    const formData = new FormData()
    formData.append('file', options.file)
    const res = await instance.post(`/v1/knowledge-bases/${kbId}/documents`, formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
    })
    const doc = res.data.data
    notifySuccess('上传成功')
    uploadVisible.value = false
    // 上传后立即轮询新文档
    if (doc?.id) startPolling(doc.id)
    tableRef.value?.refresh()
  } catch {
    // handled by interceptor
  } finally {
    uploading.value = false
    uploadRef.value?.clearFiles()
  }
}

/* ── Delete ── */

const { confirmDelete } = useConfirm()

async function handleDelete(row: DocumentItem) {
  await confirmDelete({
    message: `确定要删除「${row.fileName}」吗？对应的向量数据也将被删除`,
    api: () => deleteDocument(row.id),
  })
  tableRef.value?.refresh()
}

/* ── Chunks dialog ── */

const chunksVisible = ref(false)
const chunksLoading = ref(false)
const chunksDocName = ref('')
const chunks = ref<(ChunkItem & { expanded?: boolean })[]>([])

async function viewChunks(row: DocumentItem) {
  chunksDocName.value = row.fileName
  chunksVisible.value = true
  chunksLoading.value = true
  chunks.value = []
  try {
    const data = await getDocumentChunks(row.id)
    chunks.value = data.map((c) => ({ ...c, expanded: false }))
  } catch {
    // handled by interceptor
  } finally {
    chunksLoading.value = false
  }
}

</script>

<style scoped>
.cell-file-name {
  font-weight: var(--weight-medium);
  color: var(--color-text-primary);
}

.cell-type {
  font-family: var(--font-mono);
  font-size: var(--text-xs);
  color: var(--color-text-tertiary);
}

.cell-mono {
  font-family: var(--font-mono);
  font-size: var(--text-xs);
  color: var(--color-text-secondary);
}

.loading-icon {
  animation: rotating 1.2s linear infinite;
}

@keyframes rotating {
  from { transform: rotate(0deg); }
  to { transform: rotate(360deg); }
}

.upload-icon {
  color: var(--color-primary-400);
  margin-bottom: 8px;
}

.upload-text {
  font-size: var(--text-sm);
  color: var(--color-text-secondary);
}

.upload-text em {
  color: var(--color-primary-500);
  font-style: normal;
}

.upload-tip {
  font-size: var(--text-xs);
  color: var(--color-text-tertiary);
  margin-top: 4px;
}

.chunks-loading,
.chunks-empty {
  text-align: center;
  padding: 40px 0;
  color: var(--color-text-tertiary);
  font-size: var(--text-sm);
}

.chunks-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
  max-height: 480px;
  overflow-y: auto;
}

.chunk-item {
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-md);
}

.chunk-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 8px 12px;
  background: var(--color-bg-subtle);
  border-bottom: 1px solid var(--color-border-light);
}

.chunk-index {
  font-weight: var(--weight-medium);
  font-size: var(--text-sm);
  color: var(--color-primary-600);
}

.chunk-tokens {
  font-size: var(--text-xs);
  color: var(--color-text-tertiary);
  font-family: var(--font-mono);
}

.chunk-body {
  padding: 12px;
  font-size: var(--text-sm);
  line-height: 1.7;
  color: var(--color-text-primary);
  white-space: pre-wrap;
  word-break: break-all;
}
</style>
