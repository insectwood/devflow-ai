import type { ApprovalAction } from '../api/deliverables'
import type { DeliverableStatus } from '../api/projects'
import type { Requirement } from '../api/requirements'

/** DES-SCR-006: the operations that fit the status. Whether one may be used is decided by the server. */
export function operationsFor(status: DeliverableStatus): ApprovalAction[] {
  switch (status) {
    case 'DRAFT':
      return ['SUBMIT']
    case 'IN_REVIEW':
      return ['APPROVE', 'REJECT']
    case 'APPROVED':
      return []
  }
}

/**
 * What a confirmation was asked about, as a value: reading the same content again gives the same key.
 * Editing a requirement does not change the row version, so the content is part of it.
 */
export function confirmKey(rowVersion: number, designDocumentId: string | null, requirements: Requirement[]): string {
  return JSON.stringify([
    rowVersion,
    designDocumentId,
    requirements.map((r) => [r.id, r.code, r.title, r.category, r.original_text, r.acceptance_conditions]),
  ])
}
