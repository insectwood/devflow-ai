import { useState, type SubmitEvent } from 'react'
import { addRole, removeRole, ROLES, type Member, type Role } from '../api/projects'
import { t } from '../messages'
import ErrorList from './ErrorList'
import { useAction } from './useAction'

interface Props {
  projectId: string
  members: Member[]
  canEdit: boolean
  onChanged: () => Promise<void>
}

/** DES-SCR-003: members and their roles (REQ-002). */
export default function MemberSection({ projectId, members, canEdit, onChanged }: Props) {
  const [loginId, setLoginId] = useState('')
  const [role, setRole] = useState<Role>('PMO')
  const { busy, errors, run } = useAction()

  function add(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault()
    void run(async () => {
      await addRole(projectId, loginId, role)
      setLoginId('')
      await onChanged()
    })
  }

  return (
    <section className="card">
      <h2>{t('member.title')}</h2>
      <ErrorList errors={errors} />
      <div className="table-wrap">
      <table>
        <thead>
          <tr>
            <th>{t('field.display_name')}</th>
            <th>{t('field.login_id')}</th>
            <th>{t('member.roles')}</th>
          </tr>
        </thead>
        <tbody>
          {members.map((member) => (
            <tr key={member.user_id}>
              <td>{member.display_name}</td>
              <td>{member.login_id}</td>
              <td>
                {member.roles.map((r) => (
                  <span key={r}>
                    {t(`role.${r}`)}{' '}
                    <button
                      type="button"
                      className="small"
                      disabled={!canEdit || busy}
                      aria-label={`${member.display_name}: ${t(`role.${r}`)} ${t('member.remove')}`}
                      onClick={() =>
                        void run(async () => {
                          await removeRole(projectId, member.user_id, r)
                          await onChanged()
                        })
                      }
                    >
                      {t('member.remove')}
                    </button>{' '}
                  </span>
                ))}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
      </div>
      <form onSubmit={add} className="inline-form">
        <label>
          {t('field.login_id')}{' '}
          <input value={loginId} onChange={(e) => setLoginId(e.target.value)} disabled={!canEdit} required />
        </label>{' '}
        <label>
          {t('field.role')}{' '}
          <select value={role} onChange={(e) => setRole(e.target.value as Role)} disabled={!canEdit}>
            {ROLES.map((r) => (
              <option key={r} value={r}>
                {t(`role.${r}`)}
              </option>
            ))}
          </select>
        </label>{' '}
        <button type="submit" className="primary" disabled={!canEdit || busy}>
          {t('member.add')}
        </button>
      </form>
    </section>
  )
}
