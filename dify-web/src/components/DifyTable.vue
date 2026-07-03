<template>
  <div class="dify-table">
    <el-table
      :data="data"
      v-loading="loading"
      stripe
      :border="border"
      style="width: 100%"
      @sort-change="handleSortChange"
      row-key="id"
    >
      <el-table-column
        v-for="col in resolvedColumns"
        :key="col.key"
        :prop="col.prop as string"
        :label="col.label"
        :width="col.width"
        :min-width="col.minWidth"
        :align="col.align || 'left'"
        :sortable="col.sortable"
      >
        <template #default="{ row, $index }">
          <slot
            :name="col.slot"
            :row="row"
            :index="$index"
            :column="col"
          >
            <span :class="{ 'cell-mono': col.mono }">
              {{ col.formatter ? col.formatter(row) : (col.prop ? row[col.prop] : '') }}
            </span>
          </slot>
        </template>
      </el-table-column>

      <template #empty>
        <el-empty :description="emptyText" />
      </template>
    </el-table>

    <div v-if="pagination && total > 0" class="dify-table-footer">
      <el-pagination
        v-model:current-page="page"
        v-model:page-size="pageSize"
        :total="total"
        :page-sizes="pageSizeOptions"
        :layout="paginationLayout"
        background
        small
      />
    </div>
  </div>
</template>

<script setup lang="ts" generic="T extends Record<string, any>">
import { ref, computed, onMounted, onUnmounted, watch } from 'vue'
import type { PageResult } from '@/types/api'
import { useBreakpoint } from '@/composables/useBreakpoint'

export interface DifyColumn<T = any> {
  label: string
  prop?: keyof T | string
  width?: string | number
  minWidth?: string | number
  align?: 'left' | 'center' | 'right'
  slot?: string
  sortable?: boolean
  mono?: boolean
  formatter?: (row: T) => string | number
  /** 窄屏（< 1200px）时隐藏该列 */
  hideOnNarrow?: boolean
}

const props = withDefaults(defineProps<{
  columns: DifyColumn<T>[]
  api: (params: { page: number; pageSize: number }) => Promise<PageResult<T>>
  pagination?: boolean
  pageSize?: number
  border?: boolean
  emptyText?: string
  pageSizeOptions?: number[]
  paginationLayout?: string
}>(), {
  pagination: true,
  pageSize: 20,
  border: false,
  emptyText: '暂无数据',
  pageSizeOptions: () => [10, 20, 50, 100],
  paginationLayout: 'total, sizes, prev, pager, next',
})

const data = ref<T[]>([])
const total = ref(0)
const page = ref(1)
const pageSize = ref(props.pageSize)
const loading = ref(false)

const { isNarrow } = useBreakpoint()
let isActive = false

const resolvedColumns = computed<DifyColumn<T>[]>(() =>
  props.columns
    .filter((col) => !(isNarrow.value && col.hideOnNarrow))
    .map((col, i) => ({
      ...col,
      key: (col.prop as string) || `_col_${i}`,
    }))
)

async function fetchData() {
  loading.value = true
  try {
    const res = await props.api({ page: page.value, pageSize: pageSize.value })
    if (!isActive) return
    data.value = res.records
    total.value = res.total
  } catch {
    // error handled by axios interceptor
  } finally {
    if (isActive) loading.value = false
  }
}

watch([page, pageSize], () => {
  if (!isActive) return
  fetchData()
})

onMounted(() => {
  isActive = true
  fetchData()
})

onUnmounted(() => {
  isActive = false
})

function refresh() {
  fetchData()
}

function handleSortChange(sort: { prop?: string; order?: string }) {
  // future: emit sort-change for server-side sorting
}

defineExpose({ refresh })
</script>

<style scoped>
.hify-table {
  background: #fff;
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  overflow: hidden;
}

.hify-table :deep(.el-table) {
  border: none;
  --el-table-border-color: var(--color-border-light);
  --el-table-header-bg-color: var(--color-bg-subtle);
  --el-table-header-text-color: var(--color-text-secondary);
  --el-table-row-hover-bg-color: var(--color-bg-hover, #f4f6fb);
}

.hify-table :deep(.el-table th.el-table__cell) {
  font-weight: var(--weight-medium);
  font-size: var(--text-sm);
  background-color: var(--color-bg-subtle);
}

.hify-table :deep(.el-table .cell) {
  font-size: var(--text-sm);
  color: var(--color-text-primary);
}

.cell-mono {
  font-family: var(--font-mono);
  font-size: var(--text-xs);
}

.hify-table-footer {
  display: flex;
  justify-content: flex-end;
  padding: 12px 20px;
  border-top: 1px solid var(--color-border-light);
}

.hify-table-footer :deep(.el-pagination) {
  font-weight: var(--weight-normal);
}

.hify-table-footer :deep(.el-pagination.is-background .el-pager__item.is-active) {
  background: var(--color-primary-500);
}
</style>
