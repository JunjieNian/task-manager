<template>
  <el-dialog
    :model-value="visible"
    @update:model-value="$emit('update:visible', $event)"
    title="修改成员角色"
    width="420px"
    :close-on-click-modal="false"
  >
    <div class="role-dialog__body">
      <p>为成员 <strong>{{ member?.username }}</strong> 修改角色：</p>
      <el-select v-model="selectedRole" placeholder="请选择角色" style="width: 100%">
        <el-option label="Member" value="Member" />
        <el-option label="Admin" value="Admin" />
      </el-select>
    </div>

    <template #footer>
      <el-button @click="closeDialog">取消</el-button>
      <el-button type="primary" :loading="loading" @click="handleSubmit">确认修改</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { teamApi } from '@/api/team'
import { shouldShowNetworkError } from '@/utils/requestError'

const props = defineProps({
  visible: Boolean,
  member: Object,
  teamId: String
})
const emit = defineEmits(['update:visible', 'role-updated'])

const selectedRole = ref('Member')
const loading = ref(false)

watch(
  () => props.member,
  (member) => {
    selectedRole.value = member?.role || 'Member'
  },
  { immediate: true }
)

const handleSubmit = async () => {
  if (!selectedRole.value) {
    ElMessage.warning('请选择角色')
    return
  }
  try {
    loading.value = true
    await teamApi.updateMemberRole(props.teamId, props.member.userId, { role: selectedRole.value })
    ElMessage.success('角色修改成功')
    emit('role-updated')
    closeDialog()
  } catch (error) {
    if (shouldShowNetworkError(error)) {
      ElMessage.error('修改失败，请重试')
    }
  } finally {
    loading.value = false
  }
}

const closeDialog = () => {
  emit('update:visible', false)
}
</script>

<style scoped>
:deep(.el-dialog) {
  background-color: #0f172a !important;
}
:deep(.el-dialog__header),
:deep(.el-dialog__body),
:deep(.el-dialog__footer) {
  background-color: #0f172a !important;
  color: #e2e8f0 !important;
}
.role-dialog__body {
  margin-bottom: 16px;
}
</style>