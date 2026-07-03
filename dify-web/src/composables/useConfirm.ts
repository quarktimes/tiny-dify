import { ElMessage, ElMessageBox } from 'element-plus'
import type { Action } from 'element-plus'

export interface ConfirmOptions {
  /** 确认文案，默认 "确定要删除吗？此操作不可撤销" */
  message?: string
  /** 标题，默认 "确认删除" */
  title?: string
  /** 确认按钮文案，默认 "确认删除" */
  confirmText?: string
  /** 删除成功后提示文案，默认 "删除成功" */
  successMsg?: string
}

/**
 * 删除确认 composable
 *
 * 一行代码完成 "确认删除 → 调接口 → 提示成功" 全流程。
 *
 * @example
 * ```ts
 * const { confirmDelete } = useConfirm()
 *
 * async function handleDelete(id: number) {
 *   await confirmDelete({
 *     api: () => delAgent(id),
 *   })
 *   refreshTable()
 * }
 * ```
 */
export function useConfirm() {
  async function confirmDelete<T = any>(options: {
    message?: string
    title?: string
    confirmText?: string
    successMsg?: string
    api: () => Promise<T>
  }): Promise<T> {
    const {
      message = '确定要删除吗？此操作不可撤销',
      title = '确认删除',
      confirmText = '确认删除',
      successMsg = '删除成功',
      api,
    } = options

    await ElMessageBox.confirm(message, title, {
      confirmButtonText: confirmText,
      cancelButtonText: '取消',
      type: 'warning',
      buttonSize: 'default',
      distinguishCancelAndClose: true,
    })

    const result = await api()

    ElMessage.success(successMsg)
    return result
  }

  return { confirmDelete }
}
