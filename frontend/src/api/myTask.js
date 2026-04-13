import request from './request'

/** 「我的任务」聚合接口封装，对应 GET /api/my-tasks。 */
export const myTaskApi = {
  list: () => request.get('/my-tasks')
}
