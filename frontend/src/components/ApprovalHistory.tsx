import { Link } from 'react-router'
import type { ApprovalRecord } from '../api/deliverables'
import { t } from '../messages'
import { formatDateTime, formatNumber } from '../messages/format'

/** DES-SCR-006: submissions, approvals and rejections per round (REQ-010). */
export default function ApprovalHistory({ projectId, records }: { projectId: string; records: ApprovalRecord[] }) {
  const rounds = [...new Set(records.map((record) => record.round_no))]
  return (
    <section className="history">
      <h2>{t('deliverable.history')}</h2>
      {records.length === 0 && <p>{t('deliverable.history_none')}</p>}
      {rounds.map((round) => (
        <div key={round}>
          <h3>
            {t('deliverable.round')}: {formatNumber(round)}
          </h3>
          <ul>
            {records
              .filter((record) => record.round_no === round)
              .map((record) => (
                <li key={record.step_no ?? 'submit'}>
                  {formatDateTime(record.created_at)} {t(`action_done.${record.action}`)}
                  {record.step_no !== null && ` / ${t('route.step')} ${record.step_no}`}
                  {record.role && ` / ${t(`role.${record.role}`)}`} / {record.actor_name}
                  {record.design_document_id && (
                    <>
                      {' '}
                      <Link to={`/projects/${projectId}/designs/${record.design_document_id}`}>
                        {t('design.open_at_record')}
                      </Link>
                    </>
                  )}
                  {record.comment && <p className="quote pre-wrap">{record.comment}</p>}
                </li>
              ))}
          </ul>
        </div>
      ))}
    </section>
  )
}
