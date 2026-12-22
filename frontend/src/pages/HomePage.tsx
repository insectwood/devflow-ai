import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router'
import { logout, me, type User } from '../api/auth'
import { ApiError } from '../api/client'
import { t, tServer } from '../messages'

/** Temporary first screen after login; replaced by the project list in S2. */
export default function HomePage() {
  const navigate = useNavigate()
  const [user, setUser] = useState<User>()
  const [error, setError] = useState('')

  useEffect(() => {
    me().then(setUser, (e: unknown) => {
      if (e instanceof ApiError && e.status === 401) {
        navigate('/login', { replace: true })
      } else {
        setError(e instanceof ApiError ? tServer(e.body.message_key) : t('error.internal'))
      }
    })
  }, [navigate])

  async function handleLogout() {
    try {
      await logout()
      navigate('/login', { replace: true })
    } catch (e) {
      // An expired session is already logged out.
      if (e instanceof ApiError && e.status === 401) {
        navigate('/login', { replace: true })
      } else {
        setError(e instanceof ApiError ? tServer(e.body.message_key) : t('error.internal'))
      }
    }
  }

  return (
    <main>
      <h1>{t('app.title')}</h1>
      {error && <p role="alert">{error}</p>}
      {user ? (
        <>
          <p>
            {t('home.welcome')}
            {user.display_name}
            {t('home.honorific')}
          </p>
          <button type="button" onClick={handleLogout}>
            {t('home.logout')}
          </button>
        </>
      ) : (
        !error && <p>{t('common.loading')}</p>
      )}
    </main>
  )
}
