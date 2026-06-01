import request from './request'

/** Lab4 任务操作日志 REST 接口封装。 */
export const taskLogApi = {
  listPersonal: (taskId, params = {}) => request.get(`/tasks/${taskId}/logs`, { params }),
  listTeam: (teamId, taskId, params = {}) =>
    request.get(`/teams/${teamId}/tasks/${taskId}/logs`, { params })
}
