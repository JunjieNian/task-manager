<!--
  团队活动日志列表（Lab3 占位组件）。
  承接分支 feature/frontend-team-lifecycle 负责落地：
    - 拉 useTeamStore().fetchActivities(teamId)
    - action 字段做语义映射（如 TASK_CREATED → 「创建了任务 …」）
    - 时间相对化展示（"2 小时前"），点击展开 payload_json 详情
    - 分页 / 下拉加载更多

  当前阶段仅占位，确保团队空间页面 Tab 嵌入时不会报错。
-->
<template>
  <div class="team-activity-list">
    <p class="placeholder">
      <!-- TODO: Lab3 - feature/frontend-team-lifecycle -->
      团队活动日志待实现 (teamId = {{ teamId }})
    </p>
  </div>
</template>

<script setup>
import { defineProps } from 'vue'

defineProps({
  teamId: { type: [Number, String], required: true }
})
</script>

<style scoped>
.team-activity-list {
  padding: 12px;
}
.placeholder {
  color: #909399;
  font-size: 13px;
  margin: 0;
}
</style>
