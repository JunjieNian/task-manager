import { defineStore } from 'pinia'
import { taskLogApi } from '@/api/taskLog'

function teamKey(teamId, taskId) {
  return `${teamId}:${taskId}`
}

function normalizeTaskLog(log = {}) {
  return {
    id: log.id,
    taskId: log.taskId,
    teamId: log.teamId ?? null,
    actorId: log.actorId,
    actorName: log.actorName || '',
    action: log.action || '',
    targetType: log.targetType || '',
    summary: log.summary || '',
    detailJson: log.detailJson || '',
    taskTitleSnapshot: log.taskTitleSnapshot || '',
    createdAt: log.createdAt || ''
  }
}

export const useTaskLogStore = defineStore('taskLog', {
  state: () => ({
    personal: {},
    team: {}
  }),
  actions: {
    async fetchPersonal(taskId, params = {}) {
      const res = await taskLogApi.listPersonal(taskId, params)
      this.personal[String(taskId)] = Array.isArray(res.data)
        ? res.data.map(normalizeTaskLog)
        : []
      return this.personal[String(taskId)]
    },

    async fetchTeam(teamId, taskId, params = {}) {
      const key = teamKey(teamId, taskId)
      const res = await taskLogApi.listTeam(teamId, taskId, params)
      this.team[key] = Array.isArray(res.data)
        ? res.data.map(normalizeTaskLog)
        : []
      return this.team[key]
    }
  }
})
