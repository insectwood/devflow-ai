import { useState } from 'react'
import { useNavigate } from 'react-router'
import { errorMessages, isUnauthenticated } from '../api/errors'

/** Runs one request at a time, shows its errors and returns to login when the session has expired. */
export function useAction() {
  const navigate = useNavigate()
  const [busy, setBusy] = useState(false)
  const [errors, setErrors] = useState<string[]>([])

  async function run(action: () => Promise<unknown>) {
    setBusy(true)
    setErrors([])
    try {
      await action()
    } catch (error) {
      if (isUnauthenticated(error)) {
        navigate('/login', { replace: true })
      } else {
        setErrors(errorMessages(error))
      }
    } finally {
      setBusy(false)
    }
  }

  return { busy, errors, run }
}
