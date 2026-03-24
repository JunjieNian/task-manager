/**
 * 将后端返回的 "yyyy-MM-dd HH:mm:ss" 格式化展示
 */
export function formatDate(dateStr) {
  if (!dateStr) return '-'
  return dateStr.slice(0, 10)
}

export function formatDateTime(dateStr) {
  if (!dateStr) return '-'
  return dateStr
}
