<template>
  <div class="chat-page">
    <div class="chat-body">
      <!-- ─── Sidebar: 会话列表 ─── -->
      <div class="chat-sidebar">
        <div class="sidebar-header">
          <span class="sidebar-title">会话</span>
          <el-button class="btn-gradient" size="small" @click="handleNewSession">
            <el-icon><Plus /></el-icon>
            新建
          </el-button>
        </div>
        <div class="sidebar-list" v-if="sessions.length > 0">
          <div
            v-for="s in sessions"
            :key="s.id"
            class="session-item"
            :class="{ active: s.id === currentSessionId }"
            @click="selectSession(s)"
          >
            <div class="session-info">
              <span class="session-title">{{ s.title || '新对话' }}</span>
              <span class="session-time">{{ formatTime(s.updatedAt) }}</span>
            </div>
            <el-button
              link
              size="small"
              type="danger"
              class="session-del"
              @click.stop="handleDeleteSession(s.id)"
            >
              <el-icon><Delete /></el-icon>
            </el-button>
          </div>
        </div>
        <div v-else class="sidebar-empty">暂无会话</div>
      </div>

      <!-- ─── 主区域 ─── -->
      <div class="chat-main">
        <!-- Header -->
        <div class="chat-header">
          <div class="chat-header-left">
            <h1 class="page-title">对话</h1>
          </div>
          <div class="chat-header-right">
            <el-select
              v-model="currentAgentId"
              placeholder="选择 Agent"
              size="default"
              style="width: 180px"
              @change="handleAgentChange"
            >
              <el-option
                v-for="a in agents"
                :key="a.id"
                :label="a.name"
                :value="a.id"
              />
            </el-select>
          </div>
        </div>

        <!-- Messages -->
        <div class="chat-messages">
          <div v-if="messages.length === 0" class="empty-state">
            <el-icon><ChatDotRound /></el-icon>
            <p>选择一个 Agent 并开始对话</p>
          </div>

          <div v-for="(msg, idx) in messages" :key="idx" class="message-row" :class="msg.role">
            <div class="message-avatar">
              <el-icon v-if="msg.role === 'assistant'"><Monitor /></el-icon>
              <el-icon v-else><User /></el-icon>
            </div>
            <div class="message-bubble" v-html="renderContent(msg)"></div>
          </div>

          <!-- streaming AI bubble -->
          <div v-if="sending && streamingContent" class="message-row assistant">
            <div class="message-avatar">
              <el-icon><Monitor /></el-icon>
            </div>
            <div class="message-bubble" v-html="renderContent({ role: 'assistant', content: streamingContent })"></div>
          </div>

          <!-- loading dots -->
          <div v-if="sending && !streamingContent" class="message-row assistant">
            <div class="message-avatar">
              <el-icon><Monitor /></el-icon>
            </div>
            <div class="message-bubble loading-bubble">
              <span class="dot-pulse"></span>
            </div>
          </div>

          <div ref="scrollAnchor" />
        </div>

        <!-- Input -->
        <div class="chat-input-bar">
          <el-input
            v-model="inputText"
            type="textarea"
            :rows="2"
            placeholder="输入消息，Enter 发送，Shift+Enter 换行"
            :disabled="sending"
            @keydown="handleKeydown"
          />
          <el-button
            class="btn-gradient send-btn"
            :loading="sending"
            :disabled="sending || !inputText.trim()"
            @click="handleSend"
          >
            发送
          </el-button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, nextTick } from 'vue'
import { Plus, Delete, ChatDotRound, Monitor, User } from '@element-plus/icons-vue'
import {
  getAgentList,
  createSession,
  sendMessageStream,
  getSessionList,
  getSessionMessages,
  deleteSession,
  type ChatSession,
  type ChatMessage,
} from '@/api/chat'

/* ── State ── */

const agents = ref<Awaited<ReturnType<typeof getAgentList>>>([])
const currentAgentId = ref<number | null>(null)
const currentSessionId = ref<number | null>(null)
const sessions = ref<ChatSession[]>([])

interface Message {
  role: 'user' | 'assistant'
  content: string
  meta?: { sessionId?: number; messageId?: number }
}

const messages = ref<Message[]>([])
const inputText = ref('')
const sending = ref(false)
const streamingContent = ref('')
const scrollAnchor = ref<HTMLElement | null>(null)

/* ── Lifecycle ── */

onMounted(async () => {
  try {
    agents.value = await getAgentList()
    if (agents.value.length > 0) {
      currentAgentId.value = agents.value[0].id
      await loadSessions()
    }
  } catch {
    // handled by interceptor
  }
})

/* ── Session list ── */

async function loadSessions() {
  if (!currentAgentId.value) return
  try {
    sessions.value = await getSessionList(currentAgentId.value)
  } catch {
    // handled by interceptor
  }
}

