import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { errorMessages, isUnauthenticated } from '../api/errors'
import { createProject, listProjects, type Project } from '../api/projects'
import ErrorList from '../components/ErrorList'
import ProjectForm from '../components/ProjectForm'
import { useAction } from '../components/useAction'
import { t } from '../messages'

/** DES-SCR-002: my projects (REQ-003). */
export default function ProjectListPage() {
  const navigate = useNavigate()
  const [projects, setProjects] = useState<Project[]>()
  const [loadErrors, setLoadErrors] = useState<string[]>([])
  const { busy, errors, run } = useAction()

  useEffect(() => {
    listProjects().then(
      setProjects,
      (e: unknown) => {
        if (isUnauthenticated(e)) {
          navigate('/login', { replace: true })
        } else {
          setLoadErrors(errorMessages(e))
        }
      },
    )
  }, [navigate])

  return (
    <main>
      <h1>{t('project.list_title')}</h1>
      <ErrorList errors={loadErrors} />
      {!projects ? (
        loadErrors.length === 0 && <p>{t('common.loading')}</p>
      ) : (
        <>
          {projects.length === 0 ? (
            <p>{t('project.none')}</p>
          ) : (
            <ul className="card project-list">
              {projects.map((project) => (
                <li key={project.id}>
                  <Link to={`/projects/${project.id}`}>{project.name}</Link> (
                  {project.my_roles.map((role) => t(`role.${role}`)).join(', ')})
                </li>
              ))}
            </ul>
          )}
          <section className="card">
            <h2>{t('project.create_title')}</h2>
            <ErrorList errors={errors} />
            <ProjectForm
              submitLabel={t('project.create')}
              disabled={busy}
              onSubmit={(name, description, reset) =>
                void run(async () => {
                  await createProject(name, description)
                  reset()
                  setProjects(await listProjects())
                })
              }
            />
          </section>
        </>
      )}
    </main>
  )
}
