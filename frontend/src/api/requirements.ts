import { request } from './client'

export const CATEGORIES = ['FUNCTIONAL', 'NON_FUNCTIONAL'] as const

export type Category = (typeof CATEGORIES)[number]
export type RequirementStatus = 'DRAFT' | 'ANALYZED' | 'APPROVED'

export interface RequirementInput {
  title: string
  category: Category
  original_text: string
}

export interface Requirement extends RequirementInput {
  id: string
  code: string
  acceptance_conditions: string[]
  status: RequirementStatus
  created_at: string
}

const list = (projectId: string) => `/api/projects/${encodeURIComponent(projectId)}/requirements`
const item = (id: string) => `/api/requirements/${encodeURIComponent(id)}`

export const listRequirements = (projectId: string) => request<Requirement[]>('GET', list(projectId))

export const createRequirement = (projectId: string, input: RequirementInput) =>
  request<Requirement>('POST', list(projectId), input)

export const updateRequirement = (id: string, input: RequirementInput) => request<Requirement>('PUT', item(id), input)

export const deleteRequirement = (id: string) => request<void>('DELETE', item(id))
