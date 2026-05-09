import request from './request'

/**
 * 团队活动日志 REST 接口封装（Lab3 新增）。
 * 与 docs/api.md §Lab3 团队活动日志 一致。
 */
export const activityApi = {
  list: (teamId, params = {}) =>
    request.get(`/teams/${teamId}/activities`, { params })
}
