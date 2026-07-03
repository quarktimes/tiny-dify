<template>
  <div class="page-content">
    <div class="page-header">
      <div class="page-header-wrap">
        <h1 class="page-title">新建工作流</h1>
        <p class="page-desc">创建工作流，编排 AI 节点、条件分支和工具调用</p>
      </div>
      <div class="page-actions">
        <el-button class="btn-outline" @click="router.push('/workflows')">
          返回列表
        </el-button>
      </div>
    </div>

    <div class="card">
      <el-form
        ref="formRef"
        :model="form"
        :rules="formRules"
        label-width="100px"
        @submit.prevent="handleSubmit"
      >
        <el-form-item label="名称" prop="name">
          <el-input
            v-model="form.name"
            placeholder="例如：智能客服分类工作流"
            maxlength="100"
            show-word-limit
          />
        </el-form-item>

        <el-form-item label="描述" prop="description">
          <el-input
            v-model="form.description"
            type="textarea"
            :rows="2"
            placeholder="工作流的用途说明（可选）"
            maxlength="500"
            show-word-limit
          />
        </el-form-item>

        <el-form-item label="工作流配置" prop="configJson" class="config-item">
          <div class="config-editor">
            <div class="config-toolbar">
              <span class="config-toolbar-label">JSON 配置（节点和连线）</span>
              <el-button size="small" class="btn-outline" @click="formatJson">
                格式化
              </el-button>
            </div>
            <el-input
              v-model="form.configJson"
              type="textarea"
              :rows="20"
              placeholder="请输入工作流 JSON 配置"
              class="config-textarea"
            />
            <p v-if="jsonError" class="config-error">{{ jsonError }}</p>
            <p v-else class="config-hint">
              定义工作流的节点（nodes）和连线（edges），节点类型：start / end / llm / condition / api_call / knowledge_retrieval
            </p>
          </div>
        </el-form-item>

        <el-form-item>
          <el-button type="primary" :loading="submitting" @click="handleSubmit">
            创建
          </el-button>
          <el-button @click="router.push('/workflows')">取消</el-button>
        </el-form-item>
      </el-form>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import type { FormInstance, FormRules } from 'element-plus'
import { createWorkflow } from '@/api/workflow'
import { notifySuccess } from '@/utils/notify'

const router = useRouter()

const formRef = ref<FormInstance>()
const submitting = ref(false)
const jsonError = ref('')

