/**
 * 响应式断点 composable
 *
 * 单例模式，全局共享 isNarrow 状态，避免重复注册 resize 监听。
 */

import { ref } from 'vue'

const isNarrow = ref(false)
let initialized = false

export function useBreakpoint(breakpoint = 1200) {
  if (!initialized) {
    initialized = true

    function checkWidth() {
      isNarrow.value = window.innerWidth < breakpoint
    }

    if (typeof window !== 'undefined') {
      checkWidth()
      window.addEventListener('resize', checkWidth)
    }
  }

  return { isNarrow }
}