async function selectSession(session: ChatSession) {
  if (session.id === currentSessionId.value) return
  currentSessionId.value = session.id
  try {
    const msgs = await getSessionMessages(session.id)
    messages.value = msgs.map((m) => ({ role: m.role, content: m.content }))
    await nextTick()
    scrollToBottom()
  } catch {
    messages.value = []
  }
}

/* ── Agent / Session ── */

async function handleAgentChange() {
  messages.value = []
  currentSessionId.value = null
  await loadSessions()
}

async function handleNewSession() {
  if (!currentAgentId.value) return
  try {
    const session = await createSession(currentAgentId.value)
    currentSessionId.value = session.id
    messages.value = []
    sessions.value.unshift(session)
    await nextTick()
    scrollToBottom()
  } catch {
    // handled by interceptor
  }
}

async function handleDeleteSession(sessionId: number) {
  try {
    await deleteSession(sessionId)
    sessions.value = sessions.value.filter((s) => s.id !== sessionId)
    if (currentSessionId.value === sessionId) {
      currentSessionId.value = null
      messages.value = []
    }
  } catch {
    // handled by interceptor
  }
}

/* ── Send ── */

function handleKeydown(e: KeyboardEvent) {
  if (e.key === 'Enter' && !e.shiftKey) {
    e.preventDefault()
    handleSend()
  }
}

async function handleSend() {
  const text = inputText.value.trim()
  if (!text || sending.value || !currentAgentId.value) return

  inputText.value = ''

  const userMsg: Message = { role: 'user', content: text }
  messages.value.push(userMsg)
  await nextTick()
  scrollToBottom()

  streamingContent.value = ''
  sending.value = true
  await nextTick()
  scrollToBottom()

  const baseUrl = window.location.origin
  let sessionId = currentSessionId.value

  try {
    const response = await sendMessageStream(baseUrl, sessionId, currentAgentId.value, text)
    if (!response.ok) throw new Error(`HTTP ${response.status}`)

    const reader = response.body!.getReader()
    const decoder = new TextDecoder()
    let buffer = ''
    let currentEvent = ''
    let lastContent = ''

    while (true) {
      const { done, value } = await reader.read()
      if (done) break

      buffer += decoder.decode(value, { stream: true })
      const lines = buffer.split('\n')
      buffer = lines.pop() || ''

      for (const line of lines) {
        if (line.startsWith('event:')) {
          currentEvent = line.slice(6).trim()
        } else if (line.startsWith('data:')) {
          const raw = line.slice(5)

          if (currentEvent === 'meta') {
            try {
              const meta = JSON.parse(raw)
              if (meta.sessionId && !sessionId) {
                sessionId = meta.sessionId
                currentSessionId.value = meta.sessionId
              }
              if (meta.messageId && messages.value.length >= 2) {
                const prev = messages.value[messages.value.length - 2]
                if (prev.role === 'user') {
                  prev.meta = { ...prev.meta, messageId: meta.messageId }
                }
              }
            } catch { /* ignore */ }
          } else if (currentEvent === 'token') {
            lastContent += raw
            streamingContent.value = lastContent
            await nextTick()
            scrollToBottom()
          } else if (currentEvent === 'tool_call') {
            // tool call not shown in UI yet
          } else if (currentEvent === 'done') {
            messages.value.push({ role: 'assistant', content: lastContent })
            streamingContent.value = ''
            await loadSessions() // refresh session list
            await nextTick()
            scrollToBottom()
          } else if (currentEvent === 'error') {
            throw new Error(raw)
          }

          currentEvent = ''
        }
      }
    }
  } catch (e: any) {
    messages.value.push({ role: 'assistant', content: `请求失败：${e.message || '未知错误'}` })
    streamingContent.value = ''
    await nextTick()
    scrollToBottom()
  } finally {
    sending.value = false
  }
}

/* ── Scroll ── */

function scrollToBottom() {
  nextTick(() => {
    scrollAnchor.value?.scrollIntoView({ behavior: 'smooth' })
  })
}

/* ── Render helpers ── */

