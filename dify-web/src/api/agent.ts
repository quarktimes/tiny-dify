import { instance, post, put, del } from './request'
import type { PageResult } from '@/types/api'

export interface AgentItem {
  id: number
  name: string
  description: string
  providerId: number
  providerName: string
  modelName: string
  enabled: boolean
  toolCount: number
  createdAt: string
}

export interface AgentDetail {
  id: number
  name: string
  description: string
  systemPrompt: string
  providerId: number
  providerName: string | null
  modelName: string
  temperature: number
  topP: number
  maxTokens: number
  maxContextTurns: number
  enabled: boolean
  sortOrder: number
  createdAt: string
  updatedAt: string
  tools: AgentTool[]
  workflowId: number | null
}

export interface AgentTool {
  id: number
  toolId: number
  toolName: string
  mcpServerId: number
  mcpServerName: string
}

export interface McpToolOption {
  id: number
  name: string
  description: string
  mcpServerId: number
  mcpServerName: string
}

export interface AgentCreateData {
  name: string
  description?: string
  systemPrompt: string
  providerId: number
  modelName: string
  temperature?: number
  topP?: number
  maxTokens?: number
  maxContextTurns?: number
  toolIds?: number[]
  workflowId?: number | null
}

export interface AgentUpdateData {
  name?: string
  description?: string
  systemPrompt?: string
  providerId?: number
  modelName?: string
  temperature?: number
  topP?: number
  maxTokens?: number
  maxContextTurns?: number
  toolIds?: number[]
  workflowId?: number | null
}

export interface ModelOption {
  providerId: number
  providerName: string
  modelCode: string
  displayName: string
}

export function getAgentList(params: {
  page: number
  pageSize: number
}): Promise<PageResult<AgentItem>> {
  return instance
    .get('/v1/agents', {
      params: { page: params.page, size: params.pageSize },
    })
    .then((res) => {
      const body = res.data
      return {
        records: body.data ?? [],
        total: body.total ?? 0,
        page: body.page ?? params.page,
        size: body.size ?? params.pageSize,
      }
    })
}

export function getAgentDetail(id: number): Promise<AgentDetail> {
  return instance.get(`/v1/agents/${id}`).then((res) => res.data.data)
}

export function createAgent(data: AgentCreateData): Promise<AgentDetail> {
  return post('/v1/agents', data)
}

export function updateAgent(id: number, data: AgentUpdateData): Promise<AgentDetail> {
  return put(`/v1/agents/${id}`, data)
}

export function deleteAgent(id: number): Promise<void> {
  return del(`/v1/agents/${id}`)
}

export function putAgentTools(id: number, toolIds: number[]): Promise<AgentDetail> {
  return put(`/v1/agents/${id}/tools`, toolIds)
}

export function getMcpTools(): Promise<McpToolOption[]> {
  return instance.get('/v1/mcp-tools').then((res) => res.data.data ?? [])
}

export function getModelOptions(): Promise<ModelOption[]> {
  return instance.get('/v1/models').then((res) => res.data.data ?? [])
}

