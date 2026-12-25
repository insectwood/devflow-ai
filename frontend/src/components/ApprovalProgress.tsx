import type { Deliverable } from '../api/deliverables'
import { t } from '../messages'
import { formatDateTime, formatNumber } from '../messages/format'

/** DES-SCR-006: the route of the current round, with the current step highlighted. */
export default function ApprovalProgress({ deliverable }: { deliverable: Deliverable }) {
  return (
    <section>
      <h2>{t('deliverable.progress')}</h2>
      <p>
        {t('phase.status')}: {t(`status.${deliverable.status}`)} / {t('deliverable.round')}:{' '}
        {formatNumber(deliverable.round_no)}
      </p>
      <table>
        <thead>
          <tr>
            <th>{t('route.step')}</th>
            <th>{t('field.role')}</th>
            <th>{t('deliverable.approver')}</th>
            <th>{t('deliverable.approved_at')}</th>
          </tr>
        </thead>
        <tbody>
          {deliverable.steps.map((step) => {
            const current = step.step_no === deliverable.current_step
            return (
              <tr key={step.step_no} aria-current={current ? 'step' : undefined} style={{ fontWeight: current ? 'bold' : 'normal' }}>
                <td>
                  {step.step_no}
                  {current && ` (${t('phase.current_step')})`}
                </td>
                <td>{t(`role.${step.required_role}`)}</td>
                <td>{step.approved_by ?? t('deliverable.not_approved')}</td>
                <td>{step.approved_at && formatDateTime(step.approved_at)}</td>
              </tr>
            )
          })}
        </tbody>
      </table>
    </section>
  )
}
