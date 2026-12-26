import { useCallback, useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router'
import { ApiError } from '../api/client'
import { errorMessages, isUnauthenticated } from '../api/errors'
import { getProject, type ProjectDetail } from '../api/projects'
import { createRequirement, listRequirements, type Requirement } from '../api/requirements'
import AnalysisSection from '../components/AnalysisSection'
import ErrorList from '../components/ErrorList'
import { useIsCurrent } from '../components/useIsCurrent'
import RequirementForm from '../components/RequirementForm'
import RequirementItem from '../components/RequirementItem'
import { useAction } from '../components/useAction'
import { useRefreshOnReturn } from '../components/useRefreshOnReturn'
import { t } from '../messages'

/** DES-SCR-004: requirements and their AI analysis. */
export default function RequirementPage() {
  const { id = '' } = useParams()
  const navigate = useNavigate()
  const [loaded, setData] = useState<{ project: ProjectDetail; requirements: Requirement[] }>()
  const data = loaded?.project.id === id ? loaded : undefined
  const [loadErrors, setLoadErrors] = useState<string[]>([])
  const [analyzing, setAnalyzing] = useState(false)
  const { busy, errors, run } = useAction()

  const read = useCallback(
    () =>
      Promise.all([getProject(id), listRequirements(id)]).then(([project, requirements]) => ({ project, requirements })),
    [id],
  )

  const show = useCallback((found: { project: ProjectDetail; requirements: Requirement[] }) => {
    setData(found)
    setLoadErrors([])
  }, [])

  const isCurrent = useIsCurrent(id)

  const load = useCallback(
    () =>
      read().then(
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
    [id, read, show, navigate, isCurrent],
  )

  useEffect(() => {
    void load()
  }, [load])

  useRefreshOnReturn(read, {
    enabled: !!data || loadErrors.length > 0,
    apply: show,
    onGone: (gone) => {
      setData(undefined)
      setLoadErrors(gone)
    },
  })

  // The server makes the final decision; this only disables what it would refuse.
  const editable =
    !!data &&
    data.project.my_roles.includes('PM') &&
    data.project.phases.some((phase) => phase.type === 'REQUIREMENTS' && phase.status === 'DRAFT')
  // Nothing can be changed while an analysis is running
  const canChange = editable && !analyzing

  return (
    <main>
      <ErrorList errors={loadErrors} />
      {!data ? (
        loadErrors.length === 0 && <p>{t('common.loading')}</p>
      ) : (
        <>
          <h1>
            {data.project.name}: {t('requirement.page_title')}
          </h1>
          <nav className="page-links" aria-label={t('page.sections')}>
            <a href="#requirements">{t('requirement.page_title')}</a>
            <a href="#analysis">{t('analysis.title')}</a>
            <a href="#new-requirement">{t('requirement.create_title')}</a>
          </nav>
          <div id="requirements">
            {data.requirements.length === 0 && <p>{t('requirement.none')}</p>}
            {data.requirements.map((requirement) => (
              <RequirementItem key={requirement.id} requirement={requirement} canChange={canChange} onChanged={load} />
            ))}
          </div>
          <AnalysisSection
            key={id}
            projectId={id}
            requirements={data.requirements}
            canChange={editable}
            running={analyzing}
            onRunningChange={setAnalyzing}
            onChanged={load}
          />
          <section id="new-requirement" className="card">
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
          </section>
        </>
      )}
    </main>
  )
}
