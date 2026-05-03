import { defineStore } from 'pinia'
import { myTaskApi } from '@/api/myTask'

function normalizeMyTask(task = {}) {
  return {
    ...task,
    id: task.taskId ?? task.id,
    taskId: task.taskId ?? task.id,
    teamId: task.teamId,
    teamName: task.teamName || '',
    title: task.title || '',
    status: task.status || '',
    priority: task.priority || '',
    dueAt: task.dueAt || ''
  }
}

export const useMyTaskStore = defineStore('myTask', {
  state: () => ({
    tasks: [],
    loading: false
  }),
  actions: {
    async fetchMyTasks() {
      this.loading = true
      try {
        const res = await myTaskApi.list()
        const list = Array.isArray(res.data) ? res.data : []
        this.tasks = list.map(normalizeMyTask)
        return res
      } finally {
        this.loading = false
      }
    }
  }
})
