<template>
  <div class="page-content" v-loading="loading">
    <!-- Header -->
    <div class="page-header">
      <div class="page-header-wrap">
        <div class="breadcrumb-row">
          <router-link to="/mcp-servers" class="breadcrumb-link">MCP Server</router-link>
          <span class="breadcrumb-sep">/</span>
          <span class="breadcrumb-current">{{ server?.name || '...' }}</span>
        </div>
        <p class="page-desc">{{ server?.description || '' }}</p>
      </div>
    </div>

    <!-- Tabs -->
    <el-tabs v-model="activeTab" class="detail-tabs">
      <!-- Tab: 基本信息 -->
      <el-tab-pane label="基本信息" name="info">
        <div class="card info-grid">
          <div class="info-row">
            <span class="info-label">名称</span>
            <span class="info-value">{{ server?.name }}</span>
          </div>
          <div class="info-row">
            <span class="info-label">描述</span>
            <span class="info-value">{{ server?.description || '-' }}</span>
          </div>
          <div class="info-row">
            <span class="info-label">协议</span>
            <span class="info-value"><code>{{ server?.protocol }}</code></span>
          </div>
          <div class="info-row">
            <span class="info-label">URL</span>
            <span class="info-value mono">{{ server?.url }}</span>
          </div>
          <div class="info-row">
            <span class="info-label">状态</span>
            <span class="info-value">
              <el-tag :type="server?.enabled ? 'success' : 'info'" size="small" effect="light">
                {{ server?.enabled ? '启用' : '禁用' }}
              </el-tag>
            </span>
          </div>
          <div class="info-row">
            <span class="info-label">工具数</span>
            <span class="info-value">{{ server?.tools?.length ?? 0 }}</span>
          </div>
          <div class="info-row">
            <span class="info-label">创建时间</span>
            <span class="info-value mono">{{ server?.createdAt }}</span>
          </div>
        </div>
      </el-tab-pane>

      <!-- Tab: 调试 -->
      <el-tab-pane label="调试" name="debug">
        <div class="debug-layout">
          <!-- Left: Tool list -->
          <div class="debug-sidebar">
            <div class="debug-sidebar-header">工具列表</div>
            <div v-if="tools.length === 0" class="debug-empty">暂无工具</div>
            <div
              v-for="t in tools"
              :key="t.id"
              class="debug-tool-item"
              :class="{ active: selectedTool?.id === t.id }"
              @click="selectTool(t)"
            >
              <div class="debug-tool-name">{{ t.name }}</div>
              <div class="debug-tool-desc">{{ t.description || '无描述' }}</div>
            </div>
          </div>

          <!-- Right: Debug panel -->
          <div class="debug-panel">
            <div v-if="!selectedTool" class="debug-panel-empty">
              <el-icon><Connection /></el-icon>
              <p>请从左侧选择一个工具</p>
            </div>

            <template v-else>
              <!-- Tool description -->
              <div class="debug-section">
                <div class="debug-section-title">工具描述</div>
                <p class="debug-desc-text">{{ selectedTool.description || '无描述' }}</p>
              </div>

              <!-- Parameter form -->
              <div class="debug-section">
                <div class="debug-section-title">参数</div>
                <div v-if="schemaProps.length === 0" class="debug-empty">无需参数</div>
                <el-form v-else label-width="100px" size="small">
                  <el-form-item
                    v-for="prop in schemaProps"
                    :key="prop.name"
                    :label="prop.label"
                    :required="prop.required"
                  >
                    <el-input
                      v-if="prop.type === 'string'"
                      v-model="prop.value"
                      :placeholder="prop.description || prop.name"
                      clearable
                    />
                    <el-input-number
                      v-else-if="prop.type === 'number' || prop.type === 'integer'"
                      v-model="prop.value"
                      :placeholder="prop.description || prop.name"
                      style="width: 100%"
                      :controls="false"
                    />
                    <el-input
                      v-else
                      v-model="prop.value"
                      :placeholder="prop.description || prop.name"
                      clearable
                    />
                    <div v-if="prop.description" class="debug-prop-desc">{{ prop.description }}</div>
                  </el-form-item>
                </el-form>
              </div>

              <!-- Call button -->
              <div class="debug-section">
                <el-button
                  class="btn-gradient"
                  :loading="calling"
                  @click="handleCall"
                >
                  <el-icon><CaretRight /></el-icon>
                  调用工具
                </el-button>
              </div>

              <!-- Result -->
              <div v-if="resultData" class="debug-section">
                <div class="debug-section-title">
                  执行结果
                  <span class="debug-elapsed">{{ resultData.elapsedMs }}ms</span>
                </div>
                <div class="debug-result-box">
                  <pre class="debug-result-text">{{ resultData.result }}</pre>
                </div>
              </div>

              <!-- Call history -->
              <div v-if="callHistory.length > 0" class="debug-section">
                <div class="debug-section-title">历史调用（最近 5 次）</div>
                <div class="debug-history-list">
                  <div
                    v-for="(h, i) in callHistory"
                    :key="i"
                    class="debug-history-item"
                  >
                    <div class="debug-history-header">
                      <span class="debug-history-time">{{ h.time }}</span>
                      <span class="debug-elapsed">{{ h.elapsedMs }}ms</span>
                    </div>
                    <pre class="debug-history-result">{{ h.result }}</pre>
                  </div>
                </div>
              </div>
            </template>
          </div>
        </div>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { Connection, CaretRight } from '@element-plus/icons-vue'
