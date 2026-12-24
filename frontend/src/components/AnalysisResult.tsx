import type { Analysis, Severity } from '../api/analysis'
import type { Requirement } from '../api/requirements'
import { t, tCode } from '../messages'
import { formatDateTime } from '../messages/format'
import CandidateGroup from './CandidateGroup'

const SEVERITY_ORDER: Severity[] = ['ERROR', 'WARN', 'INFO']

interface Props {
  analysis: Analysis
  requirements: Requirement[]
  canChange: boolean
  onSave: (requirementId: string, candidateIds: string[]) => void
}

/** DES-SCR-004: the result of one analysis (REQ-005). */
export default function AnalysisResult({ analysis, requirements, canChange, onSave }: Props) {
  const findings = [...analysis.findings].sort(
    (a, b) => SEVERITY_ORDER.indexOf(a.severity) - SEVERITY_ORDER.indexOf(b.severity),
  )

  return (
    <section>
      <p>
        {t('analysis.finished_at')}: {formatDateTime(analysis.finished_at)}
      </p>
      {analysis.model === 'fake' && <p role="note">{t('analysis.fake')}</p>}
      {!analysis.latest && <p role="note">{t('analysis.not_latest')}</p>}

      <h3>{t('analysis.findings')}</h3>
      {findings.length === 0 ? (
        <p>{t('analysis.no_findings')}</p>
      ) : (
        <table>
          <thead>
            <tr>
              <th>{t('analysis.severity')}</th>
              <th>{t('analysis.kind')}</th>
              <th>{t('analysis.target')}</th>
              <th>{t('analysis.description')}</th>
            </tr>
          </thead>
          <tbody>
            {findings.map((finding, index) => (
              <tr key={index}>
                <td>{tCode('severity', finding.severity)}</td>
                <td>{tCode('finding_kind', finding.kind)}</td>
                <td>
                  {finding.requirement_codes.length === 0
                    ? t('analysis.whole_project')
                    : finding.requirement_codes.join(', ')}
                </td>
                <td>{finding.description}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}

      <h3>{t('analysis.perspectives')}</h3>
      <p>{t('analysis.perspectives_note')}</p>
      <ul>
        {analysis.checked_perspectives.map((perspective, index) => (
          <li key={index}>{perspective}</li>
        ))}
      </ul>

      <h3>{t('analysis.candidates')}</h3>
      <p>{t('analysis.replace_note')}</p>
      {/* A deleted requirement is not in the list, so its candidates are not shown */}
      {requirements.map((requirement) => {
        const own = analysis.candidates.filter((c) => c.requirement_id === requirement.id)
        if (own.length === 0) {
          return null
        }
        return (
          <CandidateGroup
            key={`${analysis.run_id}:${requirement.id}:${own.map((c) => c.adopted).join()}`}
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
