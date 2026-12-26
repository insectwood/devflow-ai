import { useCallback, useEffect, useState, type SubmitEvent } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { ApiError } from '../api/client'
import {
  getDeliverable,
  listApprovalRecords,
  listDeliverables,
  type ApprovalRecord,
  type Deliverable,
} from '../api/deliverables'
import { generateDesign, getDesignContent, type DesignContent } from '../api/designs'
import { errorMessages, isUnauthenticated } from '../api/errors'
import { getProject, type ProjectDetail } from '../api/projects'
import DesignView from '../components/DesignView'
import ErrorList from '../components/ErrorList'
import { useIsCurrent } from '../components/useIsCurrent'
import { useRefreshOnReturn } from '../components/useRefreshOnReturn'
import { t } from '../messages'
import { formatNumber } from '../messages/format'

const INSTRUCTIONS_MAX = 1000

interface Data {
  project: ProjectDetail
  requirements: Deliverable
  design: Deliverable
  records: ApprovalRecord[]
  content: DesignContent | undefined
}

async function read(projectId: string): Promise<Data> {
  const [project, deliverables] = await Promise.all([getProject(projectId), listDeliverables(projectId)])
  const idOf = (type: string) => deliverables.find((deliverable) => deliverable.type === type)!.id
  const [requirements, design] = await Promise.all([
    getDeliverable(idOf('REQUIREMENTS')),
    getDeliverable(idOf('BASIC_DESIGN')),
  ])
  const [records, content] = await Promise.all([
    listApprovalRecords(design.id),
    design.current_design_document_id ? getDesignContent(design.current_design_document_id) : undefined,
  ])
  return { project, requirements, design, records, content }
}

/** DES-SCR-007: generating and reading the basic design (REQ-008, REQ-009, REQ-013). */
export default function DesignPage() {
  const { id = '' } = useParams()
  const navigate = useNavigate()
  const [loaded, setData] = useState<Data>()
  const data = loaded?.project.id === id ? loaded : undefined
  const [loadErrors, setLoadErrors] = useState<string[]>([])
  const [errors, setErrors] = useState<string[]>([])
  const [failed, setFailed] = useState(false)
  const [instructions, setInstructions] = useState('')
  const [running, setRunning] = useState(false)
  const [seconds, setSeconds] = useState(0)

  const readThis = useCallback(() => read(id), [id])

  const show = useCallback((found: Data) => {
    setData(found)
    setLoadErrors([])
  }, [])

  const isCurrent = useIsCurrent(id)

  const load = useCallback(
    () =>
      readThis().then(
        (found) => {
          if (isCurrent(id)) {
            show(found)
          }
        },
        (e: unknown) => {
          if (isUnauthenticated(e)) {
            navigate('/login', { replace: true })
            return
          }
          if (!isCurrent(id)) {
            return
          }
          // What is shown stays, with what is being typed, unless it no longer exists for this user
          if (e instanceof ApiError && e.status === 404) {
            setData(undefined)
          }
          setLoadErrors(errorMessages(e))
        },
      ),
    [id, readThis, show, navigate, isCurrent],
  )

  useEffect(() => {
    void load()
  }, [load])

  useRefreshOnReturn(readThis, {
    enabled: (!!data || loadErrors.length > 0) && !running,
    apply: show,
    onGone: (gone) => {
      setData(undefined)
      setLoadErrors(gone)
    },
  })

  useEffect(() => {
    if (!running) {
      return
    }
    const started = Date.now()
    const timer = setInterval(() => setSeconds(Math.floor((Date.now() - started) / 1000)), 1000)
    return () => clearInterval(timer)
  }, [running])

  async function generate(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault()
    setErrors([])
    setFailed(false)
    setSeconds(0)
    setRunning(true)
    try {
      await generateDesign(id, instructions)
      setInstructions('')
    } catch (e) {
      setErrors(errorMessages(e))
      setFailed(e instanceof ApiError && e.body.code === 'AGENT_FAILED')
    } finally {
      // Also after a failure: what may be done can be different now
      await load()
      setRunning(false)
    }
  }

  const passed = data?.requirements.status === 'APPROVED'
  const isPm = data?.project.my_roles.includes('PM') ?? false
  const canGenerate = isPm && passed && data?.design.status === 'DRAFT' && !running
  // What the next generation will receive: the comment of the round just before this one
  const rejection = data?.records.find(
    (record) => record.round_no === data.design.round_no - 1 && record.action === 'REJECT',
  )?.comment

  return (
    <main>
      <ErrorList errors={loadErrors} />
      {!data ? (
        loadErrors.length === 0 && <p>{t('common.loading')}</p>
      ) : (
        <>
          <h1>{t('design.page_title')}</h1>
          {!passed && (
            <section role="note" className="notice">
              <p>{t(data.requirements.status === 'IN_REVIEW' ? 'gate.IN_REVIEW' : 'gate.NOT_SUBMITTED')}</p>
              <p>
                {t('phase.remaining_steps')}:{' '}
                {data.requirements.remaining_steps.map((role) => t(`role.${role}`)).join(' → ')}
              </p>
              <p>
                <Link to={`/projects/${id}/deliverables/${data.requirements.id}`}>{t('design.open_gate')}</Link>
              </p>
            </section>
          )}
          {data.design.status !== 'DRAFT' && (
            <p role="note" className="notice">
              {t('design.locked')}
            </p>
          )}
          {rejection && data.design.status === 'DRAFT' && (
            <section role="note" className="notice">
              <p>{t('design.rejection_used')}:</p>
              <p className="pre-wrap">{rejection}</p>
            </section>
          )}
          <form onSubmit={(e) => void generate(e)} className="card">
            <p>
              <label>
                {t('design.instructions')}
                <textarea
                  rows={4}
                  maxLength={INSTRUCTIONS_MAX}
                  value={instructions}
                  disabled={!canGenerate}
                  onChange={(e) => setInstructions(e.target.value)}
                />
              </label>
            </p>
            <button type="submit" className="primary" disabled={!canGenerate}>
              {t(data.content ? 'design.regenerate' : 'design.generate')}
            </button>
          </form>
          {running && (
            <p role="status" className="running">
              {t('design.running')} {t('analysis.elapsed')}: {formatNumber(seconds)}
              {t('analysis.seconds')}
              <br />
              {t('design.running_note')}
            </p>
          )}
          <ErrorList errors={errors} />
          {failed && (
            <p>
              <Link to={`/projects/${id}/agent-runs`}>{t('analysis.open_run_log')}</Link>
            </p>
          )}
          {data.content ? <DesignView content={data.content} /> : <p>{t('design.none')}</p>}
        </>
      )}
    </main>
  )
}
