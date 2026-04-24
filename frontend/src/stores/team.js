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
  }
})
