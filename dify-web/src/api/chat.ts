import { instance } from './request'
import type { AgentItem } from './agent'

export interface ChatSession {
  id: number
  title: string
  agentId: number
  createdAt: string
  updatedAt: string
}

export interface ChatMessage {
  id: number
  sessionId: number
  role: 'user' | 'assistant'
  content: string
  tokens: number
  modelName: string
  latencyMs: number
  createdAt: string
}

export function getAgentList(): Promise<AgentItem[]> {
  return instance.get('/v1/agents', { params: { page: 1, size: 100 } }).then((res) => {
    return res.data.data ?? []
  })
}

export function createSession(agentId: number): Promise<ChatSession> {
  return instance.post('/v1/chat/sessions', { agentId }).then((res) => res.data.data)
}

export function getSessionList(agentId: number): Promise<ChatSession[]> {
  return instance.get('/v1/chat/sessions', { params: { agentId } }).then((res) => res.data.data ?? [])
}

export function getSessionMessages(sessionId: number): Promise<ChatMessage[]> {
  return instance.get(`/v1/chat/sessions/${sessionId}/messages`).then((res) => res.data.data ?? [])
}

export function deleteSession(sessionId: number): Promise<void> {
  return instance.delete(`/v1/chat/sessions/${sessionId}`)
}

/**
 * 手动发送消息并返回 Response（用于 SSE 流式读取）。
 * 用 fetch 而不用 axios，因为 axios 不支持 streaming response。
 */
export function sendMessageStream(
  baseUrl: string,
  sessionId: number | null,
  agentId: number | null,
  content: string,
): Promise<Response> {
  const body: Record<string, any> = { content }
  if (sessionId != null) body.sessionId = sessionId
  if (agentId != null) body.agentId = agentId

  return fetch(`${baseUrl}/api/v1/chat/send-message`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Accept: 'text/event-stream' },
    body: JSON.stringify(body),
  })
}
