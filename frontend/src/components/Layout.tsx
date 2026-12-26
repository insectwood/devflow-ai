import { useCallback, useEffect, useState } from 'react'
import { Link, Outlet, useLocation, useMatch, useNavigate, useOutletContext } from 'react-router'
import { logout, me, type User } from '../api/auth'
import { ApiError } from '../api/client'
import { listDeliverables, type DeliverableSummary } from '../api/deliverables'
import { errorMessages, isUnauthenticated } from '../api/errors'
import { getProject, type ProjectDetail } from '../api/projects'
import { t } from '../messages'
import ErrorList from './ErrorList'

interface Current {
  project: ProjectDetail
  deliverables: DeliverableSummary[]
}

interface HeaderControls {
  /** After a change of the project name or of the members. */
  refreshHeader: () => void
}

export const useHeader = () => useOutletContext<HeaderControls>()

/**
 * DES-SCR-011: the header and the menu of every screen but login. What could not be read again stays as it
 * was; the screens show their own errors.
 */
export default function Layout() {
  const navigate = useNavigate()
  const { pathname } = useLocation()
  const projectId = useMatch('/projects/:id/*')?.params.id
  const [user, setUser] = useState<User>()
  const [current, setCurrent] = useState<Current>()
  const [errors, setErrors] = useState<string[]>([])
  const [version, setVersion] = useState(0)
  const refreshHeader = useCallback(() => setVersion((v) => v + 1), [])

  useEffect(() => {
    const onReturn = () => {
      if (document.visibilityState === 'visible') {
        refreshHeader()
      }
    }
    window.addEventListener('focus', onReturn)
    document.addEventListener('visibilitychange', onReturn)
    return () => {
      window.removeEventListener('focus', onReturn)
      document.removeEventListener('visibilitychange', onReturn)
    }
  }, [refreshHeader])

  useEffect(() => {
    let stale = false
    const failed = (e: unknown) => {
      if (!stale && isUnauthenticated(e)) {
        navigate('/login', { replace: true })
      }
    }
    me().then((found) => !stale && setUser(found), failed)
    if (projectId) {
      Promise.all([getProject(projectId), listDeliverables(projectId)]).then(
        ([project, deliverables]) => !stale && setCurrent({ project, deliverables }),
        (e: unknown) => {
          failed(e)
          if (!stale && e instanceof ApiError && e.status === 404) {
            setCurrent(undefined)
          }
        },
      )
    }
    return () => {
      stale = true
    }
  }, [projectId, pathname, version, navigate])

  async function handleLogout() {
    setErrors([])
    try {
      await logout()
      navigate('/login', { replace: true })
    } catch (e) {
      // An expired session is already logged out.
      if (isUnauthenticated(e)) {
        navigate('/login', { replace: true })
      } else {
        setErrors(errorMessages(e))
      }
    }
  }

  // Never the menu of another project
  const shown = current && current.project.id === projectId ? current : undefined
  const base = `/projects/${projectId}`
  const items = shown ? menuOf(base, shown.deliverables) : []
  // A past design document belongs to the design screen
  const activePath = pathname.startsWith(`${base}/designs/`) ? `${base}/design` : pathname.replace(/\/$/, '')

  return (
    <>
      <header className="app-header">
        <div className="app-header-inner">
          <div className="app-header-row">
            <Link to="/" className="app-name">
              {t('app.title')}
            </Link>
            {shown && <span className="project-name">{shown.project.name}</span>}
            <div className="app-user">
              {user && (
                <span>
                  {user.display_name}
                  {t('home.honorific')}
                  {shown && ` (${shown.project.my_roles.map((role) => t(`role.${role}`)).join(', ')})`}
                </span>
              )}
              <button type="button" className="link-button" onClick={() => void handleLogout()}>
                {t('home.logout')}
              </button>
            </div>
          </div>
          {shown && (
            <nav className="app-nav" aria-label={t('nav.label')}>
              {items.map((item) => (
                <Link key={item.to} to={item.to} aria-current={item.to === activePath ? 'page' : undefined}>
                  {item.label}
                </Link>
              ))}
            </nav>
          )}
          <ErrorList errors={errors} />
        </div>
      </header>
      <Outlet context={{ refreshHeader } satisfies HeaderControls} />
    </>
  )
}

function menuOf(base: string, deliverables: DeliverableSummary[]) {
  const approval = (type: DeliverableSummary['type']) =>
    `${base}/deliverables/${deliverables.find((d) => d.type === type)?.id}`
  return [
    { to: base, label: t('nav.overview') },
    { to: `${base}/requirements`, label: t('nav.requirements') },
    { to: approval('REQUIREMENTS'), label: t('nav.requirements_approval') },
    { to: `${base}/design`, label: t('nav.design') },
    { to: approval('BASIC_DESIGN'), label: t('nav.design_approval') },
    { to: `${base}/agent-runs`, label: t('nav.agent_runs') },
  ]
}
