import { useState, type SubmitEvent } from 'react'
import { useNavigate } from 'react-router'
import { login, signup } from '../api/auth'
import { ApiError } from '../api/client'
import { t, tServer } from '../messages'

/** DES-SCR-001: login and sign-up. */
export default function LoginPage() {
  const navigate = useNavigate()
  const [mode, setMode] = useState<'login' | 'signup'>('login')
  const [loginId, setLoginId] = useState('')
  const [password, setPassword] = useState('')
  const [displayName, setDisplayName] = useState('')
  const [errors, setErrors] = useState<string[]>([])
  const [notice, setNotice] = useState('')
  const [busy, setBusy] = useState(false)

  function switchMode(next: 'login' | 'signup') {
    setMode(next)
    setPassword('')
    setErrors([])
    setNotice('')
  }

  async function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault()
    setErrors([])
    setNotice('')
    setBusy(true)
    try {
      if (mode === 'login') {
        await login(loginId, password)
        navigate('/', { replace: true })
      } else {
        await signup(loginId, password, displayName)
        // Back to login with the ID kept
        switchMode('login')
        setNotice(t('signup.success'))
      }
    } catch (error) {
      if (error instanceof ApiError) {
        const { details, message_key } = error.body
        setErrors((details?.map((d) => d.message_key) ?? [message_key]).map(tServer))
      } else {
        setErrors([t('error.internal')])
      }
    } finally {
      setBusy(false)
    }
  }

  const signingUp = mode === 'signup'

  return (
    <main>
      <h1>{t('app.title')}</h1>
      <h2>{t(signingUp ? 'signup.title' : 'login.title')}</h2>
      {notice && <p role="status">{notice}</p>}
      {errors.length > 0 && (
        <ul role="alert">
          {errors.map((error) => (
            <li key={error}>{error}</li>
          ))}
        </ul>
      )}
      <form onSubmit={submit}>
        <p>
          <label>
            {t('field.login_id')}
            <br />
            <input value={loginId} onChange={(e) => setLoginId(e.target.value)} autoComplete="username" required />
          </label>
          {signingUp && <small> {t('hint.login_id')}</small>}
        </p>
        <p>
          <label>
            {t('field.password')}
            <br />
            <input
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              autoComplete={signingUp ? 'new-password' : 'current-password'}
              required
            />
          </label>
          {signingUp && <small> {t('hint.password')}</small>}
        </p>
        {signingUp && (
          <p>
            <label>
              {t('field.display_name')}
              <br />
              <input value={displayName} onChange={(e) => setDisplayName(e.target.value)} required />
            </label>
          </p>
        )}
        <button type="submit" disabled={busy}>
          {t(signingUp ? 'signup.submit' : 'login.submit')}
        </button>
      </form>
      <p>
        <button type="button" onClick={() => switchMode(signingUp ? 'login' : 'signup')}>
          {t(signingUp ? 'signup.switch_to_login' : 'login.switch_to_signup')}
        </button>
      </p>
    </main>
  )
}
