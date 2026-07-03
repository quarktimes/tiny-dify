import { instance, post, put, del } from './request'
import type { PageResult } from '@/types/api'

export interface McpToolVo {
  id: number
  name: string
  description: string
  inputSchema: string
  mcpServerId: number
  mcpServerName: string
}

export interface McpServerDetailVo {
  id: number
  name: string
  description: string
  protocol: string
  url: string
  config?: string
  enabled: boolean
  tools: McpToolVo[]
  createdAt: string
  updatedAt: string
}

export interface McpServerListVo {
  id: number
  name: string
  description: string
  protocol: string
  url: string
  enabled: boolean
  toolCount: number
  createdAt: string
}

export interface McpServerDebugResponse {
  result: string
  elapsedMs: number
}

export interface McpServerCreateRequest {
  name: string
  description?: string
  url: string
  config?: string
  enabled?: boolean
}

export interface McpServerUpdateRequest {
  name?: string
  description?: string
  url?: string
  config?: string
  enabled?: boolean
}

export function getMcpServerList(params: {
  page: number
  pageSize: number
}): Promise<PageResult<McpServerListVo>> {
  return instance
    .get('/v1/mcp-servers', {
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

export function getMcpServerDetail(id: number): Promise<McpServerDetailVo> {
  return instance.get(`/v1/mcp-servers/${id}`).then((res) => res.data.data)
}

export function createMcpServer(data: McpServerCreateRequest): Promise<McpServerDetailVo> {
  return post('/v1/mcp-servers', data)
}

export function updateMcpServer(id: number, data: McpServerUpdateRequest): Promise<McpServerDetailVo> {
  return put(`/v1/mcp-servers/${id}`, data)
}

export function deleteMcpServer(id: number): Promise<void> {
  return del(`/v1/mcp-servers/${id}`)
}

export function testMcpServer(id: number): Promise<string> {
  return post(`/v1/mcp-servers/${id}/test`)
}

export function debugMcpTool(
  id: number,
  toolName: string,
  arguments_: Record<string, any>,
): Promise<McpServerDebugResponse> {
  return post(`/v1/mcp-servers/${id}/debug`, { toolName, arguments: arguments_ })
}
