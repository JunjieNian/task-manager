import { defineStore } from 'pinia'

// TODO: Lab2 — 实现团队状态管理
export const useTeamStore = defineStore('team', {
  state: () => ({
    teams: [],
    currentTeam: null,
    members: []
  }),
  actions: {
    // TODO: fetchTeams()
    // TODO: createTeam(data)
    // TODO: fetchTeamDetail(teamId)
    // TODO: fetchMembers(teamId)
    // TODO: addMember(teamId, data)
    // TODO: updateMemberRole(teamId, userId, data)
  }
})
