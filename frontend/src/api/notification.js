import request from './request'

/** 站内通知接口封装（Lab4-final）。 */
export const notificationApi = {
  list: (params = {}) => request.get('/notifications', { params }),
  countUnread: () => request.get('/notifications/unread-count'),
  markRead: (id) => request.post(`/notifications/${id}/read`),
  markAllRead: () => request.post('/notifications/read-all')
}