function formatTime(iso: string): string {
  if (!iso) return ''
  const d = new Date(iso)
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}`
}

function renderContent(msg: Message): string {
  if (!msg.content) return ''
  const escaped = msg.content
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
  return escaped
    .replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>')
    .replace(/\n/g, '<br>')
}
</script>

<style scoped>
/* ─── Layout ─── */

.chat-page {
  height: calc(100vh - 48px);
}

.chat-body {
  display: flex;
  gap: 16px;
  height: 100%;
}

/* ─── Sidebar ─── */

.chat-sidebar {
  width: 240px;
  flex-shrink: 0;
  background: #fff;
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.sidebar-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 14px;
  border-bottom: 1px solid var(--color-border-light);
}

.sidebar-title {
  font-weight: var(--weight-semibold);
  font-size: var(--text-sm);
  color: var(--color-text-primary);
}

.sidebar-list {
  flex: 1;
  overflow-y: auto;
  padding: 4px 0;
}

.session-item {
  display: flex;
  align-items: center;
  padding: 8px 14px;
  cursor: pointer;
  transition: background var(--transition-fast);
  border-left: 3px solid transparent;
}

.session-item:hover {
  background: var(--color-bg-muted);
}

.session-item.active {
  background: var(--color-primary-50);
  border-left-color: var(--color-primary-500);
}

.session-info {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.session-title {
  font-size: var(--text-sm);
  color: var(--color-text-primary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.session-time {
  font-size: var(--text-xs);
  color: var(--color-text-tertiary);
}

.session-del {
  opacity: 0;
  transition: opacity var(--transition-fast);
  flex-shrink: 0;
}

.session-item:hover .session-del {
  opacity: 1;
}

.sidebar-empty {
  padding: 24px;
  text-align: center;
  color: var(--color-text-tertiary);
  font-size: var(--text-sm);
}

/* ─── Main ─── */

.chat-main {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-width: 0;
}

/* ─── Header ─── */

.chat-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-shrink: 0;
  margin-bottom: 16px;
}

.chat-header-left {
  display: flex;
  align-items: center;
  gap: 12px;
}

.chat-header-left .page-title {
  margin: 0;
}

.chat-header-right {
  display: flex;
  align-items: center;
  gap: 8px;
}

/* ─── Messages ─── */

.chat-messages {
  flex: 1;
  overflow-y: auto;
  background: #fff;
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  padding: 20px;
  display: flex;
  flex-direction: column;
  gap: 16px;
  margin-bottom: 16px;
  min-height: 0;
}

.message-row {
  display: flex;
  gap: 10px;
  max-width: 85%;
  animation: msg-in 0.2s ease-out;
}

@keyframes msg-in {
  from { opacity: 0; transform: translateY(8px); }
  to   { opacity: 1; transform: translateY(0); }
}

.message-row.user {
  align-self: flex-end;
  flex-direction: row-reverse;
}

.message-row.assistant {
  align-self: flex-start;
}

.message-avatar {
  width: 32px;
  height: 32px;
  border-radius: var(--radius-full);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  font-size: 16px;
}

.message-row.user .message-avatar {
  background: var(--color-primary-100);
  color: var(--color-primary-600);
}

.message-row.assistant .message-avatar {
  background: var(--color-bg-muted);
  color: var(--color-text-secondary);
}

.message-bubble {
  padding: 10px 14px;
  border-radius: var(--radius-lg);
  font-size: var(--text-sm);
  line-height: 1.6;
  word-break: break-word;
  white-space: pre-wrap;
}

.message-row.user .message-bubble {
  background: var(--color-primary-500);
  color: #fff;
  border-bottom-right-radius: 4px;
}

.message-row.assistant .message-bubble {
  background: var(--color-bg-muted);
  color: var(--color-text-primary);
  border-bottom-left-radius: 4px;
}

/* ─── Loading dots ─── */

.loading-bubble {
  display: flex;
  align-items: center;
  min-height: 36px;
  padding: 10px 16px !important;
}

.dot-pulse {
  display: inline-flex;
  gap: 4px;
}

.dot-pulse::before,
.dot-pulse::after {
  content: '';
  display: inline-block;
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--color-text-tertiary);
  animation: dot-pulse 1.2s infinite ease-in-out;
}

.dot-pulse::before {
  animation-delay: -0.4s;
}

.dot-pulse::after {
  animation-delay: -0.2s;
}

@keyframes dot-pulse {
  0%, 80%, 100% { opacity: 0.3; transform: scale(0.8); }
  40%           { opacity: 1;   transform: scale(1); }
}

/* ─── Input ─── */

.chat-input-bar {
  display: flex;
  gap: 8px;
  align-items: flex-end;
  flex-shrink: 0;
  background: #fff;
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  padding: 12px 16px;
}

.chat-input-bar .el-textarea {
  flex: 1;
}

.send-btn {
  height: 56px !important;
  width: 80px;
  flex-shrink: 0;
}

/* ─── Empty state ─── */

.chat-messages .empty-state {
  margin: auto;
}

/* ─── Sidebar scrollbar ─── */

.sidebar-list::-webkit-scrollbar {
  width: 4px;
}

.sidebar-list::-webkit-scrollbar-thumb {
  background: var(--color-border);
  border-radius: 2px;
}

.sidebar-list::-webkit-scrollbar-track {
  background: transparent;
}

/* ─── Messages scrollbar ─── */

.chat-messages::-webkit-scrollbar {
  width: 6px;
}

.chat-messages::-webkit-scrollbar-thumb {
  background: var(--color-border);
  border-radius: 3px;
}

.chat-messages::-webkit-scrollbar-track {
  background: transparent;
}
</style>
