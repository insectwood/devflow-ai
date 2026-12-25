import { request } from './client'
import type { DeliverableStatus, DeliverableType, Role } from './projects'

export const ACTIONS = ['SUBMIT', 'APPROVE', 'REJECT'] as const

export type ApprovalAction = (typeof ACTIONS)[number]

export interface DeliverableSummary {
  id: string
  type: DeliverableType
  status: DeliverableStatus
  round_no: number
  current_step: number | null
}

export interface ApprovalStep {
  step_no: number
  required_role: Role
  approved_by: string | null
  approved_at: string | null
}

export interface Deliverable extends DeliverableSummary {
  project_id: string
  row_version: number
  current_design_document_id: string | null
  steps: ApprovalStep[]
  remaining_steps: Role[]
  available_actions: ApprovalAction[]
  approve_blocked_by: string | null
}

export interface ApprovalRecord {
  round_no: number
  action: ApprovalAction
  step_no: number | null
  role: Role | null
  actor_name: string
  comment: string | null
  design_document_id: string | null
  created_at: string
}

/** An unmet submission condition, as in the details of SUBMIT_PRECONDITION_FAILED. */
export interface MissingCondition {
  condition: string
  targets: string[]
}

const path = (id: string) => `/api/deliverables/${encodeURIComponent(id)}`

export const listDeliverables = (projectId: string) =>
  request<DeliverableSummary[]>('GET', `/api/projects/${encodeURIComponent(projectId)}/deliverables`)

export const getDeliverable = (id: string) => request<Deliverable>('GET', path(id))

export const listApprovalRecords = (id: string) => request<ApprovalRecord[]>('GET', `${path(id)}/approval-records`)

export const submitDeliverable = (id: string, row_version: number) =>
  request<Deliverable>('POST', `${path(id)}/submit`, { row_version })

export const approveDeliverable = (id: string, row_version: number, comment: string) =>
  request<Deliverable>('POST', `${path(id)}/approve`, { row_version, comment })

export const rejectDeliverable = (id: string, row_version: number, comment: string) =>
  request<Deliverable>('POST', `${path(id)}/reject`, { row_version, comment })
