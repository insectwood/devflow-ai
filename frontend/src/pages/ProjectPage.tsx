import { useCallback, useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router'
import { errorMessages, isUnauthenticated } from '../api/errors'
import { getProject, listMembers, updateProject, type Member, type ProjectDetail } from '../api/projects'
import ErrorList from '../components/ErrorList'
import { useHeader } from '../components/Layout'
import MemberSection from '../components/MemberSection'
import ProjectForm from '../components/ProjectForm'
import RouteSection from '../components/RouteSection'
import { useAction } from '../components/useAction'
import { t } from '../messages'

/** DES-SCR-003: project detail. */
export default function ProjectPage() {
  const { id = '' } = useParams()
  const navigate = useNavigate()
  const [data, setData] = useState<{ project: ProjectDetail; members: Member[] }>()
  const [loadErrors, setLoadErrors] = useState<string[]>([])
  const [saved, setSaved] = useState(false)
  const { busy, errors, run } = useAction()
  const { refreshHeader } = useHeader()

  // Also called after every change: my own roles may be different then.
  const load = useCallback(
    () =>
      Promise.all([getProject(id), listMembers(id)]).then(
        ([project, members]) => {
          setData({ project, members })
          setLoadErrors([])
          // The header shows the project name and my roles
          refreshHeader()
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
    [id, navigate, refreshHeader],
  )

  useEffect(() => {
    void load()
  }, [load])

  const canEdit = data?.project.my_roles.includes('PM') ?? false

  return (
    <main>
      <ErrorList errors={loadErrors} />
      {!data ? (
        loadErrors.length === 0 && <p>{t('common.loading')}</p>
      ) : (
        <>
          <h1>{data.project.name}</h1>
          <p>
            {t('project.my_roles')}: {data.project.my_roles.map((role) => t(`role.${role}`)).join(', ')}
          </p>
          <section className="card">
            <h2>{t('project.edit_title')}</h2>
            <ErrorList errors={errors} />
            {saved && <p role="status">{t('project.saved')}</p>}
            <ProjectForm
              key={`${data.project.name}\n${data.project.description}`}
              initialName={data.project.name}
              initialDescription={data.project.description}
              submitLabel={t('project.save')}
              disabled={!canEdit || busy}
              onSubmit={(name, description) => {
                setSaved(false)
                void run(async () => {
                  await updateProject(id, name, description)
                  await load()
                  setSaved(true)
                })
              }}
            />
          </section>
          <h2>{t('route.title')}</h2>
          {data.project.phases.map((phase) => (
            <RouteSection
              key={phase.type}
              projectId={id}
              phase={phase}
              members={data.members}
              canEdit={canEdit}
              onChanged={load}
            />
          ))}
          <MemberSection projectId={id} members={data.members} canEdit={canEdit} onChanged={load} />
        </>
      )}
    </main>
  )
}
