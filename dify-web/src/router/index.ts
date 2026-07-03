import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'

const routes: RouteRecordRaw[] = [
  {
    path: '/',
    redirect: '/chat',
  },
  {
    path: '/provider',
    name: 'Provider',
    component: () => import('@/views/provider/ProviderList.vue'),
  },
  {
    path: '/agent',
    name: 'Agent',
    component: () => import('@/views/AgentList.vue'),
  },
  {
    path: '/chat',
    name: 'Chat',
    component: () => import('@/views/ChatView.vue'),
  },
  {
    path: '/knowledge-bases',
    name: 'KnowledgeBases',
    component: () => import('@/views/knowledge/KnowledgeBaseList.vue'),
  },
  {
    path: '/knowledge-bases/:id/documents',
    name: 'KnowledgeDocuments',
    component: () => import('@/views/knowledge/DocumentList.vue'),
  },
  {
    path: '/mcp-servers',
    name: 'McpServers',
    component: () => import('@/views/mcp/McpServerList.vue'),
  },
  {
    path: '/mcp-servers/:id',
    name: 'McpServerDetail',
    component: () => import('@/views/mcp/McpServerDetail.vue'),
  },
  {
    path: '/workflows',
    name: 'Workflows',
    component: () => import('@/views/workflow/WorkflowList.vue'),
  },
  {
    path: '/workflows/create',
    name: 'WorkflowCreate',
    component: () => import('@/views/workflow/WorkflowCreate.vue'),
  },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

export default router
