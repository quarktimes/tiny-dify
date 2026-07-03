import { instance, post, del } from './request'
import type { PageResult } from '@/types/api'

export interface WorkflowItem {
  id: number
  name: string
  description: string
  status: string
  createdAt: string
  updatedAt: string
}

export interface WorkflowNodeDto {
  nodeKey: string
  name: string
  type: string
  config: Record<string, any>
  sortOrder: number
}

export interface WorkflowEdgeDto {
  sourceNodeKey: string
  targetNodeKey: string
  condition?: string
  sortOrder: number
}

export interface WorkflowSaveData {
  name: string
  description?: string
  status?: string
  nodes: WorkflowNodeDto[]
  edges: WorkflowEdgeDto[]
}

export function getWorkflowList(params: {
  page: number
  pageSize: number
  name?: string
}): Promise<PageResult<WorkflowItem>> {
  return instance
    .get('/v1/workflows', {
      params: { page: params.page, size: params.pageSize, name: params.name },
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

/** 获取所有工作流列表（用于下拉选择），无分页限制 */
export function getWorkflowOptions(): Promise<WorkflowItem[]> {
  return getWorkflowList({ page: 1, pageSize: 999 }).then((res) => res.records)
}

export function createWorkflow(data: WorkflowSaveData): Promise<any> {
  return post('/v1/workflows', data)
}

export function deleteWorkflow(id: number): Promise<void> {
  return del(`/v1/workflows/${id}`)
}
