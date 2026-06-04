import { defineStore } from 'pinia'
import { taskLogApi } from '@/api/taskLog'

function teamKey(teamId, taskId) {
  return `${String(teamId)}:${String(taskId)}`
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

function normalizeTaskLogs(logs) {
  if (!Array.isArray(logs)) {
    return []
  }

  return logs
    .map(normalizeTaskLog)
    .sort((left, right) => Date.parse(right.createdAt) - Date.parse(left.createdAt))
}

export const useTaskLogStore = defineStore('taskLog', {
  state: () => ({
    personal: {},
    team: {}
  }),
  getters: {
    personalLogs: state => taskId => state.personal[String(taskId)] || [],
    teamLogs: state => (teamId, taskId) => state.team[teamKey(teamId, taskId)] || []
  },
  actions: {
    async fetchPersonal(taskId, params = {}) {
      const res = await taskLogApi.listPersonal(taskId, params)
      const key = String(taskId)
      const logs = normalizeTaskLogs(res.data)

      this.personal[key] = logs
      return logs
    },

    async fetchTeam(teamId, taskId, params = {}) {
      const key = teamKey(teamId, taskId)
      const res = await taskLogApi.listTeam(teamId, taskId, params)
      const logs = normalizeTaskLogs(res.data)

      this.team[key] = logs
      return logs
    }
  }
})
