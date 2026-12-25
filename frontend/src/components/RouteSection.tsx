import { useState, type SubmitEvent } from 'react'
import { Link } from 'react-router'
import { APPROVER_ROLES, MAX_STEPS, replaceRoute, type Member, type Phase, type Role } from '../api/projects'
import { t } from '../messages'
import ErrorList from './ErrorList'
import { useAction } from './useAction'

interface Props {
  projectId: string
  phase: Phase
  deliverableId: string | undefined
  members: Member[]
  canEdit: boolean
  onChanged: () => Promise<void>
}

/** The roles of the steps not approved yet, from the saved route. */
function remainingRoles(phase: Phase): Role[] {
  if (phase.status === 'APPROVED') {
    return []
  }
  return phase.steps.filter((step) => step.step_no >= (phase.current_step ?? 1)).map((step) => step.required_role)
}

/** DES-SCR-003: status and approval route of one phase (REQ-009, REQ-014). */
export default function RouteSection({ projectId, phase, deliverableId, members, canEdit, onChanged }: Props) {
  const [steps, setSteps] = useState<Role[]>(() => phase.steps.map((step) => step.required_role))
  const [saved, setSaved] = useState(false)
  const { busy, errors, run } = useAction()

  const remaining = remainingRoles(phase)
  // Roles in the route that nobody holds; submission is refused for them
  const unfilled = [...new Set(steps)].filter((role) => !members.some((member) => member.roles.includes(role)))

  function change(next: Role[]) {
    setSteps(next)
    setSaved(false)
  }

  function save(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault()
    setSaved(false)
    void run(async () => {
      await replaceRoute(projectId, phase.type, steps)
      await onChanged()
      setSaved(true)
    })
  }

  return (
    <section>
      <h3>{t(`phase.${phase.type}`)}</h3>
      <p>
        {t('phase.status')}: {t(`status.${phase.status}`)}
        {phase.current_step !== null && ` / ${t('phase.current_step')}: ${phase.current_step}`}
      </p>
      {remaining.length > 0 && (
        <p>
          {t('phase.remaining_steps')}: {remaining.map((role) => t(`role.${role}`)).join(' → ')}
        </p>
      )}
      {deliverableId && (
        <p>
          <Link to={`/projects/${projectId}/deliverables/${deliverableId}`}>
            {t(`phase.${phase.type}`)}: {t('deliverable.open')}
          </Link>
        </p>
      )}
      {phase.type === 'BASIC_DESIGN' && (
        <p>
          <Link to={`/projects/${projectId}/design`}>{t('design.open')}</Link>
        </p>
      )}
      <ErrorList errors={errors} />
      {saved && <p role="status">{t('route.saved')}</p>}
      <form onSubmit={save}>
        <ol>
          {steps.map((role, index) => (
            <li key={index}>
              <select
                aria-label={`${t('route.step')} ${index + 1}`}
                value={role}
                disabled={!canEdit}
                onChange={(e) => change(steps.map((r, i) => (i === index ? (e.target.value as Role) : r)))}
              >
                {APPROVER_ROLES.map((r) => (
                  <option key={r} value={r}>
                    {t(`role.${r}`)}
                  </option>
                ))}
              </select>{' '}
              <button
                type="button"
                disabled={!canEdit || steps.length === 1}
                onClick={() => change(steps.filter((_, i) => i !== index))}
              >
                {t('route.remove_step')}
              </button>
            </li>
          ))}
        </ol>
        {unfilled.map((role) => (
          <p key={role}>
            {t('route.no_member')}
            {t(`role.${role}`)}
          </p>
        ))}
        <button type="button" disabled={!canEdit || steps.length >= MAX_STEPS} onClick={() => change([...steps, 'PM'])}>
          {t('route.add_step')}
        </button>{' '}
        <button type="submit" disabled={!canEdit || busy}>
          {t('route.save')}
        </button>
      </form>
    </section>
  )
}
