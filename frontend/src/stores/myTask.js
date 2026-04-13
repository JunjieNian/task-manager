import { defineStore } from 'pinia'

// TODO: Lab2 — 实现「我的任务」状态管理
export const useMyTaskStore = defineStore('myTask', {
  state: () => ({
    tasks: []
  }),
  actions: {
    // TODO: fetchMyTasks()
  }
})
