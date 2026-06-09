import request from './request'

function buildParams(params = {}) {
  return Object.fromEntries(
    Object.entries(params).filter(([, value]) => value !== undefined && value !== null && value !== '')
  )
}

function taskLogPath(taskId) {
  return `/tasks/${encodeURIComponent(taskId)}/logs`
}

function teamTaskLogPath(teamId, taskId) {
  return `/teams/${encodeURIComponent(teamId)}/tasks/${encodeURIComponent(taskId)}/logs`
}

/**
 * Lab4 任务操作日志 REST 接口封装。
 * 仅封装日志查询入口，权限校验以服务端返回为准。
 */
export const taskLogApi = {
  listPersonal: (taskId, params = {}) =>
    request.get(taskLogPath(taskId), { params: buildParams(params) }),
  listTeam: (teamId, taskId, params = {}) =>
    request.get(teamTaskLogPath(teamId, taskId), { params: buildParams(params) })
}
