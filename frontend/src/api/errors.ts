import { t, tServer } from '../messages'
import { ApiError } from './client'

/** Messages to show for a failed request: the field messages when there are any. */
export function errorMessages(error: unknown): string[] {
  if (!(error instanceof ApiError)) {
    return [t('error.internal')]
  }
  const { details, message_key } = error.body
  return (Array.isArray(details) ? details.map((d) => d.message_key) : [message_key]).map(tServer)
}

export const isUnauthenticated = (error: unknown) => error instanceof ApiError && error.status === 401
