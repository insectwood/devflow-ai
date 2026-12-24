import { useCallback, useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { errorMessages, isUnauthenticated } from '../api/errors'
import { getProject, type ProjectDetail } from '../api/projects'
import { createRequirement, listRequirements, type Requirement } from '../api/requirements'
import AnalysisSection from '../components/AnalysisSection'
import ErrorList from '../components/ErrorList'
import RequirementForm from '../components/RequirementForm'
import RequirementItem from '../components/RequirementItem'
import { useAction } from '../components/useAction'
import { t } from '../messages'

/** DES-SCR-004: requirements and their AI analysis. */
export default function RequirementPage() {
  const { id = '' } = useParams()
  const navigate = useNavigate()
  const [data, setData] = useState<{ project: ProjectDetail; requirements: Requirement[] }>()
  const [loadErrors, setLoadErrors] = useState<string[]>([])
  const [analyzing, setAnalyzing] = useState(false)
  const { busy, errors, run } = useAction()

  const load = useCallback(
    () =>
      Promise.all([getProject(id), listRequirements(id)]).then(
        ([project, requirements]) => {
          setData({ project, requirements })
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
    [id, navigate],
  )

  useEffect(() => {
    void load()
  }, [load])

  // The server makes the final decision; this only disables what it would refuse.
  const editable =
    !!data &&
    data.project.my_roles.includes('PM') &&
    data.project.phases.some((phase) => phase.type === 'REQUIREMENTS' && phase.status === 'DRAFT')
  // Nothing can be changed while an analysis is running
  const canChange = editable && !analyzing

  return (
    <main>
      <p>
        <Link to={`/projects/${id}`}>{t('requirement.back')}</Link>
      </p>
      <ErrorList errors={loadErrors} />
      {!data ? (
        loadErrors.length === 0 && <p>{t('common.loading')}</p>
      ) : (
        <>
          <h1>
            {data.project.name}: {t('requirement.page_title')}
          </h1>
          {data.requirements.length === 0 && <p>{t('requirement.none')}</p>}
          {data.requirements.map((requirement) => (
            <RequirementItem key={requirement.id} requirement={requirement} canChange={canChange} onChanged={load} />
          ))}
          <AnalysisSection
            key={id}
            projectId={id}
            requirements={data.requirements}
            canChange={editable}
            running={analyzing}
            onRunningChange={setAnalyzing}
            onChanged={load}
          />
          <h2>{t('requirement.create_title')}</h2>
          <ErrorList errors={errors} />
          <RequirementForm
            submitLabel={t('requirement.create')}
            disabled={!canChange || busy}
            onSubmit={(input, reset) =>
              void run(async () => {
                await createRequirement(id, input)
                reset()
                await load()
              })
            }
          />
        </>
      )}
    </main>
  )
}
