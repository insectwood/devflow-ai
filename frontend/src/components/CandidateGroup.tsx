import { useState } from 'react'
import type { Candidate } from '../api/analysis'
import type { Requirement } from '../api/requirements'
import { t } from '../messages'

interface Props {
  requirement: Requirement
  candidates: Candidate[]
  disabled: boolean
  onSave: (candidateIds: string[]) => void
}

/**
 * The candidates of one requirement, saved on their own (REQ-006). Saving is possible only after the
 * selection was changed, so that criteria kept from an earlier analysis are not cleared by accident.
 */
export default function CandidateGroup({ requirement, candidates, disabled, onSave }: Props) {
  const [checked, setChecked] = useState(() => new Set(candidates.filter((c) => c.adopted).map((c) => c.id)))
  const changed = candidates.some((c) => checked.has(c.id) !== c.adopted)
  const { code, title, acceptance_conditions, status } = requirement

  function toggle(id: string) {
    const next = new Set(checked)
    if (!next.delete(id)) {
      next.add(id)
    }
    setChecked(next)
  }

  return (
    <fieldset>
      <legend>
        {code} {title}
      </legend>
      <p>{t('analysis.current_conditions')}:</p>
      {acceptance_conditions.length === 0 ? (
        <p>{t('requirement.not_set')}</p>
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
          <label>
            <input
              type="checkbox"
              checked={checked.has(candidate.id)}
              disabled={disabled}
              onChange={() => toggle(candidate.id)}
            />{' '}
            {candidate.text}
          </label>
        </div>
      ))}
      <p>
        <button
          type="button"
          aria-label={`${code}: ${t('analysis.save_selection')}`}
          disabled={disabled || !changed}
          onClick={() => onSave(candidates.filter((c) => checked.has(c.id)).map((c) => c.id))}
        >
          {t('analysis.save_selection')}
        </button>
      </p>
    </fieldset>
  )
}