import {
  getMcpServerDetail,
  debugMcpTool,
  type McpServerDetailVo,
  type McpToolVo,
} from '@/api/mcp'

interface SchemaProp {
  name: string
  label: string
  type: string
  description: string
  required: boolean
  value: any
}

interface CallRecord {
  result: string
  elapsedMs: number
  time: string
}

const route = useRoute()
const serverId = Number(route.params.id)

const loading = ref(true)
const activeTab = ref('debug')
const server = ref<McpServerDetailVo | null>(null)
const tools = ref<McpToolVo[]>([])
const selectedTool = ref<McpToolVo | null>(null)
const schemaProps = ref<SchemaProp[]>([])
const calling = ref(false)
const resultData = ref<{ result: string; elapsedMs: number } | null>(null)
const callHistory = ref<CallRecord[]>([])

async function fetchDetail() {
  loading.value = true
  try {
    server.value = await getMcpServerDetail(serverId)
    tools.value = server.value.tools || []
  } catch {
    // error handled by interceptor
  } finally {
    loading.value = false
  }
}

function selectTool(tool: McpToolVo) {
  selectedTool.value = tool
  schemaProps.value = parseSchema(tool.inputSchema)
  resultData.value = null
}

function parseSchema(inputSchema: string): SchemaProp[] {
  try {
    const schema = JSON.parse(inputSchema)
    const props = schema.properties || {}
    const required: string[] = schema.required || []

    return Object.entries(props).map(([name, def]: [string, any]) => {
      const propType = def.type || 'string'
      return {
        name,
        label: def.title || name,
        type: propType,
        description: def.description || '',
        required: required.includes(name),
        value: propType === 'number' || propType === 'integer' ? undefined : '',
      }
    })
  } catch {
    return []
  }
}

function buildArguments(): Record<string, any> {
  const args: Record<string, any> = {}
  for (const prop of schemaProps.value) {
    if (prop.value !== '' && prop.value !== undefined) {
      args[prop.name] = prop.value
    }
  }
  return args
}

async function handleCall() {
  if (!selectedTool.value) return
  calling.value = true
  resultData.value = null
  try {
    const args = buildArguments()
    const res = await debugMcpTool(serverId, selectedTool.value.name, args)
    resultData.value = {
      result: res.result,
      elapsedMs: res.elapsedMs,
    }
    callHistory.value.unshift({
      result: res.result,
      elapsedMs: res.elapsedMs,
      time: new Date().toLocaleTimeString(),
    })
    if (callHistory.value.length > 5) {
      callHistory.value = callHistory.value.slice(0, 5)
    }
  } catch {
    // error handled by interceptor
  } finally {
    calling.value = false
  }
}

onMounted(fetchDetail)
</script>

<style scoped>
/* ── Breadcrumb ── */

.breadcrumb-row {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 2px;
}

.breadcrumb-link {
  font-size: var(--text-sm);
  color: var(--color-primary-500);
  text-decoration: none;
}

.breadcrumb-link:hover {
  text-decoration: underline;
}

.breadcrumb-sep {
  font-size: var(--text-sm);
  color: var(--color-text-tertiary);
}

.breadcrumb-current {
  font-size: var(--text-sm);
  color: var(--color-text-secondary);
}

/* ── Info tab ── */

.detail-tabs :deep(.el-tabs__header) {
  margin-bottom: 20px;
}

.info-grid {
  display: flex;
  flex-direction: column;
  gap: 0;
}

