import { useEffect, useRef } from 'react'
import { useNavigate } from 'react-router'
import { ApiError, writeState } from '../api/client'
import { errorMessages, isUnauthenticated } from '../api/errors'

interface Screen<T> {
  /** False while the screen is being read for the first time. */
  enabled: boolean
  apply: (found: T) => void
  /** What was shown no longer exists for this user. */
  onGone: (errors: string[]) => void
}

/**
 * Reads the screen once more when the user comes back to the browser window, so that what others did is
 * shown. Any failure other than 401 and 404 leaves the screen as it is. {@code read} must be stable.
 */
export function useRefreshOnReturn<T>(read: () => Promise<T>, screen: Screen<T>) {
  const navigate = useNavigate()
  const latest = useRef(screen)

  useEffect(() => {
    latest.current = screen
  })

  useEffect(() => {
    let stale = false
    let reading = false

    async function refresh() {
      const before = writeState()
      if (document.visibilityState !== 'visible' || reading || before.pending > 0 || !latest.current.enabled) {
        return
      }
      reading = true
      // A change of my own that started meanwhile reads the screen itself, and this answer may be older
      const usable = () => !stale && writeState().started === before.started
      try {
        const found = await read()
        if (usable()) {
          latest.current.apply(found)
        }
      } catch (e) {
        if (usable() && isUnauthenticated(e)) {
          navigate('/login', { replace: true })
        } else if (usable() && e instanceof ApiError && e.status === 404) {
          latest.current.onGone(errorMessages(e))
        }
      } finally {
        reading = false
      }
    }

    const onReturn = () => void refresh()
    window.addEventListener('focus', onReturn)
    document.addEventListener('visibilitychange', onReturn)
    return () => {
      stale = true
      window.removeEventListener('focus', onReturn)
      document.removeEventListener('visibilitychange', onReturn)
    }
  }, [read, navigate])
}
