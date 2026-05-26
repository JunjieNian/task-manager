import { defineStore } from 'pinia'
import { teamApi } from '@/api/team'
import { activityApi } from '@/api/activity'

function normalizeTeam(team = {}) {
  return {
    ...team,
    id: team.id,
    name: team.name || '',
    createdAt: team.createdAt || '',
    role: team.currentUserRole || team.role || team.teamRole || '',
    memberCount: team.memberCount ?? team.members?.length ?? null,
    taskCount: team.taskCount ?? null
  }
}

function sameTeamId(left, right) {
  return String(left) === String(right)
}

export const useTeamStore = defineStore('team', {
  state: () => ({
    teams: [],
    currentTeam: null,
    members: [],
    // Lab3 新增：当前团队活动日志
    activities: [],
    loading: false,
    creating: false
  }),
  actions: {
    async fetchTeams() {
      this.loading = true
      try {
        const res = await teamApi.list()
        const list = Array.isArray(res.data) ? res.data : []
        this.teams = list.map(normalizeTeam)
        return res
      } finally {
        this.loading = false
      }
    },

    async createTeam(data) {
      this.creating = true
      try {
        return await teamApi.create(data)
      } finally {
        this.creating = false
      }
    },

    // 实现团队详情获取
    async fetchTeamDetail(teamId) {
      try {
        const res = await teamApi.get(teamId)
        this.currentTeam = res.data
        return res.data
      } catch (error) {
        console.error('Failed to fetch team detail:', error)
        throw error
      }
    },

    // 实现成员列表获取
    async fetchMembers(teamId) {
      try {
        const res = await teamApi.listMembers(teamId)
        this.members = res.data
        return res.data
      } catch (error) {
        console.error('Failed to fetch members:', error)
        throw error
      }
    },

    // 实现添加成员
    async addMember(teamId, data) {
      try {
        const res = await teamApi.addMember(teamId, data)
        // 重新获取成员列表以更新状态
        await this.fetchMembers(teamId)
        return res.data
      } catch (error) {
        console.error('Failed to add member:', error)
        throw error
      }
    },

    // 实现更新成员角色
    async updateMemberRole(teamId, userId, data) {
      try {
        const res = await teamApi.updateMemberRole(teamId, userId, data)
        // 重新获取成员列表以更新状态
        await this.fetchMembers(teamId)
        return res.data
      } catch (error) {
        console.error('Failed to update member role:', error)
        throw error
      }
    },

    // ---- Lab3 新增 actions（占位，承接分支 feature/frontend-team-lifecycle 实现） ----

    /** 成员主动离开团队 */
    async leaveTeam(teamId) {
      await teamApi.leave(teamId)
      this.teams = this.teams.filter(t => !sameTeamId(t.id, teamId))
      if (this.currentTeam && sameTeamId(this.currentTeam.id, teamId)) {
        this.currentTeam = null
        this.members = []
        this.activities = []
      }
    },

    /** Owner 转让所有权 */
    async transferOwner(teamId, newOwnerUserId) {
      await teamApi.transferOwner(teamId, { newOwnerUserId })
      // 转让后角色变了，刷新当前团队详情
      await this.fetchTeamDetail(teamId)
      await this.fetchMembers(teamId)
    },

    /** Owner 解散团队 */
    async dissolveTeam(teamId) {
      await teamApi.dissolve(teamId)
      this.teams = this.teams.filter(t => !sameTeamId(t.id, teamId))
      if (this.currentTeam && sameTeamId(this.currentTeam.id, teamId)) {
        this.currentTeam = null
        this.members = []
        this.activities = []
      }
    },

    /** 拉取团队活动日志（成员可读） */
    async fetchActivities(teamId, params = {}) {
      const res = await activityApi.list(teamId, params)
      this.activities = Array.isArray(res.data) ? res.data : []
      return this.activities
    }
  }
})
