import { useState } from 'react'
import { deleteRequirement, updateRequirement, type Requirement } from '../api/requirements'
import { t } from '../messages'
import CriteriaBadge from './CriteriaBadge'
import ErrorList from './ErrorList'
import RequirementForm from './RequirementForm'
import StatusBadge, { REQUIREMENT_TONE } from './StatusBadge'
import { useAction } from './useAction'

interface Props {
  requirement: Requirement
  canChange: boolean
  onChanged: () => Promise<void>
}

/** DES-SCR-004: one requirement with editing and deletion (REQ-004). */
export default function RequirementItem({ requirement, canChange, onChanged }: Props) {
  const [mode, setMode] = useState<'view' | 'edit' | 'confirm-delete'>('view')
  const { busy, errors, run } = useAction()
  const { id, code, title, category, original_text, acceptance_conditions, status } = requirement

  return (
    <article className="card">
      <h3>
        {code} {title}
      </h3>
      <p>
        {t('requirement.category')}: {t(`category.${category}`)} / {t('phase.status')}:{' '}
        <StatusBadge tone={REQUIREMENT_TONE[status]}>{t(`requirement_status.${status}`)}</StatusBadge>
      </p>
      <p className="pre-wrap">{original_text}</p>
      <p>
        {t('requirement.acceptance_conditions')}: <CriteriaBadge conditions={acceptance_conditions} />
      </p>
      {acceptance_conditions.length > 0 && (
        <ul>
          {acceptance_conditions.map((condition, index) => (
            <li key={index}>{condition}</li>
          ))}
        </ul>
      )}
      <ErrorList errors={errors} />
      {mode === 'view' && (
        <p>
          <button
            type="button"
            disabled={!canChange}
            aria-label={`${code}: ${t('requirement.edit')}`}
            onClick={() => setMode('edit')}
          >
            {t('requirement.edit')}
          </button>{' '}
          <button
            type="button"
            disabled={!canChange}
            aria-label={`${code}: ${t('requirement.delete')}`}
            onClick={() => setMode('confirm-delete')}
          >
            {t('requirement.delete')}
          </button>
        </p>
      )}
      {mode === 'confirm-delete' && (
        <p>
          {t('requirement.delete_confirm')}{' '}
          <button
            type="button"
            disabled={!canChange || busy}
            onClick={() =>
              void run(async () => {
                await deleteRequirement(id)
                await onChanged()
              })
            }
          >
            {t('requirement.delete_execute')}
          </button>{' '}
          <button type="button" onClick={() => setMode('view')}>
            {t('common.cancel')}
          </button>
        </p>
      )}
      {mode === 'edit' && (
        <>
          {status === 'ANALYZED' && <p>{t('requirement.analysis_reset')}</p>}
          <RequirementForm
            initial={{ title, category, original_text }}
            submitLabel={t('project.save')}
            disabled={!canChange || busy}
            onSubmit={(input) =>
              void run(async () => {
                await updateRequirement(id, input)
                await onChanged()
                setMode('view')
              })
            }
          />
          <button type="button" onClick={() => setMode('view')}>
            {t('common.cancel')}
          </button>
        </>
      )}
    </article>
  )
}
