import { instance, post, put, del } from './request'
import type { PageResult } from '@/types/api'

export interface ProviderItem {
  id: number
  name: string
  providerType: string
  baseUrl: string
  enabled: boolean
  sortOrder: number
  createdAt: string

  healthStatus?: string
  latencyMs?: number
  failCount?: number
  errorMessage?: string
  modelCount?: number
}

export interface ProviderCreateData {
  name: string
  type: string
  baseUrl?: string
  authConfig?: Record<string, string>
  sortOrder?: number
  enabled?: boolean
}

export interface ProviderUpdateData {
  name?: string
  type?: string
  baseUrl?: string
  authConfig?: Record<string, string>
  sortOrder?: number
  enabled?: boolean
}

export interface ConnectionTestResult {
  success: boolean
  latencyMs: number
  modelCount: number
  errorMessage: string
}

export function getProviderList(params: {
  page: number
  pageSize: number
}): Promise<PageResult<ProviderItem>> {
  return instance
    .get('/v1/providers', {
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

export function createProvider(data: ProviderCreateData): Promise<ProviderItem> {
  return post('/v1/providers', data)
}

export function updateProvider(id: number, data: ProviderUpdateData): Promise<ProviderItem> {
  return put(`/v1/providers/${id}`, data)
}

export function deleteProvider(id: number): Promise<void> {
  return del(`/v1/providers/${id}`)
}

export function testConnection(id: number): Promise<ConnectionTestResult> {
  return post(`/v1/providers/${id}/test-connection`)
}

export function getProviderDetail(id: number): Promise<{
  provider: ProviderItem
  models: Array<{ id: number; providerId: number; modelCode: string; displayName: string; enabled: boolean }>
  health: Record<string, any> | null
}> {
  return instance.get(`/v1/providers/${id}`).then((res) => res.data.data)
}
