import { useState } from 'react'
import type { Candidate } from '../api/analysis'
import type { Requirement } from '../api/requirements'
import { t } from '../messages'
import { chosen, isChanged, toggle, type Draft } from '../logic/selection'
import CriteriaBadge from './CriteriaBadge'

interface Props {
  requirement: Requirement
  candidates: Candidate[]
  disabled: boolean
  /** Resolves to whether the selection was saved. */
  onSave: (candidateIds: string[]) => Promise<boolean>
}

/**
 * The candidates of one requirement, saved on their own (REQ-006). Saving is possible only after the
 * selection was changed, so that criteria kept from an earlier analysis are not cleared by accident.
 */
export default function CandidateGroup({ requirement, candidates, disabled, onSave }: Props) {
  const [draft, setDraft] = useState<Draft>()
  const checked = chosen(candidates, draft)
  const changed = isChanged(candidates, draft)
  const { code, title, acceptance_conditions, status } = requirement

  async function save() {
    if (await onSave(candidates.filter((c) => checked.has(c.id)).map((c) => c.id))) {
      setDraft(undefined)
    }
  }

  return (
    <fieldset>
      <legend>
        {code} {title} <CriteriaBadge conditions={acceptance_conditions} />
      </legend>
      <p>{t('analysis.current_conditions')}:</p>
      {acceptance_conditions.length === 0 ? (
        <p className="muted">{t('requirement.not_set')}</p>
      ) : (
        <ul>
          {acceptance_conditions.map((condition, index) => (
            <li key={index}>{condition}</li>
          ))}
        </ul>
      )}
      {status === 'DRAFT' && <p>{t('analysis.requirement_changed')}</p>}
      <p>{t('analysis.candidates')}:</p>
      {candidates.map((candidate) => (
        <div key={candidate.id}>
          <label className="check">
            <input
              type="checkbox"
              checked={checked.has(candidate.id)}
              disabled={disabled}
              onChange={() => setDraft(toggle(candidates, draft, candidate.id))}
            />
            <span>{candidate.text}</span>
          </label>
        </div>
      ))}
      <p>
        <button
          type="button"
          aria-label={`${code}: ${t('analysis.save_selection')}`}
          disabled={disabled || !changed}
          onClick={() => void save()}
        >
          {t('analysis.save_selection')}
        </button>
      </p>
    </fieldset>
  )
}
