import { useState, type SubmitEvent } from 'react'
import { APPROVER_ROLES, MAX_STEPS, replaceRoute, type Member, type Phase, type Role } from '../api/projects'
import { t } from '../messages'
import ErrorList from './ErrorList'
import { useAction } from './useAction'

interface Props {
  projectId: string
  phase: Phase
  members: Member[]
  canEdit: boolean
  onChanged: () => Promise<void>
}

/** DES-SCR-003: status and approval route of one phase (REQ-014). */
export default function RouteSection({ projectId, phase, members, canEdit, onChanged }: Props) {
  const [steps, setSteps] = useState<Role[]>(() => phase.steps.map((step) => step.required_role))
  const [saved, setSaved] = useState(false)
  const { busy, errors, run } = useAction()

  // Roles in the route that nobody holds; submission will be refused for them (S6)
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
