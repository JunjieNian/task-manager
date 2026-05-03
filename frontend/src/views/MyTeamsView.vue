<template>
  <div class="my-teams-container">
    <div class="page-header">
      <div class="page-header__text">
        <h2 class="page-header__title">我的团队</h2>
        <p class="page-header__hint">查看所在团队、当前角色，并快速进入团队空间</p>
      </div>
      <el-button type="primary" @click="createDialogVisible = true">创建团队</el-button>
    </div>

    <div class="summary-grid">
      <el-card v-for="card in summaryCards" :key="card.label" class="summary-card">
        <div class="summary-card__label">{{ card.label }}</div>
        <div class="summary-card__value">{{ card.value }}</div>
        <div class="summary-card__hint">{{ card.hint }}</div>
      </el-card>
    </div>

    <div v-loading="teamStore.loading" class="team-grid">
      <template v-if="teamStore.teams.length">
        <el-card v-for="team in teamStore.teams" :key="team.id" class="team-card">
          <div class="team-card__head">
            <div class="team-card__title-wrap">
              <div class="team-card__title">{{ team.name || `团队 #${team.id}` }}</div>
              <div class="team-card__meta">创建时间：{{ formatDateTime(team.createdAt) }}</div>
            </div>
            <el-tag :type="teamRoleTagType(team.role)" effect="dark">
              {{ teamRoleLabel(team.role) }}
            </el-tag>
          </div>

          <div class="team-card__stats">
            <div class="team-card__stat">
              <span class="team-card__stat-label">团队 ID</span>
              <span class="team-card__stat-value">#{{ team.id }}</span>
            </div>
            <div class="team-card__stat">
              <span class="team-card__stat-label">成员数</span>
              <span class="team-card__stat-value">{{ team.memberCount ?? '-' }}</span>
            </div>
            <div class="team-card__stat">
              <span class="team-card__stat-label">任务数</span>
              <span class="team-card__stat-value">{{ team.taskCount ?? '-' }}</span>
            </div>
          </div>

          <div class="team-card__footer">
            <span class="team-card__hint">
              点击进入后可查看成员和团队任务
            </span>
            <el-button type="primary" @click="goToTeam(team.id)">进入团队空间</el-button>
          </div>
        </el-card>
      </template>

      <el-empty
        v-else
        description="你暂时还没有加入任何团队，可以先创建一个。"
      >
        <el-button type="primary" @click="createDialogVisible = true">立即创建团队</el-button>
      </el-empty>
    </div>

    <el-dialog v-model="createDialogVisible" title="创建团队" width="420px">
      <el-form
        ref="formRef"
        :model="form"
        :rules="formRules"
        label-width="80px"
        @submit.prevent="handleCreate"
      >
        <el-form-item label="团队名称" prop="name">
          <el-input
            v-model="form.name"
            maxlength="100"
            show-word-limit
            placeholder="请输入团队名称"
          />
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="createDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="teamStore.creating" @click="handleCreate">
          创建
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useTeamStore } from '@/stores/team'
import { teamRoleLabel, teamRoleTagType } from '@/constants/team'
import { formatDateTime } from '@/utils/date'
import { shouldShowNetworkError } from '@/utils/requestError'

const router = useRouter()
const teamStore = useTeamStore()

const createDialogVisible = ref(false)
const formRef = ref(null)
const form = reactive({
  name: ''
})

const formRules = {
  name: [
    { required: true, message: '团队名称不能为空', trigger: 'blur' },
    { max: 100, message: '团队名称不能超过 100 个字符', trigger: 'blur' }
  ]
}

const summaryCards = computed(() => {
  const teams = teamStore.teams

  return [
    {
      label: '加入团队',
      value: teams.length,
      hint: '当前登录用户所在的团队总数'
    },
    {
      label: 'Owner / Admin',
      value: teams.filter(team => ['OWNER', 'ADMIN'].includes(team.role)).length,
      hint: '可参与团队管理的团队数量'
    },
    {
      label: '普通成员',
      value: teams.filter(team => team.role === 'MEMBER').length,
      hint: '作为 Member 参与的团队数量'
    }
  ]
})

async function loadTeams() {
  try {
    await teamStore.fetchTeams()
  } catch (error) {
    if (shouldShowNetworkError(error)) {
      ElMessage.error('网络异常，请稍后重试')
    }
  }
}

async function handleCreate() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  try {
    const res = await teamStore.createTeam({ name: form.name.trim() })
    if (res.code === 0) {
      ElMessage.success('团队创建成功')
      createDialogVisible.value = false
      form.name = ''
      await loadTeams()
    }
  } catch (error) {
    if (shouldShowNetworkError(error)) {
      ElMessage.error('网络异常，请稍后重试')
    }
  }
}

function goToTeam(teamId) {
  router.push({ name: 'TeamSpace', params: { id: teamId } })
}

onMounted(() => {
  loadTeams()
})
</script>

<style scoped>
.my-teams-container {
  max-width: 1200px;
  margin: 0 auto;
}

.page-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: var(--space-3);
  margin-bottom: var(--space-4);
}

.page-header__title {
  margin: 0;
  font-size: 24px;
  font-weight: 700;
  letter-spacing: 0.02em;
  background: linear-gradient(135deg, #eaf2ff 0%, var(--brand) 55%, var(--brand-2) 100%);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}

.page-header__hint {
  margin: 6px 0 0;
  font-size: 13px;
  color: var(--text-muted);
}

.summary-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
  gap: var(--space-3);
  margin-bottom: var(--space-4);
}

.summary-card__label {
  font-size: 13px;
  color: var(--text-muted);
}

.summary-card__value {
  margin-top: var(--space-2);
  font-size: 30px;
  font-weight: 700;
  color: var(--text);
}

.summary-card__hint {
  margin-top: 6px;
  font-size: 12px;
  line-height: 1.6;
  color: var(--text-faint);
}

.team-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(320px, 1fr));
  gap: var(--space-3);
}

.team-card {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
}

.team-card__head,
.team-card__footer {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: var(--space-2);
}

.team-card__title {
  font-size: 20px;
  font-weight: 700;
  color: var(--text);
}

.team-card__meta {
  margin-top: 6px;
  font-size: 12px;
  color: var(--text-faint);
}

.team-card__stats {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: var(--space-2);
}

.team-card__stat {
  padding: var(--space-2);
  border-radius: 12px;
  border: 1px solid var(--border);
  background: rgba(255, 255, 255, 0.04);
}

.team-card__stat-label {
  display: block;
  font-size: 12px;
  color: var(--text-faint);
}

.team-card__stat-value {
  display: block;
  margin-top: 6px;
  font-size: 18px;
  font-weight: 600;
  color: var(--text);
}

.team-card__hint {
  font-size: 12px;
  line-height: 1.6;
  color: var(--text-muted);
}

@media (max-width: 720px) {
  .page-header,
  .team-card__head,
  .team-card__footer {
    flex-direction: column;
    align-items: stretch;
  }
}
</style>
