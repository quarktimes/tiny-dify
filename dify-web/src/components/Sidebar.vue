<template>
  <aside class="sidebar" :class="{ collapsed: modelValue }">
    <!-- Logo -->
    <div class="sidebar-header">
      <router-link to="/" class="logo">
        <span class="logo-icon">H</span>
        <div v-show="!modelValue" class="logo-text-wrap">
          <span class="logo-text">tiny-dify</span>
          <span class="logo-sub">AI Agent Platform</span>
        </div>
      </router-link>
    </div>

    <!-- Navigation -->
    <nav class="sidebar-nav">
      <router-link
        v-for="item in menuItems"
        :key="item.path"
        :to="item.path"
        class="nav-item"
        :class="{ active: isActive(item.path) }"
      >
        <el-icon class="nav-icon">
          <component :is="item.icon" />
        </el-icon>
        <span v-show="!modelValue" class="nav-label">{{ item.label }}</span>
        <div v-if="isActive(item.path) && !modelValue" class="nav-indicator" />
      </router-link>
    </nav>

    <!-- Spacer -->
    <div class="sidebar-spacer" />

    <!-- Footer -->
    <div class="sidebar-footer">
      <div class="footer-collapse" @click="$emit('update:modelValue', !modelValue)">
        <el-icon :class="{ rotated: modelValue }">
          <ArrowLeft />
        </el-icon>
        <span v-show="!modelValue">收起</span>
      </div>
      <span v-show="!modelValue" class="footer-version">v1.0.0</span>
    </div>
  </aside>
</template>

<script setup lang="ts">
import { useRoute } from 'vue-router'
import { Setting, User, ChatDotRound, Folder, ArrowLeft, Collection, Connection } from '@element-plus/icons-vue'

defineProps<{
  modelValue: boolean
}>()

defineEmits<{
  'update:modelValue': [value: boolean]
}>()

const route = useRoute()

const menuItems = [
  { path: '/chat', label: '对话', icon: ChatDotRound },
  { path: '/agent', label: 'Agent 管理', icon: User },
  { path: '/knowledge-bases', label: '知识库', icon: Folder },
  { path: '/mcp-servers', label: 'MCP 管理', icon: Connection },
  { path: '/workflows', label: '工作流', icon: Collection },
  { path: '/provider', label: '模型管理', icon: Setting },
]

function isActive(path: string): boolean {
  return route.path === path || route.path.startsWith(path + '/')
}
</script>

<style scoped>
.sidebar {
  position: fixed;
  top: 0;
  left: 0;
  z-index: 100;
  display: flex;
  flex-direction: column;
  width: var(--sidebar-width);
  height: 100vh;
  background: var(--color-bg-sidebar);
  border-right: 1px solid rgba(255, 255, 255, 0.04);
  transition: width var(--transition-base);
  overflow: hidden;
  user-select: none;
}

.sidebar.collapsed {
  width: var(--sidebar-collapsed);
}

/* ========== Header / Logo ========== */

.sidebar-header {
  flex-shrink: 0;
  padding: 20px 20px 24px;
}

.sidebar.collapsed .sidebar-header {
  padding: 20px 12px 24px;
}

.logo {
  display: flex;
  align-items: center;
  gap: 12px;
  text-decoration: none;
}

.logo-icon {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  border-radius: 10px;
  background: linear-gradient(135deg, var(--color-primary-400), var(--color-primary-600));
  font-family: var(--font-sans);
  font-size: 18px;
  font-weight: var(--weight-bold);
  color: #fff;
}

.logo-text-wrap {
  display: flex;
  flex-direction: column;
  gap: 1px;
  overflow: hidden;
  white-space: nowrap;
}

.logo-text {
  font-size: 18px;
  font-weight: var(--weight-bold);
  background: linear-gradient(135deg, var(--color-primary-300), var(--color-primary-400));
  -webkit-background-clip: text;
  background-clip: text;
  -webkit-text-fill-color: transparent;
  letter-spacing: -0.3px;
}

.logo-sub {
  font-size: var(--text-xs);
  color: var(--color-text-tertiary);
  letter-spacing: 1.2px;
  text-transform: uppercase;
  font-weight: var(--weight-medium);
}

/* ========== Navigation ========== */

.sidebar-nav {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: 0 8px;
  overflow-y: auto;
  overflow-x: hidden;
}

.nav-item {
  position: relative;
  display: flex;
  align-items: center;
  gap: 12px;
  height: 40px;
  padding: 0 12px;
  border-radius: var(--radius-md);
  text-decoration: none;
  color: var(--color-text-sidebar);
  font-size: var(--text-base);
  font-weight: var(--weight-medium);
  transition: all var(--transition-fast);
  overflow: hidden;
  white-space: nowrap;
}

.sidebar.collapsed .nav-item {
  justify-content: center;
  padding: 0;
}

.nav-item:hover {
  background: var(--color-bg-sidebar-hover);
  color: var(--color-text-sidebar-hover);
}

.nav-item.active {
  background: var(--color-bg-sidebar-active);
  color: var(--color-text-sidebar-active);
}

.nav-item.active::before {
  content: '';
  position: absolute;
  left: 0;
  top: 50%;
  transform: translateY(-50%);
  width: 3px;
  height: 20px;
  border-radius: 0 3px 3px 0;
  background: var(--color-primary-400);
  box-shadow: 0 0 8px rgba(129, 140, 248, 0.4);
}

.sidebar.collapsed .nav-item.active::before {
  display: none;
}

.nav-icon {
  flex-shrink: 0;
  font-size: 18px;
}

.nav-label {
  overflow: hidden;
  text-overflow: ellipsis;
}

.nav-indicator {
  position: absolute;
  /* already handled by ::before */
}

/* scrollbar styling */
.sidebar-nav::-webkit-scrollbar {
  width: 3px;
}

.sidebar-nav::-webkit-scrollbar-thumb {
  background: rgba(255, 255, 255, 0.08);
  border-radius: 3px;
}

/* ========== Spacer ========== */

.sidebar-spacer {
  flex-shrink: 0;
  height: 1px;
  margin: 8px 16px;
  background: rgba(255, 255, 255, 0.06);
}

/* ========== Footer ========== */

.sidebar-footer {
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 8px 8px 16px;
}

.sidebar.collapsed .sidebar-footer {
  align-items: center;
  padding: 8px 0 16px;
}

.footer-collapse {
  display: flex;
  align-items: center;
  gap: 12px;
  height: 36px;
  padding: 0 12px;
  border-radius: var(--radius-md);
  color: var(--color-text-sidebar);
  font-size: var(--text-sm);
  cursor: pointer;
  transition: all var(--transition-fast);
}

.sidebar.collapsed .footer-collapse {
  justify-content: center;
  padding: 0;
  width: 36px;
}

.footer-collapse:hover {
  background: var(--color-bg-sidebar-hover);
  color: var(--color-text-sidebar-hover);
}

.footer-collapse .el-icon {
  font-size: 16px;
  transition: transform var(--transition-base);
}

.footer-collapse .el-icon.rotated {
  transform: rotate(180deg);
}

.footer-version {
  padding: 0 12px;
  font-size: var(--text-xs);
  color: var(--color-text-tertiary);
  font-family: var(--font-mono);
}

.sidebar.collapsed .footer-version {
  display: none;
}
</style>
