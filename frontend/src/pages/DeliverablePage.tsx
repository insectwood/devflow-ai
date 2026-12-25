import { useCallback, useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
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
import { t } from '../messages'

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
  const [data, setData] = useState<Data>()
  const [loadErrors, setLoadErrors] = useState<string[]>([])

  const load = useCallback(
    () =>
      read(deliverableId).then(
        (found) => {
          setData(found)
          setLoadErrors([])
        },
        (e: unknown) => {
          if (isUnauthenticated(e)) {
            navigate('/login', { replace: true })
          } else {
            setData(undefined)
            setLoadErrors(errorMessages(e))
          }
        },
      ),
    [deliverableId, navigate],
  )

  useEffect(() => {
    void load()
  }, [load])

  // A deliverable of another project is not shown under this project's URL
  const shown = data && data.deliverable.project_id === id ? data : undefined

  return (
    <main>
      <p>
        <Link to={`/projects/${id}`}>{t('deliverable.back')}</Link>
      </p>
      <ErrorList errors={data && !shown ? [t('error.not_found')] : loadErrors} />
      {!data && loadErrors.length === 0 && <p>{t('common.loading')}</p>}
      {shown && (
        <>
          <h1>
            {t(`phase.${shown.deliverable.type}`)}: {t('deliverable.page_title')}
          </h1>
          <ApprovalProgress deliverable={shown.deliverable} />
          <ApprovalActions key={deliverableId} deliverable={shown.deliverable} onChanged={load} />
          <h2>{t('deliverable.content')}</h2>
          {shown.deliverable.type === 'REQUIREMENTS' ? (
            <DeliverableContent requirements={shown.requirements} />
          ) : shown.design ? (
            <DesignView content={shown.design} />
          ) : (
            <p>{t('design.none')}</p>
          )}
          <ApprovalHistory projectId={id} records={shown.records} />
        </>
      )}
    </main>
  )
}
