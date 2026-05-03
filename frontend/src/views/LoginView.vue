<template>
  <div class="login-container">
    <div class="login-card">
      <div class="auth-card__head">
        <h2 class="auth-card__title">用户登录</h2>
        <p class="auth-card__subtitle">欢迎回来，请使用账号密码登录</p>
      </div>

      <el-form :model="form" class="login-form">
        <el-form-item label="用户名">
          <el-input v-model="form.username" placeholder="请输入用户名" />
        </el-form-item>
        <el-form-item label="密码">
          <el-input v-model="form.password" type="password" placeholder="请输入密码" />
        </el-form-item>

        <el-form-item>
          <el-button type="primary" @click="handleLogin" class="login-btn">
            登录
          </el-button>
        </el-form-item>
      </el-form>

      <div class="link">
        没有账号？<router-link to="/register">立即注册</router-link>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { ElMessage } from 'element-plus'

const router = useRouter()
const authStore = useAuthStore()

const form = ref({
  username: '',
  password: ''
})

const handleLogin = async () => {
  if (!form.value.username || !form.value.password) {
    ElMessage.warning('用户名和密码不能为空')
    return
  }
  try {
    await authStore.login(form.value)
    ElMessage.success('登录成功')
    router.push('/my-tasks')
  } catch {
    // 错误提示已由 src/api/request.js 响应拦截器统一处理
  }
}
</script>

<style scoped>
.login-container {
  min-height: calc(100vh - 56px);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: var(--space-4);
  box-sizing: border-box;
}
.login-card {
  width: 100%;
  max-width: 420px;
  padding: var(--space-5);
  border-radius: var(--radius-card);
  border: 1px solid var(--border);
  background: var(--surface);
  box-shadow: var(--shadow-md);
  backdrop-filter: blur(14px);
  animation: scale-in 0.45s ease-out;
}

.auth-card__head {
  margin-bottom: var(--space-3);
}

.auth-card__title {
  margin: 0;
  font-size: 22px;
  font-weight: 700;
  letter-spacing: 0.02em;
  color: var(--text);
}

.auth-card__subtitle {
  margin: var(--space-2) 0 0;
  font-size: 13px;
  line-height: 1.5;
  color: var(--text-muted);
}

.login-form {
  margin-top: var(--space-3);
}

.login-btn {
  width: 100%;
  height: 44px;
}

.link {
  text-align: center;
  margin-top: var(--space-3);
  font-size: 13px;
  color: var(--text-muted);
}


@keyframes scale-in {
  from {
    opacity: 0;
    transform: scale(0.95);
  }
  to {
    opacity: 1;
    transform: scale(1);
  }
}
</style>
