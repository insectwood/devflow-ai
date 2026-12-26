import type { Severity } from '../api/analysis'

const SEVERITY_ORDER: Severity[] = ['ERROR', 'WARN', 'INFO']

/** DES-SCR-004: findings grouped from the most severe; only the first group starts open. */
export function groupFindings<T extends { severity: Severity }>(findings: T[]) {
  return SEVERITY_ORDER.map((severity) => ({ severity, findings: findings.filter((f) => f.severity === severity) }))
    .filter((group) => group.findings.length > 0)
    .map((group, index) => ({ ...group, open: index === 0 }))
}
