import { defineStore } from 'pinia'
import { ref } from 'vue'
import { taskApi } from '@/api/task'

/**
 * 任务状态管理
 *
 * 负责任务列表、详情的获取以及创建、更新、删除操作。
 * 所有接口调用通过 taskApi 发起，组件通过 store 消费数据。
 */
export const useTaskStore = defineStore('task', () => {
  const tasks = ref([])
  const total = ref(0)
  const currentTask = ref(null)
  const loading = ref(false)

  /**
   * 获取任务列表（分页 + 筛选）
   * @param {Object} params - 查询参数，包括 page / pageSize / status / priority / keyword
   */
  async function fetchTasks(params = {}) {
    loading.value = true
    try {
      const res = await taskApi.list(params)
      if (res.code === 0) {
        tasks.value = res.data.list
        total.value = res.data.total
      }
      return res
    } finally {
      loading.value = false
    }
  }

  /**
   * 获取单个任务详情
   * @param {number} id - 任务 ID
   */
  async function fetchTask(id) {
    loading.value = true
    currentTask.value = null
    try {
      const res = await taskApi.get(id)
      if (res.code === 0) {
        currentTask.value = res.data
      }
      return res
    } catch (err) {
      currentTask.value = null
      throw err
    } finally {
      loading.value = false
    }
  }

  /**
   * 创建任务
   * @param {Object} data - 任务数据，包括 title / description / status / priority / dueAt
   */
  async function createTask(data) {
    const res = await taskApi.create(data)
    return res
  }

  /**
   * 更新任务
   * @param {number} id - 任务 ID
   * @param {Object} data - 更新后的任务数据
   */
  async function updateTask(id, data) {
    const res = await taskApi.update(id, data)
    return res
  }

  /**
   * 删除任务
   * @param {number} id - 任务 ID
   */
  async function deleteTask(id) {
    const res = await taskApi.remove(id)
    return res
  }

  return {
    tasks,
    total,
    currentTask,
    loading,
    fetchTasks,
    fetchTask,
    createTask,
    updateTask,
    deleteTask
  }
})
