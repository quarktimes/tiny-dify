<template>
  <header class="topbar">
    <div class="topbar-left">
      <el-breadcrumb separator="›">
        <el-breadcrumb-item :to="{ path: '/' }">首页</el-breadcrumb-item>
        <el-breadcrumb-item v-if="currentLabel">{{ currentLabel }}</el-breadcrumb-item>
      </el-breadcrumb>
    </div>

    <div class="topbar-right">
      <div class="user-info">
        <span class="user-name">Admin</span>
        <span class="user-avatar">A</span>
      </div>
    </div>
  </header>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()

const labelMap: Record<string, string> = {
  '/chat': '对话',
  '/agent': 'Agent 管理',
  '/provider': '模型管理',
}

const currentLabel = computed(() => labelMap[route.path] || '')
</script>

<style scoped>
.topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 56px;
  padding: 0 24px;
  background: #fff;
  border-bottom: 1px solid var(--color-border-light);
  flex-shrink: 0;
}

/* breadcrumb styling */
.topbar :deep(.el-breadcrumb) {
  font-size: var(--text-sm);
}

.topbar :deep(.el-breadcrumb__inner) {
  color: var(--color-text-tertiary) !important;
  font-weight: var(--weight-normal) !important;
}

.topbar :deep(.el-breadcrumb__inner.is-link) {
  color: var(--color-text-tertiary) !important;
}

.topbar :deep(.el-breadcrumb__inner.is-link:hover) {
  color: var(--color-primary-500) !important;
}

.topbar :deep(.el-breadcrumb__item:last-child .el-breadcrumb__inner) {
  color: var(--color-text-primary) !important;
  font-weight: var(--weight-medium) !important;
}

/* separator color */
.topbar :deep(.el-breadcrumb__separator) {
  color: var(--color-text-tertiary);
  font-weight: var(--weight-bold);
}

/* right side */
.topbar-right {
  display: flex;
  align-items: center;
  gap: 16px;
}

.user-info {
  display: flex;
  align-items: center;
  gap: 10px;
  cursor: pointer;
  padding: 4px 8px 4px 4px;
  border-radius: var(--radius-md);
  transition: background var(--transition-fast);
}

.user-info:hover {
  background: var(--color-bg-subtle);
}

.user-avatar {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border-radius: var(--radius-full);
  background: linear-gradient(135deg, var(--color-primary-400), var(--color-primary-500));
  color: #fff;
  font-size: var(--text-sm);
  font-weight: var(--weight-semibold);
}

.user-name {
  font-size: var(--text-sm);
  color: var(--color-text-primary);
  font-weight: var(--weight-medium);
}
</style>
