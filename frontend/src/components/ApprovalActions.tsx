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
import { operationsFor } from '../logic/approval'
import { t, tCode } from '../messages'
import ErrorList from './ErrorList'

interface Props {
  deliverable: Deliverable
  /** What is on the screen; a confirmation is closed when it changes. */
  contentKey: string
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
 * server ({@code available_actions}). Operations that do not fit the status are not shown; those the user
 * may not use are shown disabled.
 */
export default function ApprovalActions({ deliverable, contentKey, onChanged }: Props) {
  const navigate = useNavigate()
  const [comment, setComment] = useState('')
  const [pending, setPending] = useState<{ action: 'SUBMIT' | 'APPROVE'; contentKey: string }>()
  const [busy, setBusy] = useState(false)
  const [errors, setErrors] = useState<string[]>([])
  const [missing, setMissing] = useState<MissingCondition[]>([])
  const { id, status, row_version, available_actions, approve_blocked_by } = deliverable
  const operations = operationsFor(status)
  // Forgotten, not only hidden, so that it does not come back if the content changes back
  if (pending && pending.contentKey !== contentKey) {
    setPending(undefined)
  }
  const confirming = pending?.contentKey === contentKey ? pending.action : undefined
  const ask = (action: 'SUBMIT' | 'APPROVE') => setPending({ action, contentKey })

  async function run(operation: () => Promise<unknown>) {
    setBusy(true)
    setPending(undefined)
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

  const messages = (
    <>
      <ErrorList errors={errors} />
      {missing.length > 0 && (
        <ul className="errors">
          {missing.map(({ condition, targets }) => (
            <li key={condition}>
              {tCode('condition', condition)}
              {targets.length > 0 && `: ${targets.map((target) => tCode('role', target)).join(', ')}`}
            </li>
          ))}
        </ul>
      )}
    </>
  )

  // Nothing to do any more; why the last attempt was refused is still shown
  if (operations.length === 0) {
    return messages
  }

  return (
    <section className="card">
      <h2>{t(status === 'DRAFT' ? 'approval.submit_title' : 'approval.yours_title')}</h2>
      {messages}
      {approve_blocked_by && <p className="notice">{tCode('blocked', approve_blocked_by)}</p>}
      {status === 'IN_REVIEW' && (
        <p>
          <label>
            {t('deliverable.comment')}
            <textarea
              rows={4}
              value={comment}
              disabled={busy || !(available_actions.includes('APPROVE') || available_actions.includes('REJECT'))}
              onChange={(e) => setComment(e.target.value)}
            />
          </label>
          <small className="muted">{t('deliverable.comment_hint')}</small>
        </p>
      )}
      {confirming && can(confirming) ? (
        <div className="confirm">
          <p>{t(confirming === 'SUBMIT' ? 'deliverable.submit_confirm' : 'deliverable.approve_confirm')}</p>
          <div className="buttons">
            <button
              type="button"
              className="primary"
              onClick={() =>
                void run(() =>
                  confirming === 'SUBMIT'
                    ? submitDeliverable(id, row_version)
                    : approveDeliverable(id, row_version, comment),
                )
              }
            >
              {t(`action.${confirming}`)}
            </button>
            <button type="button" onClick={() => setPending(undefined)}>
              {t('common.cancel')}
            </button>
          </div>
        </div>
      ) : (
        <div className="buttons">
          {operations.map((operation) =>
            operation === 'REJECT' ? (
              <button
                key={operation}
                type="button"
                className="reject"
                disabled={!can('REJECT') || comment.trim() === ''}
                onClick={() => void run(() => rejectDeliverable(id, row_version, comment))}
              >
                {t('action.REJECT')}
              </button>
            ) : (
              <button
                key={operation}
                type="button"
                className="primary"
                disabled={!can(operation)}
                onClick={() => ask(operation)}
              >
                {t(`action.${operation}`)}
              </button>
            ),
          )}
        </div>
      )}
    </section>
  )
}
