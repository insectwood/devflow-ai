import type { AgentRun } from '../api/agentRuns'
import type { DeliverableStatus } from '../api/projects'
import type { Severity } from '../api/analysis'
import type { RequirementStatus } from '../api/requirements'

export type Tone = 'info' | 'progress' | 'done' | 'error'

export const DELIVERABLE_TONE: Record<DeliverableStatus, Tone> = { DRAFT: 'info', IN_REVIEW: 'progress', APPROVED: 'done' }
export const REQUIREMENT_TONE: Record<RequirementStatus, Tone> = { DRAFT: 'info', ANALYZED: 'progress', APPROVED: 'done' }
export const SEVERITY_TONE: Record<Severity, Tone> = { ERROR: 'error', WARN: 'progress', INFO: 'info' }

export function runTone(status: AgentRun['status']): Tone {
  switch (status) {
    case 'SUCCEEDED':
      return 'done'
    case 'RUNNING':
      return 'progress'
    case 'FAILED':
    case 'REJECTED_GATE':
    case 'REJECTED_LIMIT':
      return 'error'
    default:
      return 'info'
  }
}

/** A state is never told by colour alone: the badge always carries its word. */
export default function StatusBadge({ tone, children }: { tone: Tone; children: string }) {
  return <span className={`badge badge-${tone}`}>{children}</span>
}
