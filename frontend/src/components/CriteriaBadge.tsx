import { t } from '../messages'
import StatusBadge from './StatusBadge'

/** Whether a requirement has acceptance criteria. */
export default function CriteriaBadge({ conditions }: { conditions: string[] }) {
  const set = conditions.length > 0
  return <StatusBadge tone={set ? 'done' : 'progress'}>{t(set ? 'requirement.set' : 'requirement.not_set')}</StatusBadge>
}
