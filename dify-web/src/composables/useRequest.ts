import { ref, type Ref, type UnwrapRef } from 'vue'

/**
 * 请求状态管理 composable
 *
 * 自动管理 data / loading / error 三态，避免每个页面写 try-catch-finally。
 *
 * @example
 * ```ts
 * const { data, loading, error, execute } = useRequest(getProviderList)
 *
 * onMounted(() => execute({ page: 1, pageSize: 20 }))
 * ```
 */
export function useRequest<TParams extends any[], TData>(
  api: (...params: TParams) => Promise<TData>,
) {
  const data = ref<TData | null>(null) as Ref<TData | null>
  const loading = ref(false)
  const error = ref<Error | null>(null)

  let isCanceled = false

  async function execute(...params: TParams): Promise<TData | null> {
    loading.value = true
    error.value = null
    isCanceled = false

    try {
      const result = await api(...params)
      if (!isCanceled) {
        data.value = result as UnwrapRef<TData>
      }
      return result
    } catch (e) {
      if (!isCanceled) {
        error.value = e as Error
      }
      throw e
    } finally {
      if (!isCanceled) {
        loading.value = false
      }
    }
  }

  function cancel() {
    isCanceled = true
    loading.value = false
  }

  function reset() {
    data.value = null
    loading.value = false
    error.value = null
    isCanceled = false
  }

  return { data, loading, error, execute, cancel, reset }
}
