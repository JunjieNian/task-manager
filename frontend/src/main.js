import { createApp } from 'vue'
import { createPinia } from 'pinia'
// Element Plus 全量引入：实现简单，打包体积偏大；本课程项目可接受。
// 若需缩小体积，可改为按需引入：在 Vite 中配置 unplugin-vue-components + unplugin-auto-import。
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import './styles/theme.css'
import App from './App.vue'
import router from './router'
import { useAuthStore } from '@/stores/auth'

async function bootstrap() {
  const app = createApp(App)
  const pinia = createPinia()
  app.use(pinia)

  const authStore = useAuthStore()
  if (authStore.token) {
    try {
      await authStore.fetchMe()
    } catch {
      authStore.logout()
    }
  }

  app.use(router)
  app.use(ElementPlus)
  app.mount('#app')
}

bootstrap()
