<template>
  <div class="app-shell">
    <header class="top-bar">
      <div class="top-bar__brand">
        <span class="top-bar__logo" aria-hidden="true" />
        <div class="top-bar__titles">
          <div class="top-bar__title">协作式任务管理系统</div>
          <div class="top-bar__subtitle">Lab2 · 团队协作</div>
        </div>
      </div>
      <nav v-if="isLoggedIn" class="top-bar__nav">
        <router-link
          to="/my-tasks"
          class="top-bar__nav-link"
          :class="{ 'is-active': route.path.startsWith('/my-tasks') }"
        >
          我的任务
        </router-link>
        <router-link
          to="/tasks"
          class="top-bar__nav-link"
          :class="{ 'is-active': route.path.startsWith('/tasks') }"
        >
          个人任务
        </router-link>
        <router-link
          to="/teams"
          class="top-bar__nav-link"
          :class="{ 'is-active': route.path.startsWith('/teams') }"
        >
          我的团队
        </router-link>
      </nav>
      <div v-if="isLoggedIn" class="top-bar__actions">
        <span class="top-bar__user">{{ username }}</span>
        <el-button class="logout-btn" @click="handleLogout">退出登录</el-button>
      </div>
    </header>

    <main class="app-main">
      <router-view />
    </main>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()

const isLoggedIn = computed(() => !!authStore.userInfo)
const username = computed(() => authStore.userInfo?.username || '当前用户')

async function handleLogout() {
  await authStore.logout()
  ElMessage.success('已退出登录')
  await router.replace('/login')
}
</script>

<style scoped>
.app-shell {
  min-height: 100vh;
}

.top-bar {
  position: sticky;
  top: 0;
  z-index: 100;
  padding: 12px var(--space-4);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  flex-wrap: wrap;
  box-sizing: border-box;
  border-bottom: 1px solid var(--border);
  background: linear-gradient(
    180deg,
    rgba(255, 255, 255, 0.08) 0%,
    rgba(255, 255, 255, 0.04) 100%
  );
  backdrop-filter: blur(14px);
  box-shadow: var(--shadow-glow);
}

.top-bar__brand {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  min-width: 0;
}

.top-bar__logo {
  width: 10px;
  height: 10px;
  border-radius: 999px;
  background: linear-gradient(135deg, var(--brand), var(--brand-2));
  box-shadow: 0 0 18px var(--brand-glow);
  flex-shrink: 0;
}

.top-bar__titles {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.top-bar__title {
  font-size: 17px;
  font-weight: 600;
  letter-spacing: 0.02em;
  color: var(--text);
  line-height: 1.2;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.top-bar__subtitle {
  font-size: 11px;
  color: var(--text-faint);
  line-height: 1;
}

.top-bar__nav {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  flex: 1;
  justify-content: center;
}

.top-bar__nav-link {
  padding: 8px 14px;
  border-radius: 999px;
  border: 1px solid transparent;
  color: var(--text-muted);
  text-decoration: none;
  transition:
    color 0.15s ease,
    background 0.15s ease,
    border-color 0.15s ease,
    box-shadow 0.15s ease;
}

.top-bar__nav-link:hover,
.top-bar__nav-link.is-active {
  color: var(--text);
  border-color: rgba(72, 166, 255, 0.35);
  background: rgba(72, 166, 255, 0.12);
  box-shadow: 0 0 0 3px rgba(72, 166, 255, 0.08);
}

.top-bar__actions {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  flex-shrink: 0;
}

.top-bar__user {
  font-size: 13px;
  font-weight: 500;
  color: rgba(255, 255, 255, 0.9);
  padding: 6px 12px;
  border-radius: 999px;
  border: 1px solid rgba(72, 166, 255, 0.35);
  background: rgba(72, 166, 255, 0.10);
  box-shadow: 0 0 0 3px rgba(72, 166, 255, 0.08);
  max-width: 200px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.logout-btn {
  border: 1px solid var(--border);
  background: rgba(255, 255, 255, 0.06);
  color: var(--text);
}

.logout-btn:hover {
  border-color: rgba(72, 166, 255, 0.45);
  color: var(--brand);
  background: rgba(72, 166, 255, 0.12);
}

.app-main {
  min-height: calc(100vh - 56px);
  padding: var(--space-4);
  box-sizing: border-box;
}

@media (max-width: 920px) {
  .top-bar__nav {
    width: 100%;
    justify-content: flex-start;
    order: 3;
  }
}
</style>
