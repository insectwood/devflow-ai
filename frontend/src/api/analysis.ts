import { request } from './client'

export type Severity = 'ERROR' | 'WARN' | 'INFO'

export interface AnalysisSummary {
  run_id: string
  requested_by_name: string
  model: string
  finding_count: number
  candidate_count: number
  finished_at: string
}

export interface Finding {
  kind: 'MISSING' | 'AMBIGUOUS' | 'CONTRADICTION'
  severity: Severity
  description: string
  requirement_codes: string[]
}

export interface Candidate {
  id: string
  requirement_id: string
  requirement_code: string
  text: string
  adopted: boolean
}

export interface Analysis {
  run_id: string
  model: string
  finished_at: string
  latest: boolean
  findings: Finding[]
  candidates: Candidate[]
  checked_perspectives: string[]
}

const project = (projectId: string) => `/api/projects/${encodeURIComponent(projectId)}/analysis-runs`
const run = (runId: string) => `/api/analysis-runs/${encodeURIComponent(runId)}`

export const runAnalysis = (projectId: string) => request<Analysis>('POST', project(projectId))

export const listAnalyses = (projectId: string) => request<AnalysisSummary[]>('GET', project(projectId))

export const getAnalysis = (runId: string) => request<Analysis>('GET', run(runId))

export const adoptCandidates = (runId: string, requirementId: string, candidateIds: string[]) =>
  request<Analysis>('POST', `${run(runId)}/adoptions`, {
    selections: [{ requirement_id: requirementId, candidate_ids: candidateIds }],
  })
