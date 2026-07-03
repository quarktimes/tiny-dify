import { ElMessage } from 'element-plus'

const DEFAULT_OFFSET = 24
const DEFAULT_DURATION = 3000
const ERROR_DURATION = 4000

/**
 * 统一通知封装
 *
 * 底层调用 ElMessage，统一 duration 和样式。
 *
 * @example
 * ```ts
 * notifySuccess('创建成功')
 * notifyError('操作失败，请重试')
 * notifyWarning('该操作不可撤销')
 * ```
 */
export function notifySuccess(message: string, duration = DEFAULT_DURATION) {
  ElMessage.success({
    message,
    duration,
    offset: DEFAULT_OFFSET,
  })
}

export function notifyError(message: string, duration = ERROR_DURATION) {
  ElMessage.error({
    message,
    duration,
    offset: DEFAULT_OFFSET,
  })
}

export function notifyWarning(message: string, duration = DEFAULT_DURATION) {
  ElMessage.warning({
    message,
    duration,
    offset: DEFAULT_OFFSET,
  })
}
