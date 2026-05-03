import { defineStore } from 'pinia'
import { teamApi } from '@/api/team'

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

export const useTeamStore = defineStore('team', {
  state: () => ({
    teams: [],
    currentTeam: null,
    members: [],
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

    // TODO: fetchTeamDetail(teamId)
    // TODO: fetchMembers(teamId)
    // TODO: addMember(teamId, data)
    // TODO: updateMemberRole(teamId, userId, data)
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
    }
  }
})
