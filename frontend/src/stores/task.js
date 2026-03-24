import { defineStore } from 'pinia'
import { ref } from 'vue'

// TODO: 由 Member D (feature/frontend-task) 实现完整逻辑
export const useTaskStore = defineStore('task', () => {
  const tasks = ref([])
  const total = ref(0)

  return { tasks, total }
})