const SAMPLE_WORKFLOW = {
  nodes: [
    { nodeKey: 'node_start', name: '开始', type: 'start', config: {}, sortOrder: 0 },
    {
      nodeKey: 'node_classify', name: '意图分类', type: 'llm',
      config: {
        prompt: `你是一个智能客服意图分类器。请分析用户的问题，判断属于以下哪个类别，只输出分类名称，不要输出其他内容。

类别：
1. order - 订单查询（物流、价格、下单等问题）
2. after_sale - 售后服务（退换货、退款、维修等问题）
3. general - 一般咨询（产品介绍、使用方法等）

用户问题：{{userMessage}}`,
        outputVariable: 'intent',
        model: 'gpt-4o-mini',
      },
      sortOrder: 1,
    },
    {
      nodeKey: 'node_condition', name: '意图判断', type: 'condition',
      config: { expression: '{{intent}}' },
      sortOrder: 2,
    },
    {
      nodeKey: 'node_order', name: '订单处理', type: 'llm',
      config: {
        prompt: `你是一个电商平台的订单客服助手。用户询问的是订单相关问题。

请根据以下信息回答：
- 耐心解答用户的订单相关问题
- 如果用户提供了订单号，请记录下来
- 对于物流问题，提供物流跟踪指引
- 对于价格问题，解释价格构成

用户问题：{{userMessage}}`,
        outputVariable: 'order_response',
        model: 'gpt-4o-mini',
      },
      sortOrder: 3,
    },
    {
      nodeKey: 'node_after_sale', name: '售后处理', type: 'llm',
      config: {
        prompt: `你是一个电商平台的售后服务助手。用户询问的是售后相关问题。

请根据以下信息回答：
- 耐心解答用户的售后问题
- 退换货政策说明
- 退款流程指引
- 维修申请说明

用户问题：{{userMessage}}`,
        outputVariable: 'after_sale_response',
        model: 'gpt-4o-mini',
      },
      sortOrder: 4,
    },
    {
      nodeKey: 'node_general', name: '一般咨询', type: 'llm',
      config: {
        prompt: `你是一个电商平台的智能客服助手。用户的问题属于一般咨询。

请根据以下信息回答：
- 热情友好地解答用户问题
- 产品功能介绍
- 使用指南

用户问题：{{userMessage}}`,
        outputVariable: 'general_response',
        model: 'gpt-4o-mini',
      },
      sortOrder: 5,
    },
    { nodeKey: 'node_end', name: '结束', type: 'end', config: { outputVariable: 'order_response' }, sortOrder: 6 },
  ],
  edges: [
    { sourceNodeKey: 'node_start', targetNodeKey: 'node_classify', sortOrder: 0 },
    { sourceNodeKey: 'node_classify', targetNodeKey: 'node_condition', sortOrder: 1 },
    { sourceNodeKey: 'node_condition', targetNodeKey: 'node_order', condition: 'order', sortOrder: 2 },
    { sourceNodeKey: 'node_condition', targetNodeKey: 'node_after_sale', condition: 'after_sale', sortOrder: 3 },
    { sourceNodeKey: 'node_condition', targetNodeKey: 'node_general', condition: 'general', sortOrder: 4 },
    { sourceNodeKey: 'node_order', targetNodeKey: 'node_end', sortOrder: 5 },
    { sourceNodeKey: 'node_after_sale', targetNodeKey: 'node_end', sortOrder: 6 },
    { sourceNodeKey: 'node_general', targetNodeKey: 'node_end', sortOrder: 7 },
  ],
}

const form = reactive({
  name: '',
  description: '',
  configJson: JSON.stringify(SAMPLE_WORKFLOW, null, 2),
})

const formRules: FormRules = {
  name: [{ required: true, message: '请输入工作流名称', trigger: 'blur' }],
}

function formatJson() {
  try {
    const parsed = JSON.parse(form.configJson)
    form.configJson = JSON.stringify(parsed, null, 2)
    jsonError.value = ''
  } catch (e: any) {
    jsonError.value = 'JSON 格式错误：' + e.message
  }
}

function parseConfig(): { nodes: any[]; edges: any[] } | null {
  try {
    const parsed = JSON.parse(form.configJson)
    if (!parsed.nodes || !Array.isArray(parsed.nodes)) {
      jsonError.value = '配置缺少 nodes 字段，且必须为数组'
      return null
    }
    if (!parsed.edges || !Array.isArray(parsed.edges)) {
      jsonError.value = '配置缺少 edges 字段，且必须为数组'
      return null
    }
    jsonError.value = ''
    return parsed
  } catch (e: any) {
    jsonError.value = 'JSON 格式错误：' + e.message
    return null
  }
}

async function handleSubmit() {
  jsonError.value = ''

  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  const config = parseConfig()
  if (!config) return

  submitting.value = true
  try {
    await createWorkflow({
      name: form.name,
      description: form.description || undefined,
      status: 'draft',
      nodes: config.nodes,
      edges: config.edges,
    })
    notifySuccess('工作流创建成功')
    router.push('/workflows')
  } catch {
    // handled by axios interceptor
  } finally {
    submitting.value = false
  }
}

</script>

<style scoped>
.config-item :deep(.el-form-item__content) {
  width: 100%;
}

.config-editor {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.config-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.config-toolbar-label {
  font-size: var(--text-sm);
  font-weight: var(--weight-medium);
  color: var(--color-text-secondary);
}

.config-textarea :deep(textarea) {
  font-family: var(--font-mono);
  font-size: var(--text-sm);
  line-height: 1.6;
}

.config-error {
  font-size: var(--text-sm);
  color: var(--color-error, #ef4444);
  margin: 0;
}

.config-hint {
  font-size: var(--text-sm);
  color: var(--color-text-tertiary);
  margin: 0;
}
</style>
