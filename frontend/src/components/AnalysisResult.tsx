import { Fragment } from 'react'
import type { Analysis } from '../api/analysis'
import type { Requirement } from '../api/requirements'
import { groupFindings } from '../logic/findings'
import { t, tCode } from '../messages'
import { formatDateTime, formatNumber } from '../messages/format'
import CandidateGroup from './CandidateGroup'
import StatusBadge, { SEVERITY_TONE } from './StatusBadge'

interface Props {
  analysis: Analysis
  requirements: Requirement[]
  canChange: boolean
  onSave: (requirementId: string, candidateIds: string[]) => Promise<boolean>
}

/** DES-SCR-004: the result of one analysis (REQ-005). */
export default function AnalysisResult({ analysis, requirements, canChange, onSave }: Props) {
  const groups = groupFindings(analysis.findings)
  const withCriteria = requirements.filter((r) => r.acceptance_conditions.length > 0).length

  return (
    <section>
      <p>
        {t('analysis.finished_at')}: {formatDateTime(analysis.finished_at)}
      </p>
      {analysis.model === 'fake' && (
        <p role="note" className="notice">
          {t('analysis.fake')}
        </p>
      )}
      {!analysis.latest && (
        <p role="note" className="notice">
          {t('analysis.not_latest')}
        </p>
      )}

      <h3>{t('analysis.findings')}</h3>
      {groups.length === 0 ? (
        <p>{t('analysis.no_findings')}</p>
      ) : (
        groups.map((group) => (
          // Keyed by the run, so that another analysis starts with its own open group
          <details key={`${analysis.run_id}:${group.severity}`} className="findings" open={group.open}>
            <summary>
              <StatusBadge tone={SEVERITY_TONE[group.severity]}>{tCode('severity', group.severity)}</StatusBadge>{' '}
              <strong>
                {formatNumber(group.findings.length)}
                {t('analysis.count_unit')}
              </strong>
            </summary>
            <div className="table-wrap">
              <table className="findings-table">
                <thead>
                  <tr>
                    <th>{t('analysis.kind')}</th>
                    <th>{t('analysis.target')}</th>
                    <th>{t('analysis.description')}</th>
                  </tr>
                </thead>
                <tbody>
                  {group.findings.map((finding, index) => (
                    <tr key={index}>
                      <td>{tCode('finding_kind', finding.kind)}</td>
                      <td>
                        {finding.requirement_codes.length === 0
                          ? t('analysis.whole_project')
                          : finding.requirement_codes.map((code, i) => (
                              // A line may break between two codes, never inside one
                              <Fragment key={code}>
                                {i > 0 && ', '}
                                <span className="nowrap">{code}</span>
                              </Fragment>
                            ))}
                      </td>
                      <td>{finding.description}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </details>
        ))
      )}

      <h3>{t('analysis.perspectives')}</h3>
      <p>{t('analysis.perspectives_note')}</p>
      <ul>
        {analysis.checked_perspectives.map((perspective, index) => (
          <li key={index}>{perspective}</li>
        ))}
      </ul>

      <h3>{t('analysis.candidates')}</h3>
      <p>
        <strong>
          {t('analysis.criteria_set')} {formatNumber(withCriteria)} / {formatNumber(requirements.length)}
          {t('analysis.count_unit')}
        </strong>
      </p>
      <p>{t('analysis.replace_note')}</p>
      {/* A deleted requirement is not in the list, so its candidates are not shown */}
      {requirements.map((requirement) => {
        const own = analysis.candidates.filter((c) => c.requirement_id === requirement.id)
        if (own.length === 0) {
          return null
        }
        return (
          <CandidateGroup
            key={`${analysis.run_id}:${requirement.id}`}
            requirement={requirement}
            candidates={own}
            disabled={!canChange || !analysis.latest || requirement.status !== 'ANALYZED'}
            onSave={(ids) => onSave(requirement.id, ids)}
          />
        )
      })}
    </section>
  )
}
