export const TEAM_ROLE_OPTIONS = [
  { value: 'OWNER', label: 'Owner' },
  { value: 'ADMIN', label: 'Admin' },
  { value: 'MEMBER', label: 'Member' }
]

const TEAM_ROLE_LABEL_MAP = {
  OWNER: 'Owner',
  ADMIN: 'Admin',
  MEMBER: 'Member'
}

const TEAM_ROLE_TAG_TYPE_MAP = {
  OWNER: 'danger',
  ADMIN: 'warning',
  MEMBER: 'success'
}

export function teamRoleLabel(role) {
  return TEAM_ROLE_LABEL_MAP[role] || role || '未知角色'
}

export function teamRoleTagType(role) {
  return TEAM_ROLE_TAG_TYPE_MAP[role] || 'info'
}
