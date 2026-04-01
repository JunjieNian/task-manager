<template>
  <div class="top-bar">协作式任务管理系统</div>
  <div class="register-container">
    <div class="register-card">
      <h2>用户注册</h2>

      <el-form v-model="form" class="register-form">
        <el-form-item label="用户名">
          <el-input v-model="form.username" placeholder="至少6位" />
        </el-form-item>
        <el-form-item label="密码">
          <el-input v-model="form.password" type="password" placeholder="至少6位" />
        </el-form-item>
        <el-form-item label="确认密码">
          <el-input v-model="form.confirmPwd" type="password" placeholder="再次输入密码" />
        </el-form-item>
        <el-form-item label="邮箱（可选）">
          <el-input v-model="form.email" placeholder="请输入邮箱" />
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
  confirmPwd: '',
  email: ''
})

const handleRegister = async () => {
  if (!form.value.username || form.value.username.length < 6) {
    ElMessage.warning('用户名长度不能小于 6 位')
    return
  }

  if (!form.value.password || form.value.password.length < 6) {
    ElMessage.warning('密码长度不能小于 6 位')
    return
  }

  if (form.value.password !== form.value.confirmPwd) {
    ElMessage.error('两次密码不一致')
    return
  }

  try {
    await authStore.register(form.value)
    ElMessage.success('注册成功')
    router.push('/login')
  } catch (err) {
    ElMessage.error(err.message || '注册失败')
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

.register-container {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #f5f7fa;
}
.register-card {
  width: 460px;
  padding: 40px;
  background: white;
  border-radius: 12px;
  box-shadow: 0 0 20px rgba(0, 0, 0, 0.08);
  animation: scale-in 0.5s ease-out;
}
.register-form {
  margin-top: 20px;
}
.register-btn {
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