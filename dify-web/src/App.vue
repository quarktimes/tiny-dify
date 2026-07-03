<template>
  <div class="app-layout">
    <Sidebar v-model="sidebarCollapsed" />
    <div class="app-main" :class="{ expanded: sidebarCollapsed }">
      <TopBar />
      <main class="app-content">
        <router-view />
      </main>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, watch } from 'vue'
import Sidebar from '@/components/Sidebar.vue'
import TopBar from '@/components/TopBar.vue'
import { useBreakpoint } from '@/composables/useBreakpoint'

const sidebarCollapsed = ref(false)
const { isNarrow } = useBreakpoint()

watch(isNarrow, (val) => {
  sidebarCollapsed.value = val
})
</script>

<style>
* {
  margin: 0;
  padding: 0;
  box-sizing: border-box;
}

html, body, #app {
  height: 100%;
  font-family: var(--font-sans);
  font-size: var(--text-base);
  color: var(--color-text-primary);
  background: var(--color-bg-subtle);
  -webkit-font-smoothing: antialiased;
  -moz-osx-font-smoothing: grayscale;
}

.app-layout {
  display: flex;
  height: 100vh;
}

.app-main {
  flex: 1;
  display: flex;
  flex-direction: column;
  margin-left: var(--sidebar-width);
  min-width: 0;
  transition: margin-left var(--transition-base);
}

.app-main.expanded {
  margin-left: var(--sidebar-collapsed);
}

.app-content {
  flex: 1;
  padding: 24px;
  overflow-y: auto;
  background: var(--color-bg-subtle);
}
</style>
