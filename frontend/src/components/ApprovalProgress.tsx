import type { ApprovalStep, Deliverable } from '../api/deliverables'
import { stampDate, stampName } from '../logic/stamp'
import { t } from '../messages'
import { formatDateTime, formatNumber } from '../messages/format'

/**
 * DES-SCR-006: one box per step of the route, stamped when approved. The stamp is only a picture of what
 * is written below it; it signs and proves nothing.
 */
export default function ApprovalProgress({ deliverable }: { deliverable: Deliverable }) {
  return (
    <ol className="stamps" aria-label={t('deliverable.progress')}>
      {deliverable.steps.map((step) => {
        const current = step.step_no === deliverable.current_step
        return (
          <li key={step.step_no} aria-current={current ? 'step' : undefined}>
            <div className="stamp-head">
              {formatNumber(step.step_no)} {t(`role.${step.required_role}`)}
            </div>
            <Stamp step={step} current={current} />
          </li>
        )
      })}
    </ol>
  )
}

function Stamp({ step, current }: { step: ApprovalStep; current: boolean }) {
  if (!step.approved_by || !step.approved_at) {
    return (
      <div className="stamp-body">
        <div className="seal-empty" aria-hidden="true" />
        <div className="stamp-note">{t(current ? 'phase.current_step' : 'deliverable.not_approved')}</div>
      </div>
    )
  }
  const name = stampName(step.approved_by)
  return (
    <div className="stamp-body">
      <div className="seal" aria-hidden="true">
        <span>{t('stamp.approved')}</span>
        <span className="seal-date">{stampDate(step.approved_at)}</span>
        <span className={name.small ? 'seal-name small-name' : 'seal-name'}>{name.text}</span>
      </div>
      <div className="stamp-note">
        {step.approved_by}
        <br />
        {formatDateTime(step.approved_at)}
      </div>
    </div>
  )
}
