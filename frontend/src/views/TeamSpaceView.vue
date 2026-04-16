<template>
  <div class="team-space">
    <div class="page-header">
      <div>
        <h2 class="page-header__title">团队空间</h2>
        <p class="page-header__hint">{{ currentTeam?.name || '正在加载团队...' }}</p>
      </div>
    </div>

    <el-row :gutter="20">
      <el-col :span="8">
        <el-card class="panel-card">
          <div class="panel-header">
            <div>
              <h3>团队成员</h3>
              <p class="panel-subtitle">{{ members.length }} 位成员</p>
            </div>
            <el-button
              v-if="currentUserRole === 'Owner'"
              type="primary"
              size="small"
              @click="showAddMemberDialog"
            >添加成员</el-button>
          </div>

          <el-table :data="members" stripe border size="small">
            <el-table-column prop="username" label="用户名" />
            <el-table-column label="角色" width="120">
              <template #default="{ row }">
                <el-tag :type="roleTagType(row.role)">{{ row.role }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="140">
              <template #default="{ row }">
                <el-button
                  v-if="currentUserRole === 'Owner'"
                  type="primary"
                  size="mini"
                  @click="openRoleDialog(row)"
                >修改角色</el-button>
              </template>
            </el-table-column>
          </el-table>

          <div v-if="members.length === 0" class="empty-state">暂无成员</div>
        </el-card>
      </el-col>

      <el-col :span="16">
        <el-card class="panel-card">
          <div class="panel-header">
            <div>
              <h3>团队任务</h3>
              <p class="panel-subtitle">团队任务列表将在后续版本显示</p>
            </div>
          </div>
          <div class="empty-state">任务功能正在开发中</div>
        </el-card>
      </el-col>
    </el-row>

    <MemberRoleDialog
      v-model:visible="roleDialogVisible"
      :member="editingMember"
      :team-id="teamId"
      @role-updated="fetchMembers"
    />

    <el-dialog
      v-model="memberDialogVisible"
      title="添加团队成员"
      width="420px"
      :close-on-click-modal="false"
    >
      <el-form
        :model="memberForm"
        ref="memberFormRef"
        :rules="memberRules"
        label-width="80px"
      >
        <el-form-item label="用户名" prop="username">
          <el-input v-model="memberForm.username" placeholder="请输入用户名" />
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="memberDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="memberLoading" @click="submitAddMember">
          添加
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useTeamStore } from '@/stores/team'
import MemberRoleDialog from '@/components/MemberRoleDialog.vue'

const route = useRoute()
const teamStore = useTeamStore()
const teamId = String(route.params.id || '')

const currentTeam = ref(null)
const members = ref([])
const currentUserRole = ref('Member')

const roleDialogVisible = ref(false)
const editingMember = ref(null)
const memberDialogVisible = ref(false)
const memberLoading = ref(false)
const memberFormRef = ref(null)
const memberForm = reactive({ username: '' })

const memberRules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }]
}

const roleTagType = (role) => {
  if (role === 'Owner') return 'danger'
  if (role === 'Admin') return 'warning'
  return 'success'
}

const loadTeam = async () => {
  try {
    const data = await teamStore.fetchTeamDetail(teamId)
    currentTeam.value = data
    currentUserRole.value = data?.currentUserRole || 'Member'
  } catch (error) {
    ElMessage.error('加载团队信息失败')
  }
}

const fetchMembers = async () => {
  try {
    members.value = await teamStore.fetchMembers(teamId)
  } catch (error) {
    ElMessage.error('加载成员列表失败')
  }
}

const reloadAll = async () => {
  await loadTeam()
  await fetchMembers()
}

onMounted(reloadAll)

const showAddMemberDialog = () => {
  memberForm.username = ''
  memberDialogVisible.value = true
}

const submitAddMember = async () => {
  try {
    await memberFormRef.value.validate()
    memberLoading.value = true
    await teamStore.addMember(teamId, { username: memberForm.username })
    ElMessage.success('成员添加成功')
    memberDialogVisible.value = false
    await fetchMembers()
  } catch (error) {
    ElMessage.error('添加成员失败')
  } finally {
    memberLoading.value = false
  }
}

const openRoleDialog = (member) => {
  editingMember.value = member
  roleDialogVisible.value = true
}
</script>

<style scoped>
.team-space {
  min-height: 100vh;
  padding: 24px;
  background: #0f172a;
  color: #e2e8f0;
}

.page-header {
  margin-bottom: 20px;
}

.panel-card {
  background: #111827;
  border-color: #1f2937;
}

.panel-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 16px;
}

.panel-subtitle {
  color: #94a3b8;
}

.empty-state {
  padding: 24px;
  color: #94a3b8;
  text-align: center;
}
</style>