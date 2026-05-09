<!--
  任务依赖面板（Lab3 占位组件）。
  承接分支 feature/frontend-task-dependency 负责落地：
    - 渲染前置 / 后继列表（passType 区分）
    - 添加依赖弹窗（按 scope 调 personalDependencyApi 或 teamDependencyApi）
    - 删除单条依赖按钮 + 二次确认
    - DONE 阻塞场景的提示气泡（接到 60305 错误时高亮提示）

  当前阶段仅占位，避免承接分支重新设计 props。
-->
<template>
  <div class="task-dependency-panel">
    <p class="placeholder">
      <!-- TODO: Lab3 - feature/frontend-task-dependency -->
      任务依赖面板待实现 (scope = {{ scope }}, taskId = {{ taskId }})
    </p>
  </div>
</template>

<script setup>
import { defineProps } from 'vue'

defineProps({
  /** 'personal' 或 'team'，决定调哪套 API */
  scope: {
    type: String,
    required: true,
    validator: v => ['personal', 'team'].includes(v)
  },
  /** 团队 ID，scope === 'team' 时必填 */
  teamId: {
    type: [Number, String],
    default: null
  },
  /** 当前任务 ID */
  taskId: {
    type: [Number, String],
    required: true
  },
  /** 当前用户能否编辑（个人任务为 owner，团队任务为 Admin/Owner） */
  editable: {
    type: Boolean,
    default: false
  }
})
</script>

<style scoped>
.task-dependency-panel {
  padding: 12px;
  border: 1px dashed #dcdfe6;
  border-radius: 6px;
}
.placeholder {
  color: #909399;
  font-size: 13px;
  margin: 0;
}
</style>
