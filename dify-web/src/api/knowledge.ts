import { instance, post, put, del } from './request'
import type { PageResult } from '@/types/api'

export interface KnowledgeBaseItem {
  id: number
  name: string
  description: string
  enabled: boolean
  documentCount: number
  createdAt: string
  updatedAt: string
}

export interface KnowledgeBaseDetail {
  id: number
  name: string
  description: string
  enabled: boolean
  documentCount: number
  createdAt: string
  updatedAt: string
}

export function getKnowledgeBaseList(params: {
  page: number
  pageSize: number
  name?: string
}): Promise<PageResult<KnowledgeBaseItem>> {
  return instance
    .get('/v1/knowledge-bases', {
      params: { page: params.page, size: params.pageSize, name: params.name || undefined },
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

export function getKnowledgeBaseDetail(id: number): Promise<KnowledgeBaseDetail> {
  return instance.get(`/v1/knowledge-bases/${id}`).then((res) => res.data.data)
}

export function createKnowledgeBase(data: { name: string; description?: string }): Promise<KnowledgeBaseItem> {
  return post('/v1/knowledge-bases', data)
}

export function updateKnowledgeBase(id: number, data: { name?: string; description?: string; enabled?: boolean }): Promise<KnowledgeBaseItem> {
  return put(`/v1/knowledge-bases/${id}`, data)
}

export function deleteKnowledgeBase(id: number): Promise<void> {
  return del(`/v1/knowledge-bases/${id}`)
}

// ========== 文档管理 ==========

export interface DocumentItem {
  id: number
  knowledgeBaseId: number
  fileName: string
  fileSize: number
  fileType: string
  chunkCount: number
  /** PENDING / PROCESSING / DONE / FAILED */
  status: string
  errorMessage: string | null
  createdAt: string
}

export function getDocumentList(
  kbId: number,
  params: { page: number; pageSize: number },
): Promise<PageResult<DocumentItem>> {
  return instance
    .get(`/v1/knowledge-bases/${kbId}/documents`, {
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

export function getDocument(id: number): Promise<DocumentItem> {
  return instance.get(`/v1/documents/${id}`).then((res) => res.data.data)
}

export function deleteDocument(id: number): Promise<void> {
  return del(`/v1/documents/${id}`)
}

export function getDocumentChunks(id: number): Promise<ChunkItem[]> {
  return instance.get(`/v1/documents/${id}/chunks`).then((res) => res.data.data ?? [])
}

export interface ChunkItem {
  chunkIndex: number
  content: string
  tokenCount: number
}
