import request from './request'

/**
 * 任务依赖 REST 接口封装（Lab3 新增）。
 * 个人任务 + 团队任务两套路径分开封装，避免前端混淆作用域。
 * 与 docs/api.md §Lab3 一致。
 */
export const personalDependencyApi = {
  list: (taskId) =>
    request.get(`/tasks/${taskId}/dependencies`),
  add: (taskId, data) =>
    request.post(`/tasks/${taskId}/dependencies`, data),
  remove: (taskId, dependsOnTaskId) =>
    request.delete(`/tasks/${taskId}/dependencies/${dependsOnTaskId}`)
}

export const teamDependencyApi = {
  list: (teamId, taskId) =>
    request.get(`/teams/${teamId}/tasks/${taskId}/dependencies`),
  add: (teamId, taskId, data) =>
    request.post(`/teams/${teamId}/tasks/${taskId}/dependencies`, data),
  remove: (teamId, taskId, dependsOnTaskId) =>
    request.delete(`/teams/${teamId}/tasks/${taskId}/dependencies/${dependsOnTaskId}`)
}
