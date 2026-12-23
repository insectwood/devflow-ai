import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { logout, me, type User } from '../api/auth'
import { errorMessages, isUnauthenticated } from '../api/errors'
import { createProject, listProjects, type Project } from '../api/projects'
import ErrorList from '../components/ErrorList'
import ProjectForm from '../components/ProjectForm'
import { useAction } from '../components/useAction'
import { t } from '../messages'

/** DES-SCR-002: my projects (REQ-003). */
export default function ProjectListPage() {
  const navigate = useNavigate()
  const [user, setUser] = useState<User>()
  const [projects, setProjects] = useState<Project[]>()
  const [loadErrors, setLoadErrors] = useState<string[]>([])
  const { busy, errors, run } = useAction()

  useEffect(() => {
    Promise.all([me(), listProjects()]).then(
      ([loadedUser, loaded]) => {
        setUser(loadedUser)
        setProjects(loaded)
      },
      (e: unknown) => {
        if (isUnauthenticated(e)) {
          navigate('/login', { replace: true })
        } else {
          setLoadErrors(errorMessages(e))
        }
      },
    )
  }, [navigate])

  async function handleLogout() {
    try {
      await logout()
      navigate('/login', { replace: true })
    } catch (e) {
      // An expired session is already logged out.
      if (isUnauthenticated(e)) {
        navigate('/login', { replace: true })
      } else {
        setLoadErrors(errorMessages(e))
      }
    }
  }

  return (
    <main>
      <h1>{t('app.title')}</h1>
      <ErrorList errors={loadErrors} />
      {!user || !projects ? (
        loadErrors.length === 0 && <p>{t('common.loading')}</p>
      ) : (
        <>
          <p>
            {t('home.welcome')}
            {user.display_name}
            {t('home.honorific')}{' '}
            <button type="button" onClick={handleLogout}>
              {t('home.logout')}
            </button>
          </p>
          <h2>{t('project.list_title')}</h2>
          {projects.length === 0 ? (
            <p>{t('project.none')}</p>
          ) : (
            <ul>
              {projects.map((project) => (
                <li key={project.id}>
                  <Link to={`/projects/${project.id}`}>{project.name}</Link> (
                  {project.my_roles.map((role) => t(`role.${role}`)).join(', ')})
                </li>
              ))}
            </ul>
          )}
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
        </>
      )}
    </main>
  )
}
