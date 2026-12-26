import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { getDesignContent, type DesignContent } from '../api/designs'
import { errorMessages, isUnauthenticated } from '../api/errors'
import DesignView from '../components/DesignView'
import ErrorList from '../components/ErrorList'
import { t } from '../messages'

/** DES-SCR-007: one design document of the approval history, read-only. */
export default function PastDesignPage() {
  const { id = '', designId = '' } = useParams()
  const navigate = useNavigate()
  const [content, setContent] = useState<DesignContent>()
  const [errors, setErrors] = useState<string[]>([])

  useEffect(() => {
    let stale = false
    getDesignContent(designId).then(
      (found) => {
        if (!stale) {
          setContent(found)
          setErrors([])
        }
      },
      (e: unknown) => {
        if (isUnauthenticated(e)) {
          navigate('/login', { replace: true })
        } else if (!stale) {
          setContent(undefined)
          setErrors(errorMessages(e))
        }
      },
    )
    return () => {
      stale = true
    }
  }, [designId, navigate])

  // A design of another project is not shown under this project's URL
  const shown = content?.design.id === designId && content.design.project_id === id ? content : undefined

  return (
    <main>
      <p>
        <Link to={`/projects/${id}/design`}>{t('design.back')}</Link>
      </p>
      <ErrorList errors={content && !shown ? [t('error.not_found')] : errors} />
      {!content && errors.length === 0 && <p>{t('common.loading')}</p>}
      {shown && (
        <>
          <h1>{t('design.page_title')}</h1>
          {!shown.design.current && (
            <p role="note" className="notice">
              {t('design.not_current')}
            </p>
          )}
          <DesignView content={shown} />
        </>
      )}
    </main>
  )
}