.info-row {
  display: flex;
  align-items: center;
  padding: 12px 0;
  border-bottom: 1px solid var(--color-border-light);
}

.info-row:last-child {
  border-bottom: none;
}

.info-label {
  width: 100px;
  flex-shrink: 0;
  font-size: var(--text-sm);
  color: var(--color-text-tertiary);
  font-weight: var(--weight-medium);
}

.info-value {
  font-size: var(--text-sm);
  color: var(--color-text-primary);
}

.info-value.mono {
  font-family: var(--font-mono);
  font-size: var(--text-xs);
}

.info-value code {
  font-family: var(--font-mono);
  font-size: var(--text-xs);
  background: var(--color-bg-subtle);
  padding: 2px 6px;
  border-radius: var(--radius-sm);
}

/* ── Debug layout ── */

.debug-layout {
  display: flex;
  gap: 16px;
  min-height: 500px;
}

/* Left sidebar */
.debug-sidebar {
  width: 260px;
  flex-shrink: 0;
  background: #fff;
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  overflow: hidden;
  display: flex;
  flex-direction: column;
}

.debug-sidebar-header {
  padding: 12px 16px;
  font-size: var(--text-sm);
  font-weight: var(--weight-semibold);
  color: var(--color-text-primary);
  border-bottom: 1px solid var(--color-border-light);
  background: var(--color-bg-subtle);
}

.debug-empty {
  padding: 24px 16px;
  text-align: center;
  font-size: var(--text-sm);
  color: var(--color-text-tertiary);
}

.debug-tool-item {
  padding: 10px 16px;
  cursor: pointer;
  border-bottom: 1px solid var(--color-border-light);
  transition: background var(--transition-fast);
}

.debug-tool-item:hover {
  background: var(--color-bg-subtle);
}

.debug-tool-item.active {
  background: var(--color-primary-50);
  border-left: 3px solid var(--color-primary-500);
}

.debug-tool-name {
  font-size: var(--text-sm);
  font-weight: var(--weight-medium);
  color: var(--color-text-primary);
  margin-bottom: 2px;
}

.debug-tool-desc {
  font-size: var(--text-xs);
  color: var(--color-text-tertiary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* Right panel */
.debug-panel {
  flex: 1;
  background: #fff;
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  padding: 20px;
}

.debug-panel-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  height: 300px;
  gap: 12px;
  color: var(--color-text-tertiary);
}

.debug-panel-empty .el-icon {
  font-size: 48px;
}

.debug-panel-empty p {
  margin: 0;
  font-size: var(--text-sm);
}

/* Sections */
.debug-section {
  margin-bottom: 20px;
}

.debug-section:last-child {
  margin-bottom: 0;
}

.debug-section-title {
  font-size: var(--text-sm);
  font-weight: var(--weight-semibold);
  color: var(--color-text-primary);
  margin-bottom: 8px;
  display: flex;
  align-items: center;
  gap: 8px;
}

.debug-desc-text {
  margin: 0;
  font-size: var(--text-sm);
  color: var(--color-text-secondary);
  line-height: 1.6;
  background: var(--color-bg-subtle);
  padding: 12px;
  border-radius: var(--radius-md);
}

.debug-prop-desc {
  font-size: var(--text-xs);
  color: var(--color-text-tertiary);
  margin-top: 2px;
}

/* Result box */
.debug-result-box {
  background: #1e1e2e;
  border-radius: var(--radius-md);
  padding: 14px;
  max-height: 300px;
  overflow: auto;
}

.debug-result-text {
  margin: 0;
  font-family: var(--font-mono);
  font-size: var(--text-xs);
  color: #cdd6f4;
  white-space: pre-wrap;
  word-break: break-all;
}

.debug-elapsed {
  font-family: var(--font-mono);
  font-size: var(--text-xs);
  color: var(--color-text-tertiary);
  font-weight: var(--weight-normal);
}

/* History */
.debug-history-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.debug-history-item {
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-md);
  overflow: hidden;
}

.debug-history-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 6px 12px;
  background: var(--color-bg-subtle);
  font-size: var(--text-xs);
}

.debug-history-time {
  color: var(--color-text-secondary);
}

.debug-history-result {
  margin: 0;
  padding: 10px 12px;
  font-family: var(--font-mono);
  font-size: var(--text-xs);
  color: var(--color-text-primary);
  white-space: pre-wrap;
  word-break: break-all;
  max-height: 120px;
  overflow: auto;
}
</style>
