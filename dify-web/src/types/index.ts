export interface Provider {
  id: number
  name: string
  type: string
  endpoint: string
  models: string[]
  enabled: boolean
}

export interface Agent {
  id: number
  name: string
  systemPrompt: string
  modelProviderId: number
  modelName: string
  enabled: boolean
}

export interface Message {
  id: number
  role: 'user' | 'assistant' | 'system'
  content: string
  createdAt: string
}

export interface Conversation {
  id: number
  title: string
  agentId: number
  messages: Message[]
}

export interface Knowledge {
  id: number
  name: string
  description: string
  documentCount: number
}

export interface Workflow {
  id: number
  name: string
  description: string
  nodes: any[]
  edges: any[]
}
