import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { listAgentRuns, type AgentRun } from '../api/agentRuns'
import { errorMessages, isUnauthenticated } from '../api/errors'
import AgentRunItem from '../components/AgentRunItem'
import ErrorList from '../components/ErrorList'
import { t } from '../messages'

/** DES-SCR-009: the AI run log, newest first. */
export default function AgentRunPage() {
  const { id = '' } = useParams()
  const navigate = useNavigate()
  const [runs, setRuns] = useState<AgentRun[]>()
  const [loadErrors, setLoadErrors] = useState<string[]>([])

  useEffect(() => {
    listAgentRuns(id).then(
      (found) => {
        setRuns(found)
        setLoadErrors([])
      },
      (e: unknown) => {
        if (isUnauthenticated(e)) {
          navigate('/login', { replace: true })
        } else {
          setRuns(undefined)
          setLoadErrors(errorMessages(e))
        }
      },
    )
  }, [id, navigate])

  return (
    <main>
      <p>
        <Link to={`/projects/${id}`}>{t('run.back')}</Link>
      </p>
      <h1>{t('run.page_title')}</h1>
      <ErrorList errors={loadErrors} />
      {!runs ? (
        loadErrors.length === 0 && <p>{t('common.loading')}</p>
      ) : runs.length === 0 ? (
        <p>{t('run.none')}</p>
      ) : (
        runs.map((run) => <AgentRunItem key={run.id} run={run} />)
      )}
    </main>
  )
}
