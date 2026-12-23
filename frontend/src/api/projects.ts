import { request } from './client'

export const ROLES = ['PM', 'PMO', 'CUSTOMER', 'VIEWER'] as const
export const APPROVER_ROLES = ['PM', 'PMO', 'CUSTOMER'] as const
export const MAX_STEPS = 3

export type Role = (typeof ROLES)[number]
export type DeliverableType = 'REQUIREMENTS' | 'BASIC_DESIGN'
export type DeliverableStatus = 'DRAFT' | 'IN_REVIEW' | 'APPROVED'

export interface Project {
  id: string
  name: string
  description: string
  my_roles: Role[]
  created_at: string
}

export interface Step {
  step_no: number
  required_role: Role
}

export interface Phase {
  type: DeliverableType
  status: DeliverableStatus
  current_step: number | null
  steps: Step[]
}

export interface ProjectDetail extends Omit<Project, 'created_at'> {
  phases: Phase[]
}

export interface Member {
  user_id: string
  login_id: string
  display_name: string
  roles: Role[]
}

const path = (id: string) => `/api/projects/${encodeURIComponent(id)}`

export const listProjects = () => request<Project[]>('GET', '/api/projects')

export const createProject = (name: string, description: string) =>
  request<Project>('POST', '/api/projects', { name, description })

export const getProject = (id: string) => request<ProjectDetail>('GET', path(id))

export const updateProject = (id: string, name: string, description: string) =>
  request<Project>('PUT', path(id), { name, description })

export const listMembers = (id: string) => request<Member[]>('GET', `${path(id)}/members`)

export const addRole = (id: string, login_id: string, role: Role) =>
  request<Member>('POST', `${path(id)}/members`, { login_id, role })

export const removeRole = (id: string, userId: string, role: Role) =>
  request<void>('DELETE', `${path(id)}/members/${userId}/${role}`)

export const replaceRoute = (id: string, type: DeliverableType, steps: Role[]) =>
  request<unknown>('PUT', `${path(id)}/approval-routes/${type}`, { steps })
