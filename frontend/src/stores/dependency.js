import { defineStore } from 'pinia'
import { personalDependencyApi, teamDependencyApi } from '@/api/dependency'

/**
 * 任务依赖 store（Lab3 新增）。
 * 个人任务 / 团队任务两套依赖共享 store 以减少重复代码，
 * 但 state 用 key (taskId 或 `${teamId}:${taskId}`) 隔离避免相互覆盖。
 *
 * 当前阶段所有 action 仅做最薄封装，承接分支 feature/frontend-task-dependency
 * 负责补 normalize、loading、错误处理细节。
 */
export const useDependencyStore = defineStore('dependency', {
  state: () => ({
    // 个人任务依赖：{ [taskId]: PersonalDependencyVO[] }
    personal: {},
    // 团队任务依赖：{ [`${teamId}:${taskId}`]: TeamDependencyVO[] }
    team: {},
    loading: false
  }),
  actions: {
    async fetchPersonal(taskId) {
      this.loading = true
      try {
        const res = await personalDependencyApi.list(taskId)
        this.personal[taskId] = Array.isArray(res.data) ? res.data : []
        return this.personal[taskId]
      } finally {
        this.loading = false
      }
    },

    async addPersonal(taskId, dependsOnTaskId) {
      const res = await personalDependencyApi.add(taskId, { dependsOnTaskId })
      await this.fetchPersonal(taskId)
      return res.data
    },

    async removePersonal(taskId, dependsOnTaskId) {
      await personalDependencyApi.remove(taskId, dependsOnTaskId)
      await this.fetchPersonal(taskId)
    },

    async fetchTeam(teamId, taskId) {
      this.loading = true
      try {
        const res = await teamDependencyApi.list(teamId, taskId)
        const key = `${teamId}:${taskId}`
        this.team[key] = Array.isArray(res.data) ? res.data : []
        return this.team[key]
      } finally {
        this.loading = false
      }
    },

    async addTeam(teamId, taskId, dependsOnTaskId) {
      const res = await teamDependencyApi.add(teamId, taskId, { dependsOnTaskId })
      await this.fetchTeam(teamId, taskId)
      return res.data
    },

    async removeTeam(teamId, taskId, dependsOnTaskId) {
      await teamDependencyApi.remove(teamId, taskId, dependsOnTaskId)
      await this.fetchTeam(teamId, taskId)
    }
  }
})
