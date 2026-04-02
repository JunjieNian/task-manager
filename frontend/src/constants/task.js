/**
 * 任务模块公共常量与辅助函数
 *
 * 统一定义状态、优先级的枚举选项与标签映射，
 * 供 TaskListView / TaskDetailView / TaskEditView 共同引用，避免重复代码。
 */

/* ========== 表单字段约束 ========== */

export const TITLE_MAX_LENGTH = 100
export const DESCRIPTION_MAX_LENGTH = 2000

/* ========== 分页默认值 ========== */

export const DEFAULT_PAGE_SIZE = 10
export const PAGE_SIZE_OPTIONS = [10, 20, 50]

/* ========== 任务状态 ========== */

/** 任务状态下拉选项 */
export const STATUS_OPTIONS = [
  { value: 'TODO', label: '待处理' },
  { value: 'IN_PROGRESS', label: '进行中' },
  { value: 'DONE', label: '已完成' }
]

const STATUS_LABEL_MAP = { TODO: '待处理', IN_PROGRESS: '进行中', DONE: '已完成' }
const STATUS_TAG_TYPE_MAP = { TODO: 'info', IN_PROGRESS: 'primary', DONE: 'success' }

/** 将状态枚举值转为中文标签 */
export function statusLabel(val) { return STATUS_LABEL_MAP[val] || val }

/** 将状态枚举值映射为 Element Plus Tag 的 type */
export function statusTagType(val) { return STATUS_TAG_TYPE_MAP[val] || 'info' }

/* ========== 任务优先级 ========== */

/** 任务优先级下拉选项 */
export const PRIORITY_OPTIONS = [
  { value: 'LOW', label: '低' },
  { value: 'MEDIUM', label: '中' },
  { value: 'HIGH', label: '高' }
]

const PRIORITY_LABEL_MAP = { LOW: '低', MEDIUM: '中', HIGH: '高' }
const PRIORITY_TAG_TYPE_MAP = { LOW: 'info', MEDIUM: 'warning', HIGH: 'danger' }

/** 将优先级枚举值转为中文标签 */
export function priorityLabel(val) { return PRIORITY_LABEL_MAP[val] || val }

/** 将优先级枚举值映射为 Element Plus Tag 的 type */
export function priorityTagType(val) { return PRIORITY_TAG_TYPE_MAP[val] || 'info' }
