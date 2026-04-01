<template>
  <div class="app-shell">
    <header class="top-bar">
      <div class="top-bar__title">协作式任务管理系统</div>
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
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const authStore = useAuthStore()

const isLoggedIn = computed(() => !!authStore.token)
const username = computed(() => authStore.userInfo?.username || '当前用户')

async function handleLogout() {
  authStore.logout()
  ElMessage.success('已退出登录')
  await router.replace('/login')
}
</script>

<style scoped>
.app-shell {
  min-height: 100vh;
  background: #f5f7fa;
}

.top-bar {
  height: 56px;
  padding: 0 24px;
  background-color: #3283f5;
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: space-between;
  box-sizing: border-box;
}

.top-bar__title {
  font-size: 22px;
  font-weight: 500;
}

.top-bar__actions {
  display: flex;
  align-items: center;
  gap: 12px;
}

.top-bar__user {
  font-size: 14px;
}

.logout-btn {
  border: none;
}

.app-main {
  min-height: calc(100vh - 56px);
}
</style>
