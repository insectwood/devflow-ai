import { request } from './client'

export type RunStatus =
  | 'RUNNING'
  | 'INTERRUPTED'
  | 'SUCCEEDED'
  | 'FAILED'
  | 'REJECTED_GATE'
  | 'REJECTED_LIMIT'
  | 'DISCARDED'

export interface AgentRun {
  id: string
  agent_type: 'REQUIREMENT' | 'DESIGN'
  purpose: string
  requested_by_name: string
  model: string
  status: RunStatus
  reason_code: string | null
  attempt_count: number
  total_input_tokens: number | null
  total_output_tokens: number | null
  started_at: string
  finished_at: string | null
}

export interface AgentRunAttempt {
  attempt_no: number
  failure_class: string | null
  validation_message: string | null
  input_tokens: number | null
  output_tokens: number | null
  started_at: string
  finished_at: string
}

export interface AgentRunDetail extends AgentRun {
  input_summary: string
  attempts: AgentRunAttempt[]
  output: unknown
  output_hidden: boolean
}

export const listAgentRuns = (projectId: string) =>
  request<AgentRun[]>('GET', `/api/projects/${encodeURIComponent(projectId)}/agent-runs`)

export const getAgentRun = (id: string) => request<AgentRunDetail>('GET', `/api/agent-runs/${encodeURIComponent(id)}`)
