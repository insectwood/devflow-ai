import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router'
import {
  adoptCandidates,
  getAnalysis,
  listAnalyses,
  runAnalysis,
  type Analysis,
  type AnalysisSummary,
} from '../api/analysis'
import { ApiError } from '../api/client'
import { errorMessages } from '../api/errors'
import type { Requirement } from '../api/requirements'
import { t } from '../messages'
import { formatDateTime, formatNumber } from '../messages/format'
import AnalysisResult from './AnalysisResult'
import ErrorList from './ErrorList'

interface Props {
  projectId: string
  requirements: Requirement[]
  /** The PM while the requirements deliverable is a draft. */
  canChange: boolean
  running: boolean
  onRunningChange: (running: boolean) => void
  onChanged: () => Promise<void>
}

/** DES-SCR-004: running an analysis, its history and adopting candidates (REQ-005, REQ-006). */
export default function AnalysisSection(props: Props) {
  const { projectId, requirements, canChange, running, onRunningChange, onChanged } = props
  const [history, setHistory] = useState<AnalysisSummary[]>()
  const [selected, setSelected] = useState<string>()
  const [analysis, setAnalysis] = useState<Analysis>()
  const [errors, setErrors] = useState<string[]>([])
  const [failed, setFailed] = useState(false)
  const [saving, setSaving] = useState(false)
  const [seconds, setSeconds] = useState(0)

  const loadHistory = useCallback(
    () =>
      listAnalyses(projectId).then(
        (found) => {
          setHistory(found)
          setSelected((current) => current ?? found[0]?.run_id)
        },
        (e: unknown) => setErrors(errorMessages(e)),
      ),
    [projectId],
  )

  useEffect(() => {
    void loadHistory()
  }, [loadHistory])

  // Read again when the requirements change: what is adopted depends on them
  useEffect(() => {
    if (!selected) {
      return
    }
    let stale = false
    getAnalysis(selected).then(
      (found) => {
        if (!stale) {
          setAnalysis(found)
        }
      },
      (e: unknown) => setErrors(errorMessages(e)),
    )
    return () => {
      stale = true
    }
  }, [selected, requirements])

  useEffect(() => {
    if (!running) {
      return
    }
    const started = Date.now()
    const timer = setInterval(() => setSeconds(Math.floor((Date.now() - started) / 1000)), 1000)
    return () => clearInterval(timer)
  }, [running])

  function reset() {
    setErrors([])
    setFailed(false)
  }

  async function run() {
    reset()
    setSeconds(0)
    onRunningChange(true)
    try {
      const created = await runAnalysis(projectId)
      setSelected(created.run_id)
      setAnalysis(created)
      await loadHistory()
    } catch (e) {
      setErrors(errorMessages(e))
      setFailed(e instanceof ApiError && e.body.code === 'AGENT_FAILED')
    } finally {
      // Also after a failure: what may be changed can be different now
      await onChanged()
      onRunningChange(false)
    }
  }

  async function save(requirementId: string, candidateIds: string[]) {
    if (!analysis) {
      return
    }
    reset()
    setSaving(true)
    try {
      setAnalysis(await adoptCandidates(analysis.run_id, requirementId, candidateIds))
    } catch (e) {
      setErrors(errorMessages(e))
      await loadHistory()
    } finally {
      await onChanged()
      setSaving(false)
    }
  }

  return (
    <>
      <h2>{t('analysis.title')}</h2>
      <p>
        <button type="button" disabled={!canChange || running || requirements.length === 0} onClick={() => void run()}>
          {t('analysis.run')}
        </button>
      </p>
      {running && (
        <p role="status">
          {t('analysis.running')} {t('analysis.elapsed')}: {formatNumber(seconds)}
          {t('analysis.seconds')}
          <br />
          {t('analysis.running_note')}
        </p>
      )}
      <ErrorList errors={errors} />
      {failed && (
        <p>
          <Link to={`/projects/${projectId}/agent-runs`}>{t('analysis.open_run_log')}</Link>
        </p>
      )}
      {history && history.length === 0 && <p>{t('analysis.none')}</p>}
      {history && history.length > 0 && (
        <p>
          <label>
            {t('analysis.history')}{' '}
            <select value={selected} onChange={(e) => setSelected(e.target.value)}>
              {history.map((entry) => (
                <option key={entry.run_id} value={entry.run_id}>
                  {formatDateTime(entry.finished_at)} {entry.requested_by_name} ({t('analysis.findings')}:{' '}
                  {formatNumber(entry.finding_count)} / {t('analysis.candidates')}:{' '}
                  {formatNumber(entry.candidate_count)})
                </option>
              ))}
            </select>
          </label>
        </p>
      )}
      {analysis && analysis.run_id === selected && (
        <AnalysisResult
          analysis={analysis}
          requirements={requirements}
          canChange={canChange && !running && !saving}
          onSave={(requirementId, ids) => void save(requirementId, ids)}
        />
      )}
    </>
  )
}
