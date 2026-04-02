<template>
  <div class="register-container">
    <div class="register-card">
      <div class="auth-card__head">
        <h2 class="auth-card__title">用户注册</h2>
        <p class="auth-card__subtitle">创建账号后即可管理你的任务</p>
      </div>

      <el-form :model="form" class="register-form">
        <el-form-item label="用户名">
          <el-input v-model="form.username" placeholder="4~20位，只允许字母、数字、下划线" />
        </el-form-item>
        <el-form-item label="密码">
          <el-input v-model="form.password" type="password" placeholder="至少6位，须同时含字母与数字" />
        </el-form-item>
        <el-form-item label="确认密码">
          <el-input v-model="form.confirmPwd" type="password" placeholder="再次输入密码" />
        </el-form-item>

        <el-form-item>
          <el-button type="primary" @click="handleRegister" class="register-btn">
            注册
          </el-button>
        </el-form-item>
      </el-form>

      <div class="link">
        已有账号？<router-link to="/login">立即登录</router-link>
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
  password: '',
  confirmPwd: ''
})

const handleRegister = async () => {
  if (!/^[a-zA-Z0-9_]{4,20}$/.test(form.value.username)) {
    ElMessage.warning('用户名需为 4~20 位字母、数字或下划线')
    return
  }

  if (!/^(?=.*[A-Za-z])(?=.*\d).{6,}$/.test(form.value.password)) {
    ElMessage.warning('密码至少 6 位，且必须同时包含字母和数字')
    return
  }

  if (form.value.password !== form.value.confirmPwd) {
    ElMessage.error('两次密码不一致')
    return
  }

  try {
    await authStore.register({
      username: form.value.username,
      password: form.value.password
    })
    ElMessage.success('注册成功')
    router.push('/login')
  } catch {
    // 错误提示已由 src/api/request.js 响应拦截器统一处理
  }
}
</script>

<style scoped>
.register-container {
  min-height: calc(100vh - 56px);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: var(--space-4);
  box-sizing: border-box;
}

.register-card {
  width: 100%;
  max-width: 460px;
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

.register-form {
  margin-top: var(--space-3);
}

.register-btn {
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
