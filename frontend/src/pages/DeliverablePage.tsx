import { useCallback, useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router'
import { ApiError } from '../api/client'
import { getDeliverable, listApprovalRecords, type ApprovalRecord, type Deliverable } from '../api/deliverables'
import { getDesignContent, type DesignContent } from '../api/designs'
import { errorMessages, isUnauthenticated } from '../api/errors'
import { listRequirements, type Requirement } from '../api/requirements'
import ApprovalActions from '../components/ApprovalActions'
import ApprovalHistory from '../components/ApprovalHistory'
import ApprovalProgress from '../components/ApprovalProgress'
import DeliverableContent from '../components/DeliverableContent'
import DesignView from '../components/DesignView'
import ErrorList from '../components/ErrorList'
import { useIsCurrent } from '../components/useIsCurrent'
import StatusBadge, { DELIVERABLE_TONE } from '../components/StatusBadge'
import { useRefreshOnReturn } from '../components/useRefreshOnReturn'
import { confirmKey } from '../logic/approval'
import { t } from '../messages'
import { formatNumber } from '../messages/format'

interface Data {
  deliverable: Deliverable
  requirements: Requirement[]
  design: DesignContent | undefined
  records: ApprovalRecord[]
}

/**
 * The content is read after the deliverable, never at the same time: it is locked while in review, so
 * either it is what the row version stands for, or the server refuses that version. The design is the one
 * the deliverable names.
 */
async function read(id: string): Promise<Data> {
  const deliverable = await getDeliverable(id)
  const [requirements, design, records] = await Promise.all([
    deliverable.type === 'REQUIREMENTS' ? listRequirements(deliverable.project_id) : Promise.resolve([]),
    deliverable.current_design_document_id ? getDesignContent(deliverable.current_design_document_id) : undefined,
    listApprovalRecords(id),
  ])
  return { deliverable, requirements, design, records }
}

/** DES-SCR-006: approval of one deliverable. */
export default function DeliverablePage() {
  const { id = '', deliverableId = '' } = useParams()
  const navigate = useNavigate()
  const [loaded, setData] = useState<Data>()
  const data = loaded?.deliverable.id === deliverableId ? loaded : undefined
  const [loadErrors, setLoadErrors] = useState<string[]>([])

  const readThis = useCallback(() => read(deliverableId), [deliverableId])

  const show = useCallback((found: Data) => {
    setData(found)
    setLoadErrors([])
  }, [])

  const isCurrent = useIsCurrent(deliverableId)

  const load = useCallback(
    () =>
      readThis().then(
        (found) => {
          if (isCurrent(deliverableId)) {
            show(found)
          }
        },
        (e: unknown) => {
          if (isUnauthenticated(e)) {
            navigate('/login', { replace: true })
            return
          }
          if (!isCurrent(deliverableId)) {
            return
          }
          // What is shown stays, with what is being typed, unless it no longer exists for this user
          if (e instanceof ApiError && e.status === 404) {
            setData(undefined)
          }
          setLoadErrors(errorMessages(e))
        },
      ),
    [deliverableId, readThis, show, navigate, isCurrent],
  )

  useEffect(() => {
    void load()
  }, [load])

  useRefreshOnReturn(readThis, {
    enabled: !!data || loadErrors.length > 0,
    apply: show,
    onGone: (gone) => {
      setData(undefined)
      setLoadErrors(gone)
    },
  })

  // A deliverable of another project is not shown under this project's URL
  const shown = data && data.deliverable.project_id === id ? data : undefined

  return (
    <main>
      <ErrorList errors={data && !shown ? [t('error.not_found')] : loadErrors} />
      {!data && loadErrors.length === 0 && <p>{t('common.loading')}</p>}
      {shown && (
        <>
          <div className="approval-head">
            <div>
              <h1>
                {t(`phase.${shown.deliverable.type}`)}: {t('deliverable.page_title')}
              </h1>
              <p>
                <StatusBadge tone={DELIVERABLE_TONE[shown.deliverable.status]}>
                  {t(`status.${shown.deliverable.status}`)}
                </StatusBadge>{' '}
                {t('deliverable.round')}: {formatNumber(shown.deliverable.round_no)}
              </p>
              {shown.deliverable.remaining_steps.length > 0 && (
                <p>
                  {t('phase.remaining_steps')}:{' '}
                  {shown.deliverable.remaining_steps.map((role) => t(`role.${role}`)).join(' → ')}
                </p>
              )}
            </div>
            <ApprovalProgress deliverable={shown.deliverable} />
          </div>
          {/* In this order on a narrow screen: operations, history, content */}
          <div className="approval">
            <div className="approval-side">
              <ApprovalActions
                key={deliverableId}
                deliverable={shown.deliverable}
                contentKey={confirmKey(
                  shown.deliverable.row_version,
                  shown.deliverable.current_design_document_id,
                  shown.requirements,
                )}
                onChanged={load}
              />
              <ApprovalHistory projectId={id} records={shown.records} />
            </div>
            <section className="approval-content">
              <h2>{t('deliverable.content')}</h2>
              {shown.deliverable.type === 'REQUIREMENTS' ? (
                <DeliverableContent requirements={shown.requirements} />
              ) : shown.design ? (
                <DesignView content={shown.design} />
              ) : (
                <p>{t('design.none')}</p>
              )}
            </section>
          </div>
        </>
      )}
    </main>
  )
}
