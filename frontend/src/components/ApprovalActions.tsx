import { useState } from 'react'
import { useNavigate } from 'react-router'
import { ApiError } from '../api/client'
import {
  approveDeliverable,
  rejectDeliverable,
  submitDeliverable,
  type Deliverable,
  type MissingCondition,
} from '../api/deliverables'
import { errorMessages, isUnauthenticated } from '../api/errors'
import { t, tCode } from '../messages'
import ErrorList from './ErrorList'

interface Props {
  deliverable: Deliverable
  onChanged: () => Promise<void>
}

function missingConditions(error: unknown): MissingCondition[] {
  if (!(error instanceof ApiError) || error.body.code !== 'SUBMIT_PRECONDITION_FAILED') {
    return []
  }
  const details = error.body.details as { missing?: MissingCondition[] } | undefined
  return details?.missing ?? []
}

/**
 * DES-SCR-006: submission, approval and rejection. Which of them the user may do is decided by the
 * server ({@code available_actions}); the others stay visible but disabled.
 */
export default function ApprovalActions({ deliverable, onChanged }: Props) {
  const navigate = useNavigate()
  const [comment, setComment] = useState('')
  const [confirming, setConfirming] = useState<'SUBMIT' | 'APPROVE'>()
  const [busy, setBusy] = useState(false)
  const [errors, setErrors] = useState<string[]>([])
  const [missing, setMissing] = useState<MissingCondition[]>([])
  const { id, row_version, available_actions, approve_blocked_by } = deliverable

  async function run(operation: () => Promise<unknown>) {
    setBusy(true)
    setConfirming(undefined)
    setErrors([])
    setMissing([])
    try {
      await operation()
      setComment('')
      await onChanged()
    } catch (error) {
      if (isUnauthenticated(error)) {
        navigate('/login', { replace: true })
        return
      }
      setErrors(errorMessages(error))
      setMissing(missingConditions(error))
      // Refused because of the state, for example someone else acted first: show the latest one
      if (error instanceof ApiError && (error.status === 403 || error.status === 409)) {
        await onChanged()
      }
    } finally {
      setBusy(false)
    }
  }

  const can = (action: Deliverable['available_actions'][number]) => !busy && available_actions.includes(action)

  return (
    <section>
      <ErrorList errors={errors} />
      {missing.length > 0 && (
        <ul>
          {missing.map(({ condition, targets }) => (
            <li key={condition}>
              {tCode('condition', condition)}
              {targets.length > 0 && `: ${targets.map((target) => tCode('role', target)).join(', ')}`}
            </li>
          ))}
        </ul>
      )}
      {approve_blocked_by && <p>{tCode('blocked', approve_blocked_by)}</p>}
      <p>
        <label>
          {t('deliverable.comment')}
          <br />
          <textarea
            rows={4}
            cols={60}
            value={comment}
            disabled={busy || !(available_actions.includes('APPROVE') || available_actions.includes('REJECT'))}
            onChange={(e) => setComment(e.target.value)}
          />
        </label>
        <br />
        {t('deliverable.comment_hint')}
      </p>
      <p>
        <button type="button" disabled={!can('SUBMIT')} onClick={() => setConfirming('SUBMIT')}>
          {t('action.SUBMIT')}
        </button>{' '}
        <button type="button" disabled={!can('APPROVE')} onClick={() => setConfirming('APPROVE')}>
          {t('action.APPROVE')}
        </button>{' '}
        <button
          type="button"
          disabled={!can('REJECT') || comment.trim() === ''}
          onClick={() => void run(() => rejectDeliverable(id, row_version, comment))}
        >
          {t('action.REJECT')}
        </button>
      </p>
      {confirming && can(confirming) && (
        <p>
          {t(confirming === 'SUBMIT' ? 'deliverable.submit_confirm' : 'deliverable.approve_confirm')}{' '}
          <button
            type="button"
            onClick={() =>
              void run(() =>
                confirming === 'SUBMIT'
                  ? submitDeliverable(id, row_version)
                  : approveDeliverable(id, row_version, comment),
              )
            }
          >
            {t(`action.${confirming}`)}
          </button>{' '}
          <button type="button" onClick={() => setConfirming(undefined)}>
            {t('common.cancel')}
          </button>
        </p>
      )}
    </section>
  )
}
