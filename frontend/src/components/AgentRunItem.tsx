import { useState } from 'react'
import { getAgentRun, type AgentRun, type AgentRunDetail } from '../api/agentRuns'
import { t, tCode } from '../messages'
import { formatDateTime, formatNumber } from '../messages/format'
import ErrorList from './ErrorList'
import StatusBadge, { runTone } from './StatusBadge'
import { useAction } from './useAction'

const tokens = (value: number | null) => (value === null ? t('run.unknown') : formatNumber(value))

/** DES-SCR-009: one run; expanding it reads the attempts (REQ-011, REQ-012). */
export default function AgentRunItem({ run }: { run: AgentRun }) {
  const [open, setOpen] = useState(false)
  const [detail, setDetail] = useState<AgentRunDetail>()
  const { busy, errors, run: act } = useAction()

  function toggle() {
    setOpen(!open)
    // Read again each time, because a running run changes
    if (!open) {
      void act(async () => setDetail(await getAgentRun(run.id)))
    }
  }

  return (
    <article className="card">
      <h2>
        {formatDateTime(run.started_at)} {tCode('purpose', run.purpose)}
      </h2>
      <p>
        {t('run.status')}: <StatusBadge tone={runTone(run.status)}>{tCode('run_status', run.status)}</StatusBadge>
        {run.reason_code && ` (${tCode('run_reason', run.reason_code)})`}
      </p>
      <p>
        {t('run.agent')}: {tCode('agent_type', run.agent_type)} / {t('run.requested_by')}: {run.requested_by_name} /{' '}
        {t('run.model')}: {run.model}
      </p>
      <p>
        {t('run.attempt_count')}: {formatNumber(run.attempt_count)} / {t('run.input_tokens')}:{' '}
        {tokens(run.total_input_tokens)} / {t('run.output_tokens')}: {tokens(run.total_output_tokens)}
        {run.finished_at && ` / ${t('run.finished_at')}: ${formatDateTime(run.finished_at)}`}
      </p>
      <p>
        <button type="button" aria-expanded={open} disabled={busy} onClick={toggle}>
          {t(open ? 'run.hide_detail' : 'run.show_detail')}
        </button>
      </p>
      <ErrorList errors={errors} />
      {open && detail && (
        <>
          <p>
            {t('run.input_summary')}: {detail.input_summary}
          </p>
          {detail.attempts.length === 0 ? (
            <p>{t('run.no_attempts')}</p>
          ) : (
            <div className="table-wrap">
            <table className="attempt-table">
              <thead>
                <tr>
                  <th>{t('run.attempt_no')}</th>
                  <th>{t('run.validation_result')}</th>
                  <th>{t('run.input_tokens')}</th>
                  <th>{t('run.output_tokens')}</th>
                  <th>{t('run.started_at')}</th>
                  <th>{t('run.finished_at')}</th>
                </tr>
              </thead>
              <tbody>
                {detail.attempts.map((attempt) => (
                  <tr key={attempt.attempt_no}>
                    <td>{formatNumber(attempt.attempt_no)}</td>
                    <td>
                      {attempt.failure_class ? tCode('run_reason', attempt.failure_class) : t('run.attempt_ok')}
                      {attempt.validation_message && <div>{attempt.validation_message}</div>}
                    </td>
                    <td>{tokens(attempt.input_tokens)}</td>
                    <td>{tokens(attempt.output_tokens)}</td>
                    <td>{formatDateTime(attempt.started_at)}</td>
                    <td>{formatDateTime(attempt.finished_at)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
            </div>
          )}
          {detail.output_hidden ? (
            <p>{t('run.output_hidden')}</p>
          ) : (
            detail.output !== null && (
              <>
                <p>{t('run.output')}:</p>
                <pre className="pre-wrap">{JSON.stringify(detail.output, null, 2)}</pre>
              </>
            )
          )}
        </>
      )}
    </article>
  )
}
