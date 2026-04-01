<template>
  <div class="top-bar">协作式任务管理系统</div>
  <div class="login-container">
    <div class="login-card">
      <h2>用户登录</h2>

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
    router.push('/tasks')
  } catch (err) {
    ElMessage.error(err.message || '登录失败')
  }
}
</script>

<style scoped>
.top-bar {
  width: 100%;
  height: 50px;
  background-color: #3283f5;
  color: white;
  text-align: center;
  line-height: 50px;
  font-size: 22px;
  font-weight: 500;
  position: fixed;
  top: 0;
  left: 0;
  z-index: 999;
}

.login-container {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #f5f7fa;
}
.login-card {
  width: 420px;
  padding: 40px;
  background: white;
  border-radius: 12px;
  box-shadow: 0 0 20px rgba(0, 0, 0, 0.08);
  animation: scale-in 0.5s ease-out;
}
.login-form {
  margin-top: 20px;
}
.login-btn {
  width: 100%;
  height: 44px;
}
.link {
  text-align: center;
  margin-top: 10px;
  color: #666;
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