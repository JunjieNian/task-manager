<!--
  转让所有权对话框（Lab3 占位组件）。
  承接分支 feature/frontend-team-lifecycle 负责落地：
    - 候选人下拉只能选当前团队 Admin
    - 二次确认（再次输入团队名匹配后才允许提交）
    - 调 useTeamStore().transferOwner(teamId, newOwnerUserId)
    - 错误码 60309 提示「目标必须是 Admin」

  当前阶段仅占位，确保 v-model:visible / @done 事件契约预留好。
-->
<template>
  <el-dialog
    :model-value="visible"
    title="转让所有权"
    width="420px"
    @update:model-value="$emit('update:visible', $event)"
  >
    <p class="placeholder">
      <!-- TODO: Lab3 - feature/frontend-team-lifecycle -->
      转让所有权对话框待实现 (teamId = {{ teamId }})
    </p>
    <template #footer>
      <el-button @click="$emit('update:visible', false)">取消</el-button>
      <el-button type="primary" disabled>确认转让</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { defineProps, defineEmits } from 'vue'

defineProps({
  visible: { type: Boolean, default: false },
  teamId: { type: [Number, String], required: true },
  /** 当前团队成员列表，外部传入；组件内只过滤出 Admin 作候选 */
  members: { type: Array, default: () => [] }
})

defineEmits(['update:visible', 'done'])
</script>

<style scoped>
.placeholder {
  color: #909399;
  font-size: 13px;
}
</style>
